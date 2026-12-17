package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

enum class AnalystStatusPdfType(
    val titleEn: String,
    val badgeLabel: String,
    val fileSlug: String,
    val accentHex: String,
    val softBgHex: String
) {
    PENDING(
        titleEn = "PENDING ORDERS REPORT",
        badgeLabel = "PENDING",
        fileSlug = "Pending",
        accentHex = "#DC2626",
        softBgHex = "#FEF2F2"
    ),
    DISPATCHED(
        titleEn = "DISPATCHED ORDERS REPORT",
        badgeLabel = "DISPATCHED",
        fileSlug = "Dispatched",
        accentHex = "#D97706",
        softBgHex = "#FFFBEB"
    ),
    DELIVERED(
        titleEn = "DELIVERED ORDERS REPORT",
        badgeLabel = "DELIVERED",
        fileSlug = "Delivered",
        accentHex = "#15803D",
        softBgHex = "#F0FDF4"
    ),
    NOT_STOCK(
        titleEn = "NOT STOCK ORDERS REPORT",
        badgeLabel = "NOT STOCK",
        fileSlug = "NotStock",
        accentHex = "#7C3AED",
        softBgHex = "#F5F3FF"
    )
}

/**
 * Clean, crash-proof, A4-formatted PDF builder for Day Analyst:
 * - Status-wise reports (Pending, Dispatched, Delivered, Not Stock) with optional Godown scope
 * - Staff Working Full Report (Orders placed, PIs, Estimates, Deliveries done, Deleted Entries;
 *   shows clean Party Name & Party Address, Order By, Delivered By, and full items list)
 * - Godown-wise Complete Report
 * - Executive Period Summary Report (Date / Month / Year)
 */
object DayAnalystPdfBuilder {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_L = 32f
    private const val MARGIN_R = 563f
    private const val CONTENT_W = MARGIN_R - MARGIN_L
    private const val MAX_Y = 786f

    fun resolveCleanPartyAddress(order: Order, parties: List<Party>): String {
        val partyFallback = parties.firstOrNull { p ->
            (order.partyId.isNotBlank() && p.id == order.partyId) ||
                p.name.trim().equals(order.partyName.trim(), ignoreCase = true)
        }?.gstOrAddress.orEmpty()
        val raw = order.partyGstOrAddress.trim().ifBlank { partyFallback.trim() }
        if (raw.isEmpty()) return ""
        val gst = order.extractedPartyGst(partyFallback)
        var cleaned = raw
        if (gst.isNotEmpty()) {
            cleaned = cleaned.replace(gst, "", ignoreCase = true)
        }
        cleaned = cleaned
            .replace(Regex("(?i)\\bGST(?:IN| NO\\.?| NUMBER)?\\s*[:\\-]?\\s*"), "")
            .replace(Regex("\\s*[|•,\\-]\\s*[|•,\\-]+"), ", ")
            .trim(' ', ',', '|', '-', '•', ':')
        val matchedWarehouse = OrderLocationGroup.fromLocationText(cleaned)
        return if (matchedWarehouse != null) {
            OrderLocationGroup.extractAreaDetail(cleaned, matchedWarehouse).trim()
        } else {
            cleaned
        }
    }

    fun resolveDeliveredByLabel(order: Order): String {
        val boy = order.deliveryBoyName.trim()
        if (boy.isNotBlank()) return boy
        val proofBy = order.deliveryProof()?.completedByEmail?.trim().orEmpty()
        if (proofBy.isNotBlank()) return proofBy
        return if (order.hasDeliveredPortion()) "Admin / Direct Delivered" else "Not Assigned"
    }

    fun resolveGodownLabel(order: Order): String {
        val grp = order.resolvedLocationGroup()?.label
        val raw = order.orderLocation.trim()
        return grp ?: raw.ifBlank { "General / Unassigned" }
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val clean = text.trim().replace("\r\n", "\n").replace("\r", "\n")
        if (clean.isEmpty()) return emptyList()
        val out = mutableListOf<String>()
        clean.split("\n").forEach { paragraph ->
            val words = paragraph.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) return@forEach
            var current = StringBuilder()
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = StringBuilder(candidate)
                } else {
                    if (current.isNotEmpty()) {
                        out.add(current.toString())
                        current = StringBuilder()
                    }
                    if (paint.measureText(word) <= maxWidth) {
                        current.append(word)
                    } else {
                        var chunk = StringBuilder()
                        for (ch in word) {
                            val next = chunk.toString() + ch
                            if (paint.measureText(next) <= maxWidth) {
                                chunk.append(ch)
                            } else {
                                if (chunk.isNotEmpty()) out.add(chunk.toString())
                                chunk = StringBuilder().append(ch)
                            }
                        }
                        if (chunk.isNotEmpty()) current = chunk
                    }
                }
            }
            if (current.isNotEmpty()) out.add(current.toString())
        }
        return out
    }

    private class PdfCanvasSession(
        val pdf: PdfDocument,
        val companyName: String,
        val reportTitle: String,
        val periodLabel: String,
        val subtitle: String,
        val accentColor: Int,
        val softAccentColor: Int,
        val logoBitmap: android.graphics.Bitmap?
    ) {
        val slateDark = Color.parseColor("#0F172A")
        val slateMid = Color.parseColor("#334155")
        val slateMuted = Color.parseColor("#64748B")
        val borderLight = Color.parseColor("#DCE3EE")
        val cardFillColor = Color.parseColor("#F8FAFC")
        val tableHeadColor = Color.parseColor("#EFF4FA")

        val accentFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor; style = Paint.Style.FILL }
        val softFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = softAccentColor; style = Paint.Style.FILL }
        val whiteFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardFillColor; style = Paint.Style.FILL }
        val tableHeadFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tableHeadColor; style = Paint.Style.FILL }
        val borderStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderLight
            style = Paint.Style.STROKE
            strokeWidth = 0.85f
        }
        val accentStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 1.0f
        }
        val linePaint = Paint().apply { color = borderLight; strokeWidth = 0.75f }

        val whiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 9.0f
        }
        val whiteRightBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10.0f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val whiteRightSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            textSize = 8.4f
            textAlign = Paint.Align.RIGHT
        }
        val sectionTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val boldBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 9.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMid
            textSize = 8.7f
        }
        val smallBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 8.3f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMuted
            textSize = 8.0f
        }
        val accentSmallBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 8.3f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rightBold = Paint(boldBody).apply { textAlign = Paint.Align.RIGHT }
        val rightBody = Paint(body).apply { textAlign = Paint.Align.RIGHT }
        val rightMuted = Paint(muted).apply { textAlign = Paint.Align.RIGHT }
        val kpiValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val kpiLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.0f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        private val generatedAt = BdEntFormatter.formatDateTime(System.currentTimeMillis())
        var pageNum = 1
        var currentPage: PdfDocument.Page = pdf.startPage(
            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
        )
        var canvas: Canvas = currentPage.canvas
        var y: Float = 98f

        init {
            drawFirstPageHeader()
        }

        private fun drawFirstPageHeader() {
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 84f, accentFill)
            var leftX = MARGIN_L
            if (logoBitmap != null) {
                canvas.drawRoundRect(RectF(28f, 14f, 80f, 66f), 10f, 10f, whiteFill)
                canvas.drawBitmap(
                    logoBitmap,
                    null,
                    RectF(31f, 17f, 77f, 63f),
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
                leftX = 90f
            }
            canvas.drawText(companyName.take(30), leftX, 33f, whiteTitle)
            canvas.drawText(reportTitle.take(44), leftX, 50f, whiteSub)
            if (subtitle.isNotBlank()) {
                canvas.drawText(subtitle.take(64), leftX, 66f, whiteSub)
            }
            canvas.drawText(periodLabel.take(26), MARGIN_R, 34f, whiteRightBold)
            canvas.drawText("Generated: $generatedAt", MARGIN_R, 52f, whiteRightSub)
            y = 98f
        }

        private fun drawContinuationHeader() {
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 44f, accentFill)
            val compactTitle = Paint(whiteTitle).apply { textSize = 12.5f }
            canvas.drawText("${companyName.take(24)} • ${reportTitle.take(28)}", MARGIN_L, 27f, compactTitle)
            canvas.drawText("$periodLabel  |  Page $pageNum", MARGIN_R, 27f, whiteRightBold)
            y = 60f
        }

        private fun drawFooter() {
            canvas.drawLine(MARGIN_L, 804f, MARGIN_R, 804f, linePaint)
            canvas.drawText(
                "${companyName.take(28)} • $reportTitle • $periodLabel".take(86),
                MARGIN_L,
                820f,
                muted
            )
            canvas.drawText("Page $pageNum", MARGIN_R, 820f, rightMuted)
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > MAX_Y) {
                drawFooter()
                pdf.finishPage(currentPage)
                pageNum += 1
                currentPage = pdf.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
                )
                canvas = currentPage.canvas
                drawContinuationHeader()
            }
        }

        fun drawSectionBanner(title: String, rightMeta: String = "") {
            ensureSpace(30f)
            val rect = RectF(MARGIN_L, y, MARGIN_R, y + 22f)
            canvas.drawRoundRect(rect, 6f, 6f, softFill)
            canvas.drawRoundRect(RectF(MARGIN_L, y, MARGIN_L + 4f, y + 22f), 2f, 2f, accentFill)
            canvas.drawText(title.take(58), MARGIN_L + 11f, y + 14.5f, sectionTitle)
            if (rightMeta.isNotBlank()) {
                canvas.drawText(rightMeta.take(36), MARGIN_R - 8f, y + 14.5f, rightMuted)
            }
            y += 29f
        }

        fun drawColoredKpiRow(tiles: List<Triple<String, String, Int>>, tileHeight: Float = 42f) {
            if (tiles.isEmpty()) return
            ensureSpace(tileHeight + 10f)
            val gap = 8f
            val tileW = (CONTENT_W - gap * (tiles.size - 1)) / tiles.size
            tiles.forEachIndexed { idx, (value, label, bgColor) ->
                val left = MARGIN_L + idx * (tileW + gap)
                val rect = RectF(left, y, left + tileW, y + tileHeight)
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor; style = Paint.Style.FILL }
                canvas.drawRoundRect(rect, 9f, 9f, fill)
                val cx = left + tileW / 2f
                canvas.drawText(value.take(12), cx, y + 20f, kpiValue)
                canvas.drawText(label.take(16), cx, y + 34f, kpiLabel)
            }
            y += tileHeight + 10f
        }

        fun drawOrderDetailCard(
            serialNo: Int,
            order: Order,
            partyAddress: String,
            godownLabel: String,
            orderBy: String,
            deliveredBy: String,
            dateText: String,
            statusBadge: String,
            badgeColor: Int,
            itemLines: List<String>
        ) {
            val innerW = CONTENT_W - 22f
            val partyWrapped = wrapText("#$serialNo  ${order.partyName.ifBlank { "Unnamed Party" }}", boldBody, innerW - 115f)
            val addrText = if (partyAddress.isNotBlank()) "Address: $partyAddress" else "Address: —"
            val addrWrapped = wrapText(addrText, body, innerW)
            val metaLine = buildString {
                append("Order By: ${orderBy.ifBlank { "Staff" }}")
                if (deliveredBy.isNotBlank()) append("   |   Delivered By: $deliveredBy")
                append("   |   Godown: $godownLabel")
            }
            val metaWrapped = wrapText(metaLine, smallBold, innerW)
            val wrappedItemRows = itemLines.flatMap { line -> wrapText("• $line", body, innerW - 6f) }

            val headerH = maxOf(1, partyWrapped.size) * 12.5f
            val addrH = addrWrapped.size * 11.5f
            val metaH = metaWrapped.size * 11.5f
            val itemsH = if (wrappedItemRows.isEmpty()) 13f else wrappedItemRows.size * 11.5f + 8f
            val totalCardH = 12f + headerH + addrH + metaH + itemsH + 10f

            // If card fits on one page, keep it together cleanly
            if (totalCardH < (MAX_Y - 75f)) {
                ensureSpace(totalCardH + 6f)
            } else {
                ensureSpace(70f)
            }

            val startY = y
            val cardTop = startY
            val cardBottom = (startY + totalCardH).coerceAtMost(MAX_Y - 2f)
            val rect = RectF(MARGIN_L, cardTop, MARGIN_R, cardBottom)
            canvas.drawRoundRect(rect, 7f, 7f, whiteFill)
            canvas.drawRoundRect(rect, 7f, 7f, borderStroke)
            val leftBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeColor; style = Paint.Style.FILL }
            canvas.drawRoundRect(RectF(MARGIN_L, cardTop, MARGIN_L + 3.5f, cardBottom), 2f, 2f, leftBarPaint)

            var curY = cardTop + 14f
            // Right-side Order # + Status pill + Date
            val pillW = (smallBold.measureText(statusBadge) + 14f).coerceIn(52f, 96f)
            val pillRect = RectF(MARGIN_R - pillW - 10f, cardTop + 5f, MARGIN_R - 10f, cardTop + 19f)
            val pillFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(30, Color.red(badgeColor), Color.green(badgeColor), Color.blue(badgeColor))
                style = Paint.Style.FILL
            }
            val pillText = Paint(smallBold).apply { color = badgeColor; textAlign = Paint.Align.CENTER; textSize = 7.6f }
            canvas.drawRoundRect(pillRect, 9f, 9f, pillFill)
            canvas.drawText(statusBadge, pillRect.centerX(), cardTop + 14.5f, pillText)
            canvas.drawText("${order.orderNumber} • $dateText", MARGIN_R - 10f, cardTop + 29f, rightMuted)

            // Party Name
            partyWrapped.forEach { line ->
                canvas.drawText(line, MARGIN_L + 11f, curY, boldBody)
                curY += 12.5f
            }
            // Party Address
            addrWrapped.forEach { line ->
                canvas.drawText(line, MARGIN_L + 11f, curY, body)
                curY += 11.5f
            }
            // Staff / Delivery Boy / Godown metadata
            curY += 2f
            metaWrapped.forEach { line ->
                canvas.drawText(line, MARGIN_L + 11f, curY, smallBold)
                curY += 11.5f
            }

            // Divider before items
            curY += 2f
            canvas.drawLine(MARGIN_L + 11f, curY, MARGIN_R - 10f, curY, linePaint)
            curY += 11f

            if (wrappedItemRows.isEmpty()) {
                canvas.drawText("• No line items recorded", MARGIN_L + 14f, curY, muted)
                curY += 11.5f
            } else {
                wrappedItemRows.forEach { line ->
                    if (curY + 13f > MAX_Y) {
                        y = MAX_Y + 1f
                        ensureSpace(24f)
                        curY = y + 10f
                    }
                    canvas.drawText(line, MARGIN_L + 14f, curY, body)
                    curY += 11.5f
                }
            }

            y = maxOf(cardBottom, curY + 4f) + 6f
        }

        fun drawItemSummaryTable(title: String, rows: List<Triple<String, Int, String>>) {
            if (rows.isEmpty()) return
            drawSectionBanner(title, "${rows.size} Items")
            ensureSpace(22f)
            canvas.drawRect(MARGIN_L, y, MARGIN_R, y + 18f, tableHeadFill)
            canvas.drawText("Item Name", MARGIN_L + 8f, y + 12f, smallBold)
            canvas.drawText("Orders", MARGIN_R - 115f, y + 12f, rightBold)
            canvas.drawText("Total Qty", MARGIN_R - 8f, y + 12f, rightBold)
            y += 20f

            rows.forEachIndexed { idx, (itemName, orderCnt, qtyText) ->
                ensureSpace(17f)
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN_L, y - 2f, MARGIN_R, y + 14f, cardFill)
                }
                canvas.drawText(itemName.take(56), MARGIN_L + 8f, y + 9.5f, body)
                canvas.drawText(orderCnt.toString(), MARGIN_R - 115f, y + 9.5f, rightBody)
                canvas.drawText(qtyText.take(18), MARGIN_R - 8f, y + 9.5f, rightBold)
                y += 15f
                canvas.drawLine(MARGIN_L, y, MARGIN_R, y, linePaint)
            }
            y += 10f
        }

        fun finish(): PdfDocument {
            drawFooter()
            pdf.finishPage(currentPage)
            return pdf
        }
    }

    private fun extractItemsForStatus(order: Order, statusType: AnalystStatusPdfType): List<String> {
        return when (statusType) {
            AnalystStatusPdfType.PENDING -> {
                val pending = order.strictPendingItemsWithIndex().map { (_, it) ->
                    val qty = order.itemPendingQty(it).takeIf { q -> q > 0.0001 } ?: it.quantity
                    "${it.productName.trim()} — ${BdEntFormatter.formatQty(qty)} ${it.unit.ifBlank { "Pcs" }} (Pending)"
                }
                if (pending.isNotEmpty()) pending
                else order.items.map {
                    "${it.productName.trim()} — ${BdEntFormatter.formatQty(it.quantity)} ${it.unit.ifBlank { "Pcs" }} (Pending)"
                }
            }
            AnalystStatusPdfType.DISPATCHED -> {
                val disp = order.dispatchedItemsWithIndex().map { (_, it) ->
                    "${it.productName.trim()} — ${BdEntFormatter.formatQty(it.quantity)} ${it.unit.ifBlank { "Pcs" }} (Dispatched)"
                }
                if (disp.isNotEmpty()) disp
                else order.items.map {
                    "${it.productName.trim()} — ${BdEntFormatter.formatQty(it.quantity)} ${it.unit.ifBlank { "Pcs" }} (Dispatched)"
                }
            }
            AnalystStatusPdfType.DELIVERED -> {
                val deliv = order.deliveredPortionItemsPreview().map { "$it (Delivered)" }
                if (deliv.isNotEmpty()) deliv
                else order.items.map {
                    "${it.productName.trim()} — ${BdEntFormatter.formatQty(it.quantity)} ${it.unit.ifBlank { "Pcs" }} (Delivered)"
                }
            }
            AnalystStatusPdfType.NOT_STOCK -> {
                val ns = order.notStockItemsWithIndex().map { (_, it) ->
                    val qty = order.itemPendingQty(it).takeIf { q -> q > 0.0001 } ?: it.quantity
                    "${it.productName.trim()} — ${BdEntFormatter.formatQty(qty)} ${it.unit.ifBlank { "Pcs" }} (Not Stock)"
                }
                if (ns.isNotEmpty()) ns
                else order.items.map {
                    "${it.productName.trim()} — ${BdEntFormatter.formatQty(it.quantity)} ${it.unit.ifBlank { "Pcs" }} (Not Stock)"
                }
            }
        }
    }

    private fun aggregateStatusItemSummary(
        orders: List<Order>,
        statusType: AnalystStatusPdfType
    ): List<Triple<String, Int, String>> {
        data class Acc(val name: String, val unit: String, val ids: MutableSet<String> = mutableSetOf(), var qty: Double = 0.0)
        val map = linkedMapOf<String, Acc>()
        orders.forEach { order ->
            val relevant: List<Pair<OrderLineItem, Double>> = when (statusType) {
                AnalystStatusPdfType.PENDING -> order.strictPendingItemsWithIndex().map { (_, it) ->
                    it to (order.itemPendingQty(it).takeIf { q -> q > 0.0001 } ?: it.quantity)
                }
                AnalystStatusPdfType.DISPATCHED -> order.dispatchedItemsWithIndex().map { (_, it) ->
                    it to it.quantity
                }
                AnalystStatusPdfType.DELIVERED -> order.items.mapNotNull { it ->
                    if (it.isFullyTrashed()) return@mapNotNull null
                    val q = if (order.isDeliveredOrderRecord()) {
                        order.itemDeliveredQty(it).takeIf { v -> v > 0.0001 } ?: maxOf(0.0, it.quantity - it.resolvedTrashedQty())
                    } else if (order.isItemDelivered(it) || order.itemDeliveredQty(it) > 0.0001) {
                        order.itemDeliveredQty(it)
                    } else 0.0
                    if (q > 0.0001) it to q else null
                }
                AnalystStatusPdfType.NOT_STOCK -> order.notStockItemsWithIndex().map { (_, it) ->
                    it to (order.itemPendingQty(it).takeIf { q -> q > 0.0001 } ?: it.quantity)
                }
            }
            relevant.forEach { (item, qty) ->
                val clean = item.productName.trim().ifBlank { "Unnamed Item" }
                val unit = item.unit.trim().ifBlank { "Pcs" }
                val key = "${clean.lowercase(Locale.ROOT)}::$unit"
                val acc = map.getOrPut(key) { Acc(clean, unit) }
                acc.ids.add(order.id)
                acc.qty += qty
            }
        }
        return map.values
            .sortedByDescending { it.qty }
            .map { Triple(it.name, it.ids.size, "${BdEntFormatter.formatQty(it.qty)} ${it.unit}") }
    }

    fun buildStatusOrdersPdfDocument(
        context: Context,
        company: CompanyDetails,
        periodLabel: String,
        scopeLabel: String,
        godownLabel: String,
        statusType: AnalystStatusPdfType,
        orders: List<Order>,
        parties: List<Party>
    ): PdfDocument {
        val logoBitmap = CompanyDetailsStore.loadLogoBitmap(context, targetSizePx = 120)
        val accent = Color.parseColor(statusType.accentHex)
        val soft = Color.parseColor(statusType.softBgHex)
        val session = PdfCanvasSession(
            pdf = PdfDocument(),
            companyName = company.companyName.ifBlank { "BD Enterprises" },
            reportTitle = statusType.titleEn,
            periodLabel = periodLabel,
            subtitle = "Godown: $godownLabel  •  Scope: $scopeLabel",
            accentColor = accent,
            softAccentColor = soft,
            logoBitmap = logoBitmap
        )

        val itemSummary = aggregateStatusItemSummary(orders, statusType)
        val uniqueParties = orders.map { it.partyName.trim().lowercase(Locale.ROOT) }.distinct().size
        val uniqueStaff = orders.map { it.createdByName.trim().ifBlank { "Staff" }.lowercase(Locale.ROOT) }.distinct().size

        session.drawColoredKpiRow(
            listOf(
                Triple(orders.size.toString(), "${statusType.badgeLabel} ORDERS", accent),
                Triple(itemSummary.size.toString(), "UNIQUE ITEMS", Color.parseColor("#2563EB")),
                Triple(uniqueParties.toString(), "PARTIES", Color.parseColor("#0D9488")),
                Triple(uniqueStaff.toString(), "STAFF", Color.parseColor("#475569"))
            )
        )

        session.drawSectionBanner(
            "${statusType.badgeLabel} ORDER DETAILS ($godownLabel)",
            "${orders.size} Orders"
        )

        if (orders.isEmpty()) {
            session.ensureSpace(24f)
            session.canvas.drawText("No ${statusType.badgeLabel.lowercase()} orders found for this selection.", MARGIN_L + 8f, session.y + 12f, session.muted)
            session.y += 24f
        } else {
            orders.forEachIndexed { idx, order ->
                val addr = resolveCleanPartyAddress(order, parties)
                val dateMs = if (statusType == AnalystStatusPdfType.DELIVERED) {
                    order.deliveredPortionTimestampMillis()
                } else {
                    order.placedDateTimeMillis()
                }
                val dateStr = BdEntFormatter.formatDate(dateMs)
                val items = extractItemsForStatus(order, statusType)
                session.drawOrderDetailCard(
                    serialNo = idx + 1,
                    order = order,
                    partyAddress = addr,
                    godownLabel = resolveGodownLabel(order),
                    orderBy = order.createdByName.ifBlank { "Staff" },
                    deliveredBy = resolveDeliveredByLabel(order),
                    dateText = dateStr,
                    statusBadge = statusType.badgeLabel,
                    badgeColor = accent,
                    itemLines = items
                )
            }
        }

        if (itemSummary.isNotEmpty()) {
            session.drawItemSummaryTable(
                title = "ITEM-WISE ${statusType.badgeLabel} QUANTITY SUMMARY",
                rows = itemSummary
            )
        }

        return session.finish()
    }

    fun buildStaffWorkingPdfDocument(
        context: Context,
        company: CompanyDetails,
        periodLabel: String,
        staffList: List<DayStaffWorkingDetail>,
        parties: List<Party>,
        singleStaffTitle: String? = null
    ): PdfDocument {
        val logoBitmap = CompanyDetailsStore.loadLogoBitmap(context, targetSizePx = 120)
        val accent = Color.parseColor("#1D4ED8")
        val soft = Color.parseColor("#EFF6FF")
        val title = if (singleStaffTitle != null) {
            "STAFF WORKING REPORT — ${singleStaffTitle.uppercase(Locale.ROOT)}"
        } else {
            "ALL STAFF WORKING FULL REPORT"
        }
        val session = PdfCanvasSession(
            pdf = PdfDocument(),
            companyName = company.companyName.ifBlank { "BD Enterprises" },
            reportTitle = title,
            periodLabel = periodLabel,
            subtitle = "Orders Placed • PI • Estimates • Deliveries • Deleted Activity",
            accentColor = accent,
            softAccentColor = soft,
            logoBitmap = logoBitmap
        )

        val totalOrders = staffList.sumOf { it.ordersPlaced.size }
        val totalPis = staffList.sumOf { it.pisCreated.size }
        val totalEst = staffList.sumOf { it.estimatesCreated.size }
        val totalDeleted = staffList.sumOf { it.deletedEntries.size }

        session.drawColoredKpiRow(
            listOf(
                Triple(totalOrders.toString(), "ORDERS", Color.parseColor("#2563EB")),
                Triple(totalPis.toString(), "PI CREATED", Color.parseColor("#0D9488")),
                Triple(totalEst.toString(), "ESTIMATES", Color.parseColor("#EA580C")),
                Triple(totalDeleted.toString(), "DELETED", Color.parseColor("#DC2626"))
            )
        )

        if (staffList.isEmpty()) {
            session.ensureSpace(24f)
            session.canvas.drawText("No staff activity recorded in this period.", MARGIN_L + 8f, session.y + 12f, session.muted)
            return session.finish()
        }

        staffList.forEach { staff ->
            session.drawSectionBanner(
                "STAFF: ${staff.staffName.uppercase(Locale.ROOT)}",
                "Ord: ${staff.ordersPlaced.size} • PI: ${staff.pisCreated.size} • Est: ${staff.estimatesCreated.size} • Del: ${staff.deletedEntries.size}"
            )

            // Staff quick status bar
            session.drawColoredKpiRow(
                listOf(
                    Triple(staff.pendingCount.toString(), "PENDING", Color.parseColor("#F85E5A")),
                    Triple(staff.dispatchedCount.toString(), "DISPATCH", Color.parseColor("#F5A623")),
                    Triple(staff.deliveredCount.toString(), "DELIVERED", Color.parseColor("#22C37E")),
                    Triple(staff.notStockCount.toString(), "NOT STOCK", Color.parseColor("#A864F5"))
                ),
                tileHeight = 36f
            )

            // 1. Orders Placed by this Staff (ONLY Party Name & Address + Full Items + Order By + Delivered By)
            if (staff.ordersPlaced.isNotEmpty()) {
                session.ensureSpace(18f)
                session.canvas.drawText("Orders Placed (${staff.ordersPlaced.size}):", MARGIN_L + 4f, session.y + 10f, session.boldBody)
                session.y += 16f
                staff.ordersPlaced.forEachIndexed { idx, order ->
                    val status = order.resolvedStatus()
                    val bColor = when (status) {
                        OrderStatus.DELIVERED -> Color.parseColor("#15803D")
                        OrderStatus.DISPATCHED -> Color.parseColor("#D97706")
                        OrderStatus.NOT_STOCK -> Color.parseColor("#7C3AED")
                        OrderStatus.CANCELLED -> Color.parseColor("#475569")
                        OrderStatus.PENDING -> Color.parseColor("#DC2626")
                    }
                    val fullItems = order.items.map { item ->
                        val stLbl = order.itemResolvedStatus(item).label
                        "${item.productName.trim()} — ${BdEntFormatter.formatQty(item.quantity)} ${item.unit.ifBlank { "Pcs" }} [$stLbl]"
                    }
                    session.drawOrderDetailCard(
                        serialNo = idx + 1,
                        order = order,
                        partyAddress = resolveCleanPartyAddress(order, parties),
                        godownLabel = resolveGodownLabel(order),
                        orderBy = order.createdByName.ifBlank { staff.staffName },
                        deliveredBy = resolveDeliveredByLabel(order),
                        dateText = BdEntFormatter.formatDate(order.placedDateTimeMillis()),
                        statusBadge = status.label.uppercase(Locale.ROOT),
                        badgeColor = bColor,
                        itemLines = fullItems
                    )
                }
            }

            // 2. PIs Created by this Staff
            if (staff.pisCreated.isNotEmpty()) {
                session.ensureSpace(18f)
                session.canvas.drawText("PI Created (${staff.pisCreated.size}):", MARGIN_L + 4f, session.y + 10f, session.boldBody)
                session.y += 16f
                staff.pisCreated.forEachIndexed { idx, pi ->
                    val piItems = pi.items.map { item ->
                        "${item.productName.trim()} — ${BdEntFormatter.formatQty(item.quantity)} ${item.unit.ifBlank { "Pcs" }}"
                    }
                    session.drawOrderDetailCard(
                        serialNo = idx + 1,
                        order = pi,
                        partyAddress = resolveCleanPartyAddress(pi, parties),
                        godownLabel = resolveGodownLabel(pi),
                        orderBy = pi.createdByName.ifBlank { staff.staffName },
                        deliveredBy = "",
                        dateText = BdEntFormatter.formatDate(pi.placedDateTimeMillis()),
                        statusBadge = "PI",
                        badgeColor = Color.parseColor("#0D9488"),
                        itemLines = piItems
                    )
                }
            }

            // 3. Estimates Created by this Staff
            if (staff.estimatesCreated.isNotEmpty()) {
                session.ensureSpace(18f)
                session.canvas.drawText("Sale Estimates Created (${staff.estimatesCreated.size}):", MARGIN_L + 4f, session.y + 10f, session.boldBody)
                session.y += 16f
                staff.estimatesCreated.forEachIndexed { idx, est ->
                    val estItems = est.items.map { item ->
                        "${item.productName.trim()} — ${BdEntFormatter.formatQty(item.quantity)} ${item.unit.ifBlank { "Pcs" }}"
                    }
                    session.drawOrderDetailCard(
                        serialNo = idx + 1,
                        order = est,
                        partyAddress = resolveCleanPartyAddress(est, parties),
                        godownLabel = resolveGodownLabel(est),
                        orderBy = est.createdByName.ifBlank { staff.staffName },
                        deliveredBy = "",
                        dateText = BdEntFormatter.formatDate(est.placedDateTimeMillis()),
                        statusBadge = "ESTIMATE",
                        badgeColor = Color.parseColor("#EA580C"),
                        itemLines = estItems
                    )
                }
            }

            // 4. Orders Delivered by this Staff (Delivery Boy deliveries)
            if (staff.deliveriesDone.isNotEmpty()) {
                session.ensureSpace(18f)
                session.canvas.drawText("Orders Delivered By ${staff.staffName} (${staff.deliveriesDone.size}):", MARGIN_L + 4f, session.y + 10f, session.boldBody)
                session.y += 16f
                staff.deliveriesDone.forEachIndexed { idx, ord ->
                    val delivItems = ord.deliveredPortionItemsPreview().ifEmpty {
                        ord.items.map { "${it.productName.trim()} — ${BdEntFormatter.formatQty(it.quantity)} ${it.unit.ifBlank { "Pcs" }}" }
                    }
                    session.drawOrderDetailCard(
                        serialNo = idx + 1,
                        order = ord,
                        partyAddress = resolveCleanPartyAddress(ord, parties),
                        godownLabel = resolveGodownLabel(ord),
                        orderBy = ord.createdByName.ifBlank { "Staff" },
                        deliveredBy = staff.staffName,
                        dateText = BdEntFormatter.formatDate(ord.deliveredPortionTimestampMillis()),
                        statusBadge = "DELIVERED",
                        badgeColor = Color.parseColor("#15803D"),
                        itemLines = delivItems
                    )
                }
            }

            // 5. Deleted Entries by this Staff
            if (staff.deletedEntries.isNotEmpty()) {
                session.ensureSpace(24f)
                val delPaint = Paint(session.boldBody).apply { color = Color.parseColor("#B91C1C") }
                session.canvas.drawText("Deleted Entries (${staff.deletedEntries.size}):", MARGIN_L + 4f, session.y + 10f, delPaint)
                session.y += 16f
                staff.deletedEntries.forEach { del ->
                    val line1 = "[${del.entityType.ifBlank { "ENTRY" }}] ${del.title}"
                    val line2 = buildString {
                        if (del.subtitle.isNotBlank()) append(del.subtitle)
                        if (del.details.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(del.details.take(120))
                        }
                        val ms = del.effectiveDeletedMillis()
                        if (ms > 0L) {
                            if (isNotEmpty()) append(" • ")
                            append("Deleted: ${BdEntFormatter.formatDateTime(ms)}")
                        }
                    }
                    val w1 = wrapText(line1, session.smallBold, CONTENT_W - 22f)
                    val w2 = wrapText(line2, session.muted, CONTENT_W - 22f)
                    val boxH = w1.size * 11.5f + w2.size * 10.5f + 12f
                    session.ensureSpace(boxH + 4f)
                    val r = RectF(MARGIN_L, session.y, MARGIN_R, session.y + boxH)
                    val redSoft = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FEF2F2"); style = Paint.Style.FILL }
                    val redBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FCA5A5"); style = Paint.Style.STROKE; strokeWidth = 0.8f }
                    session.canvas.drawRoundRect(r, 6f, 6f, redSoft)
                    session.canvas.drawRoundRect(r, 6f, 6f, redBorder)
                    var dy = session.y + 12f
                    w1.forEach { l ->
                        session.canvas.drawText(l, MARGIN_L + 10f, dy, delPaint)
                        dy += 11.5f
                    }
                    w2.forEach { l ->
                        session.canvas.drawText(l, MARGIN_L + 10f, dy, session.muted)
                        dy += 10.5f
                    }
                    session.y += boxH + 5f
                }
            }
            session.y += 8f
        }

        return session.finish()
    }

    fun buildGodownFullPdfDocument(
        context: Context,
        company: CompanyDetails,
        periodLabel: String,
        godown: DayGodownFullReport,
        parties: List<Party>
    ): PdfDocument {
        val logoBitmap = CompanyDetailsStore.loadLogoBitmap(context, targetSizePx = 120)
        val accent = Color.parseColor("#0F3D91")
        val soft = Color.parseColor("#EFF6FF")
        val session = PdfCanvasSession(
            pdf = PdfDocument(),
            companyName = company.companyName.ifBlank { "BD Enterprises" },
            reportTitle = "GODOWN REPORT — ${godown.godownLabel.uppercase(Locale.ROOT)}",
            periodLabel = periodLabel,
            subtitle = "Pending • Dispatched • Delivered • Not Stock Breakdown",
            accentColor = accent,
            softAccentColor = soft,
            logoBitmap = logoBitmap
        )

        session.drawColoredKpiRow(
            listOf(
                Triple(godown.pendingOrders.size.toString(), "PENDING", Color.parseColor("#F85E5A")),
                Triple(godown.dispatchedOrders.size.toString(), "DISPATCH", Color.parseColor("#F5A623")),
                Triple(godown.deliveredOrders.size.toString(), "DELIVERED", Color.parseColor("#22C37E")),
                Triple(godown.notStockOrders.size.toString(), "NOT STOCK", Color.parseColor("#A864F5"))
            )
        )

        val blocks = listOf(
            Triple(AnalystStatusPdfType.PENDING, godown.pendingOrders, "PENDING ORDERS"),
            Triple(AnalystStatusPdfType.DISPATCHED, godown.dispatchedOrders, "DISPATCHED ORDERS"),
            Triple(AnalystStatusPdfType.NOT_STOCK, godown.notStockOrders, "NOT STOCK ORDERS"),
            Triple(AnalystStatusPdfType.DELIVERED, godown.deliveredOrders, "DELIVERED ORDERS")
        )
        blocks.forEach { (st, list, heading) ->
            if (list.isNotEmpty()) {
                session.drawSectionBanner("$heading — ${godown.godownLabel}", "${list.size} Orders")
                val c = Color.parseColor(st.accentHex)
                list.forEachIndexed { idx, order ->
                    val dateMs = if (st == AnalystStatusPdfType.DELIVERED) order.deliveredPortionTimestampMillis() else order.placedDateTimeMillis()
                    session.drawOrderDetailCard(
                        serialNo = idx + 1,
                        order = order,
                        partyAddress = resolveCleanPartyAddress(order, parties),
                        godownLabel = godown.godownLabel,
                        orderBy = order.createdByName.ifBlank { "Staff" },
                        deliveredBy = resolveDeliveredByLabel(order),
                        dateText = BdEntFormatter.formatDate(dateMs),
                        statusBadge = st.badgeLabel,
                        badgeColor = c,
                        itemLines = extractItemsForStatus(order, st)
                    )
                }
            }
        }

        if (godown.pendingItemSummary.isNotEmpty()) {
            session.drawItemSummaryTable(
                title = "PENDING ITEM QUANTITIES — ${godown.godownLabel.uppercase(Locale.ROOT)}",
                rows = godown.pendingItemSummary.map {
                    Triple(it.itemName, it.orderCount, "${BdEntFormatter.formatQty(it.pendingQty)} ${it.unit}")
                }
            )
        }

        return session.finish()
    }

    fun buildExecutiveSummaryPdfDocument(
        context: Context,
        company: CompanyDetails,
        data: DayAnalystReportData
    ): PdfDocument {
        val logoBitmap = CompanyDetailsStore.loadLogoBitmap(context, targetSizePx = 120)
        val accent = Color.parseColor("#0F3D91")
        val soft = Color.parseColor("#EFF6FF")
        val modeHeading = when (data.periodMode) {
            DayAnalystPeriodMode.DATE -> "DAILY ANALYST EXECUTIVE REPORT"
            DayAnalystPeriodMode.MONTH -> "MONTHLY ANALYST EXECUTIVE REPORT"
            DayAnalystPeriodMode.YEAR -> "YEARLY ANALYST EXECUTIVE REPORT"
        }
        val session = PdfCanvasSession(
            pdf = PdfDocument(),
            companyName = company.companyName.ifBlank { "BD Enterprises" },
            reportTitle = modeHeading,
            periodLabel = data.dateLabel,
            subtitle = "Orders • Pending • Dispatch • Delivered • Not Stock • Estimates • PI",
            accentColor = accent,
            softAccentColor = soft,
            logoBitmap = logoBitmap
        )

        // Row 1: 4 status tiles matching Day Analyst UI
        session.drawColoredKpiRow(
            listOf(
                Triple(data.dayPendingOrders.size.toString(), "PENDING", Color.parseColor("#F85E5A")),
                Triple(data.dayDispatchedOrders.size.toString(), "DISPATCH", Color.parseColor("#F5A623")),
                Triple(data.dayDeliveredOrders.size.toString(), "DELIVERED", Color.parseColor("#22C37E")),
                Triple(data.dayNotStockOrders.size.toString(), "NOT STOCK", Color.parseColor("#A864F5"))
            )
        )
        // Row 2: Orders, Estimates, PI
        session.drawColoredKpiRow(
            listOf(
                Triple(data.dayTrackableOrders.size.toString(), "TOTAL ORDERS", Color.parseColor("#2563EB")),
                Triple(data.estimates.size.toString(), "ESTIMATES", Color.parseColor("#EA580C")),
                Triple(data.purchaseOrders.size.toString(), "PI COUNT", Color.parseColor("#0D9488"))
            ),
            tileHeight = 38f
        )

        // Godown summary table
        if (data.godownFullReports.isNotEmpty()) {
            session.drawSectionBanner("GODOWN-WISE SUMMARY", "${data.godownFullReports.size} Godowns")
            session.ensureSpace(20f)
            session.canvas.drawRect(MARGIN_L, session.y, MARGIN_R, session.y + 18f, session.tableHeadFill)
            session.canvas.drawText("Godown / Warehouse", MARGIN_L + 8f, session.y + 12f, session.smallBold)
            session.canvas.drawText("Pending", 355f, session.y + 12f, session.rightBold)
            session.canvas.drawText("Dispatch", 425f, session.y + 12f, session.rightBold)
            session.canvas.drawText("Delivered", 495f, session.y + 12f, session.rightBold)
            session.canvas.drawText("Not Stock", MARGIN_R - 8f, session.y + 12f, session.rightBold)
            session.y += 20f
            data.godownFullReports.forEachIndexed { idx, g ->
                session.ensureSpace(17f)
                if (idx % 2 == 1) session.canvas.drawRect(MARGIN_L, session.y - 2f, MARGIN_R, session.y + 14f, session.cardFill)
                session.canvas.drawText(g.godownLabel.take(36), MARGIN_L + 8f, session.y + 9.5f, session.boldBody)
                session.canvas.drawText(g.pendingOrders.size.toString(), 355f, session.y + 9.5f, session.rightBody)
                session.canvas.drawText(g.dispatchedOrders.size.toString(), 425f, session.y + 9.5f, session.rightBody)
                session.canvas.drawText(g.deliveredOrders.size.toString(), 495f, session.y + 9.5f, session.rightBody)
                session.canvas.drawText(g.notStockOrders.size.toString(), MARGIN_R - 8f, session.y + 9.5f, session.rightBody)
                session.y += 15f
                session.canvas.drawLine(MARGIN_L, session.y, MARGIN_R, session.y, session.linePaint)
            }
            session.y += 10f
        }

        // Staff summary table
        if (data.staffWorkingDetails.isNotEmpty()) {
            session.drawSectionBanner("STAFF WORKING SUMMARY", "${data.staffWorkingDetails.size} Staff")
            session.ensureSpace(20f)
            session.canvas.drawRect(MARGIN_L, session.y, MARGIN_R, session.y + 18f, session.tableHeadFill)
            session.canvas.drawText("Staff Name", MARGIN_L + 8f, session.y + 12f, session.smallBold)
            session.canvas.drawText("Orders", 300f, session.y + 12f, session.rightBold)
            session.canvas.drawText("PI", 355f, session.y + 12f, session.rightBold)
            session.canvas.drawText("Est.", 410f, session.y + 12f, session.rightBold)
            session.canvas.drawText("Deliv.", 480f, session.y + 12f, session.rightBold)
            session.canvas.drawText("Deleted", MARGIN_R - 8f, session.y + 12f, session.rightBold)
            session.y += 20f
            data.staffWorkingDetails.forEachIndexed { idx, s ->
                session.ensureSpace(17f)
                if (idx % 2 == 1) session.canvas.drawRect(MARGIN_L, session.y - 2f, MARGIN_R, session.y + 14f, session.cardFill)
                session.canvas.drawText(s.staffName.take(30), MARGIN_L + 8f, session.y + 9.5f, session.boldBody)
                session.canvas.drawText(s.ordersPlaced.size.toString(), 300f, session.y + 9.5f, session.rightBody)
                session.canvas.drawText(s.pisCreated.size.toString(), 355f, session.y + 9.5f, session.rightBody)
                session.canvas.drawText(s.estimatesCreated.size.toString(), 410f, session.y + 9.5f, session.rightBody)
                session.canvas.drawText((s.deliveredCount + s.deliveriesDone.size).toString(), 480f, session.y + 9.5f, session.rightBody)
                session.canvas.drawText(s.deletedEntries.size.toString(), MARGIN_R - 8f, session.y + 9.5f, session.rightBody)
                session.y += 15f
                session.canvas.drawLine(MARGIN_L, session.y, MARGIN_R, session.y, session.linePaint)
            }
            session.y += 10f
        }

        // Pending orders detail block
        if (data.dayPendingOrders.isNotEmpty()) {
            session.drawSectionBanner("PENDING ORDERS (${data.dateLabel})", "${data.dayPendingOrders.size} Orders")
            data.dayPendingOrders.forEachIndexed { idx, order ->
                session.drawOrderDetailCard(
                    serialNo = idx + 1,
                    order = order,
                    partyAddress = resolveCleanPartyAddress(order, data.parties),
                    godownLabel = resolveGodownLabel(order),
                    orderBy = order.createdByName.ifBlank { "Staff" },
                    deliveredBy = resolveDeliveredByLabel(order),
                    dateText = BdEntFormatter.formatDate(order.placedDateTimeMillis()),
                    statusBadge = "PENDING",
                    badgeColor = Color.parseColor("#DC2626"),
                    itemLines = extractItemsForStatus(order, AnalystStatusPdfType.PENDING)
                )
            }
        }

        // Delivered orders detail block
        if (data.dayDeliveredOrders.isNotEmpty()) {
            session.drawSectionBanner("DELIVERED ORDERS (${data.dateLabel})", "${data.dayDeliveredOrders.size} Orders")
            data.dayDeliveredOrders.forEachIndexed { idx, order ->
                session.drawOrderDetailCard(
                    serialNo = idx + 1,
                    order = order,
                    partyAddress = resolveCleanPartyAddress(order, data.parties),
                    godownLabel = resolveGodownLabel(order),
                    orderBy = order.createdByName.ifBlank { "Staff" },
                    deliveredBy = resolveDeliveredByLabel(order),
                    dateText = BdEntFormatter.formatDate(order.deliveredPortionTimestampMillis()),
                    statusBadge = "DELIVERED",
                    badgeColor = Color.parseColor("#15803D"),
                    itemLines = extractItemsForStatus(order, AnalystStatusPdfType.DELIVERED)
                )
            }
        }

        return session.finish()
    }

    fun sharePdfDocument(
        context: Context,
        pdfDocument: PdfDocument,
        fileName: String,
        subject: String,
        chooserTitle: String
    ): Result<Unit> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val pdfFile = File(exportDir, fileName)
        try {
            pdfFile.outputStream().use { out -> pdfDocument.writeTo(out) }
        } finally {
            pdfDocument.close()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun savePdfDocumentToDownloads(
        context: Context,
        pdfDocument: PdfDocument,
        fileName: String
    ): Result<ExportImportUtils.DownloadedPdfResult> = runCatching {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/BD_Ent_Reports")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Unable to create PDF in Downloads.")
                try {
                    resolver.openOutputStream(uri)?.use { out -> pdfDocument.writeTo(out) }
                        ?: throw IllegalStateException("Unable to write PDF.")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
                ExportImportUtils.DownloadedPdfResult(
                    uri = uri,
                    fileName = fileName,
                    locationLabel = "Downloads/BD_Ent_Reports/$fileName"
                )
            } else {
                val downloadsDir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir,
                    "BD_Ent_Reports"
                ).apply { mkdirs() }
                val pdfFile = File(downloadsDir, fileName)
                pdfFile.outputStream().use { out -> pdfDocument.writeTo(out) }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
                ExportImportUtils.DownloadedPdfResult(
                    uri = uri,
                    fileName = fileName,
                    locationLabel = "Downloads/BD_Ent_Reports/$fileName"
                )
            }
        } finally {
            pdfDocument.close()
        }
    }
}
