package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import com.example.R
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Executive multi-page A4 Letterhead PDF & Print generator for Sale Estimates and Proforma Invoices (PI).
 *
 * Design faithfully matches the user's two-page letterhead format:
 * - Full-bleed angled burnt-orange, vibrant-orange & deep-navy geometric ribbons at top and bottom of every page.
 * - 3-column header on EVERY page:
 *     Left   : Document title ("SALE ESTIMATE" / "PROFORMA INVOICE", with "(Page N)" on Page 2+), Doc No, Date, Place of Supply.
 *     Center : Active Firm Logo (BD Enterprises / Sharda Sales Corp. / Shree Narayan Group).
 *     Right  : Firm Name + Financial Year, GSTIN/UIN, MSME Reg No, Office, Godown, State Name & Code, Email, Contact.
 * - Page 1 only: Two-column BANK DETAILS / PAYMENT INFO (left) and PARTY / CLIENT DETAILS (right).
 * - Clean minimalist items table: S.NO. (01, 02...), ITEM DESCRIPTION, HSN/SAC, PRICE (₹), QTY, CGST, SGST, TOTAL (₹).
 * - Automatic pagination across Page 2, Page 3, ... in the exact same format as items grow.
 * - Non-final pages display "Page X of Y — Continued on next page..." WITHOUT Authorised Signatory.
 * - LAST PAGE ONLY displays Total In Words, Subtotal, Discount (if any), CGST, SGST, Freight (if any),
 *   Grand Total, and right-aligned "For <FIRM NAME>" + "Authorised Signatory" signature block.
 */
object EstimatePiPdfGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_LEFT = 34f
    private const val MARGIN_RIGHT = 561f

    // Exact letterhead brand palette
    private val COLOR_BURNT_ORANGE = Color.parseColor("#B83B1D")
    private val COLOR_VIBRANT_ORANGE = Color.parseColor("#F37021")
    private val COLOR_DEEP_NAVY = Color.parseColor("#153B63")
    private val COLOR_TITLE_ORANGE = Color.parseColor("#B84A24")
    private val COLOR_INK_DARK = Color.parseColor("#111827")
    private val COLOR_INK_BODY = Color.parseColor("#1F2937")
    private val COLOR_INK_MUTED = Color.parseColor("#4B5563")
    private val COLOR_RULE_DARK = Color.parseColor("#1E293B")
    private val COLOR_RULE_LIGHT = Color.parseColor("#CBD5E1")

    // Column anchors (within 34f..561f)
    private const val COL_SNO_CENTER = 49f
    private const val COL_DESC_LEFT = 68f
    private const val COL_DESC_MAX_W = 170f
    private const val COL_HSN_CENTER = 269f
    private const val COL_PRICE_RIGHT = 362f
    private const val COL_QTY_CENTER = 391f
    private const val COL_CGST_CENTER = 433f
    private const val COL_SGST_CENTER = 469f
    private const val COL_TOTAL_RIGHT = 559f

    private data class PreparedRow(
        val serialLabel: String,
        val titleLines: List<String>,
        val subLines: List<String>,
        val hsn: String,
        val priceText: String,
        val qtyText: String,
        val cgstText: String,
        val sgstText: String,
        val totalText: String,
        val rowHeight: Float
    )

    private data class SummaryLine(
        val label: String,
        val value: String,
        val isGrandTotal: Boolean = false,
        val isAccent: Boolean = false
    )

    fun buildDocument(
        context: Context,
        order: Order,
        company: CompanyDetails = CompanyDetailsStore.loadFirmForOrder(context, order)
    ): PdfDocument {
        if (company.resolvedFirm() == BusinessFirm.SHARDA_SALES_CORPORATION) {
            return buildSscDocument(context, order, company)
        }
        val pdf = PdfDocument()
        val isEstimate = order.isEstimate()
        val docTitleBase = if (isEstimate) "SALE ESTIMATE" else "PROFORMA INVOICE"
        val docNoLabel = if (isEstimate) "Estimate No" else "PI No"
        val docDateLabel = if (isEstimate) "Estimate Date" else "PI Date"
        val partyHeading = if (isEstimate) "ESTIMATE FOR:" else "PROFORMA INVOICE FOR:"

        val orderMillis = order.placedDateTimeMillis().takeIf { it > 0L } ?: System.currentTimeMillis()
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(orderMillis))
        val financialYear = financialYearLabel(orderMillis)
        val placeOfSupply = resolvePlaceOfSupply(order)
        val logoBitmap = loadLetterheadLogoBitmap(context, company.resolvedFirm())

        // Reusable Paints
        val ribbonBurntPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BURNT_ORANGE; style = Paint.Style.FILL }
        val ribbonOrangePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_VIBRANT_ORANGE; style = Paint.Style.FILL }
        val ribbonNavyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_DEEP_NAVY; style = Paint.Style.FILL }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TITLE_ORANGE
            textSize = if (isEstimate) 18.5f else 15.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titlePageSuffixPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TITLE_ORANGE
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_DARK
            textSize = 9.4f
        }
        val companyHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_DARK
            textSize = 11.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val companyDetailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_BODY
            textSize = 7.7f
            textAlign = Paint.Align.RIGHT
        }
        val companyDetailBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_DARK
            textSize = 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val blockHeadingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_DARK
            textSize = 10.0f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val blockBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_BODY
            textSize = 9.2f
        }
        val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_DARK
            textSize = 8.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tableHeaderCenterPaint = Paint(tableHeaderPaint).apply { textAlign = Paint.Align.CENTER }
        val tableHeaderRightPaint = Paint(tableHeaderPaint).apply { textAlign = Paint.Align.RIGHT }

        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_DARK
            textSize = 9.0f
        }
        val cellCenterPaint = Paint(cellPaint).apply { textAlign = Paint.Align.CENTER }
        val cellRightPaint = Paint(cellPaint).apply { textAlign = Paint.Align.RIGHT }
        val cellSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_MUTED
            textSize = 7.6f
        }
        val summaryLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_BODY
            textSize = 9.6f
            textAlign = Paint.Align.RIGHT
        }
        val summaryValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_DARK
            textSize = 9.6f
            textAlign = Paint.Align.RIGHT
        }
        val grandLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_DARK
            textSize = 10.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val grandValuePaint = Paint(grandLabelPaint)
        val signHeadingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_DARK
            textSize = 9.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val signLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_BODY
            textSize = 9.0f
            textAlign = Paint.Align.RIGHT
        }
        val pageNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_BODY
            textSize = 8.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
            textAlign = Paint.Align.CENTER
        }
        val footerBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_DARK
            textSize = 7.1f
            textAlign = Paint.Align.CENTER
        }
        val thickRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_RULE_DARK
            strokeWidth = 1.4f
        }
        val thinRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_RULE_LIGHT
            strokeWidth = 0.75f
        }
        val signLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_MUTED
            strokeWidth = 0.85f
        }

        // Prepare right-side company header lines once
        val rightHeaderLines = buildCompanyHeaderLines(company, companyDetailPaint, maxWidth = 204f)
        val headerBottomY = maxOf(178f, 98f + rightHeaderLines.size * 10.6f + 8f)

        // Prepare Page 1 Bank + Party blocks and measure exact height
        val bankLines = buildBankLines(company, blockBodyPaint, maxWidth = 275f)
        val partyLines = buildPartyLines(order, blockBodyPaint, maxWidth = 216f)
        val infoBlockTopY = headerBottomY + 12f
        val infoLinesCount = maxOf(bankLines.size, partyLines.size)
        val page1TableTopY = infoBlockTopY + 18f + infoLinesCount * 13.5f + 16f
        val contPageTableTopY = headerBottomY + 16f
        val tableBottomLimitY = 736f

        // Prepare all item rows with exact measured heights
        val preparedRows = order.items.mapIndexed { idx, item ->
            val titleLines = wrapText(item.productName.ifBlank { "Item ${idx + 1}" }, cellPaint, COL_DESC_MAX_W)
            val subLines = mutableListOf<String>()
            if (item.description.isNotBlank()) {
                subLines += wrapText(item.description.trim(), cellSubPaint, COL_DESC_MAX_W)
            }
            if (item.hasDiscount()) {
                val pct = item.resolvedDiscountPercent()
                val amt = item.resolvedDiscountAmount()
                val discText = if (pct > 0.0) {
                    "Disc ${BdEntFormatter.formatQty(pct)}% (-${formatPlainInr(amt)})"
                } else {
                    "Disc -${formatPlainInr(amt)}"
                }
                subLines += discText
            }
            val itemGst = order.effectiveItemGstPercent(item)
            val halfGst = itemGst / 2.0
            val halfGstText = "${BdEntFormatter.formatQty(halfGst)}%"
            val qtyClean = BdEntFormatter.formatQty(item.quantity)
            val qtyWithUnit = if (item.unit.isNotBlank() && !item.unit.equals("Pcs", ignoreCase = true)) {
                "$qtyClean ${item.unit}"
            } else {
                qtyClean
            }
            val qtyDisplay = if (cellCenterPaint.measureText(qtyWithUnit) <= 44f) qtyWithUnit else qtyClean
            val contentH = (titleLines.size * 12.2f) + (subLines.size * 9.8f)
            val rowH = maxOf(29f, contentH + 14f)

            PreparedRow(
                serialLabel = String.format(Locale.ENGLISH, "%02d", idx + 1),
                titleLines = titleLines,
                subLines = subLines,
                hsn = item.sku.trim().ifBlank { "-" }.take(10),
                priceText = formatPlainInr(item.unitPrice),
                qtyText = qtyDisplay,
                cgstText = halfGstText,
                sgstText = halfGstText,
                totalText = formatPlainInr(item.lineTotal),
                rowHeight = rowH
            )
        }

        // Build Last-Page Summary Block lines & measure exact height
        val summaryLines = buildSummaryLines(order)
        val totalInWords = amountInIndianWords(order.grandTotal)
        val wordsWrapped = wrapText(totalInWords, blockBodyPaint, 265f)
        val notesClean = order.cleanDisplayNotes().trim()
        val notesWrapped = if (notesClean.isNotBlank()) {
            wrapText("Notes: $notesClean", cellSubPaint, 265f)
        } else {
            emptyList()
        }

        val leftSummaryH = 16f + (wordsWrapped.size * 13f) + if (notesWrapped.isNotEmpty()) 10f + notesWrapped.size * 10.5f else 0f
        val totalsH = summaryLines.sumOf { if (it.isGrandTotal) 24 else 15 }.toFloat() + 10f
        val signatoryBlockH = 82f // "For BD ENTERPRISES" + signature space + line + "Authorised Signatory"
        val rightSummaryH = totalsH + signatoryBlockH
        val finalSummaryBlockH = maxOf(leftSummaryH, rightSummaryH) + 12f

        // --- PASS 1: EXACT PAGINATION ---
        val pagedRows = mutableListOf<MutableList<PreparedRow>>()
        var currentPageRows = mutableListOf<PreparedRow>()
        var cursorY = page1TableTopY + 24f // after table header

        if (preparedRows.isEmpty()) {
            pagedRows.add(currentPageRows)
        } else {
            for (row in preparedRows) {
                if (currentPageRows.isNotEmpty() && cursorY + row.rowHeight > tableBottomLimitY) {
                    pagedRows.add(currentPageRows)
                    currentPageRows = mutableListOf()
                    cursorY = contPageTableTopY + 24f
                }
                currentPageRows.add(row)
                cursorY += row.rowHeight
            }
            pagedRows.add(currentPageRows)
        }

        // Check whether final summary + Authorised Signatory fits on the last item page
        val lastPageEndY = cursorY
        val needsDedicatedFinalPage = (lastPageEndY + 16f + finalSummaryBlockH) > tableBottomLimitY
        if (needsDedicatedFinalPage) {
            pagedRows.add(mutableListOf())
        }
        val totalPages = pagedRows.size

        // Footer micro strip text
        val footerMicroText = buildFooterMicroText(company)

        // --- PASS 2: RENDER ALL PAGES ---
        pagedRows.forEachIndexed { pageIndex, rowsOnPage ->
            val pageNum = pageIndex + 1
            val isFirstPage = pageNum == 1
            val isLastPage = pageNum == totalPages

            val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            val canvas = page.canvas

            // 1. White clean background + Top & Bottom Ribbons
            canvas.drawColor(Color.WHITE)
            drawTopRibbon(canvas, ribbonBurntPaint, ribbonOrangePaint, ribbonNavyPaint)
            drawBottomRibbon(canvas, ribbonBurntPaint, ribbonOrangePaint, ribbonNavyPaint)

            // 2. 3-Column Header (every page)
            drawHeader(
                canvas = canvas,
                docTitleBase = docTitleBase,
                pageNum = pageNum,
                docNoLabel = docNoLabel,
                docNumber = order.orderNumber,
                docDateLabel = docDateLabel,
                dateStr = dateStr,
                placeOfSupply = placeOfSupply,
                logoBitmap = logoBitmap,
                companyTitle = "${company.companyName.trim().uppercase(Locale.ENGLISH)} ($financialYear)",
                companyRightLines = rightHeaderLines,
                titlePaint = titlePaint,
                titlePageSuffixPaint = titlePageSuffixPaint,
                metaPaint = metaPaint,
                companyHeaderPaint = companyHeaderPaint,
                companyDetailPaint = companyDetailPaint,
                companyDetailBoldPaint = companyDetailBoldPaint
            )

            // 3. Page 1 ONLY: Bank Details (Left) & Party Info (Right)
            if (isFirstPage) {
                var by = infoBlockTopY
                canvas.drawText("BANK DETAILS / PAYMENT INFO:", MARGIN_LEFT, by, blockHeadingPaint)
                by += 15f
                bankLines.forEach { line ->
                    canvas.drawText(line, MARGIN_LEFT, by, blockBodyPaint)
                    by += 13.5f
                }

                var py = infoBlockTopY
                val partyLeftX = 345f
                canvas.drawText(partyHeading, partyLeftX, py, blockHeadingPaint)
                py += 15f
                partyLines.forEachIndexed { idx, line ->
                    val p = if (idx == 0) blockHeadingPaint else blockBodyPaint
                    canvas.drawText(line, partyLeftX, py, p)
                    py += 13.5f
                }
            }

            // 4. Items Table (if this page has rows)
            var y = if (isFirstPage) page1TableTopY else contPageTableTopY
            if (rowsOnPage.isNotEmpty()) {
                // Header row
                canvas.drawText("S.NO.", COL_SNO_CENTER, y + 12f, tableHeaderCenterPaint)
                canvas.drawText("ITEM DESCRIPTION", COL_DESC_LEFT, y + 12f, tableHeaderPaint)
                canvas.drawText("HSN/SAC", COL_HSN_CENTER, y + 12f, tableHeaderCenterPaint)
                canvas.drawText("PRICE (₹)", COL_PRICE_RIGHT, y + 12f, tableHeaderRightPaint)
                canvas.drawText("QTY", COL_QTY_CENTER, y + 12f, tableHeaderCenterPaint)
                canvas.drawText("CGST", COL_CGST_CENTER, y + 12f, tableHeaderCenterPaint)
                canvas.drawText("SGST", COL_SGST_CENTER, y + 12f, tableHeaderCenterPaint)
                canvas.drawText("TOTAL (₹)", COL_TOTAL_RIGHT, y + 12f, tableHeaderRightPaint)
                y += 19f
                canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, thickRulePaint)
                y += 4f

                rowsOnPage.forEach { row ->
                    val baselineY = y + 15f
                    canvas.drawText(row.serialLabel, COL_SNO_CENTER, baselineY, cellCenterPaint)

                    var descY = baselineY
                    row.titleLines.forEach { line ->
                        canvas.drawText(line, COL_DESC_LEFT, descY, cellPaint)
                        descY += 12.2f
                    }
                    row.subLines.forEach { line ->
                        canvas.drawText(line, COL_DESC_LEFT, descY - 1.5f, cellSubPaint)
                        descY += 9.8f
                    }

                    canvas.drawText(row.hsn, COL_HSN_CENTER, baselineY, cellCenterPaint)
                    canvas.drawText(row.priceText, COL_PRICE_RIGHT, baselineY, cellRightPaint)
                    canvas.drawText(row.qtyText, COL_QTY_CENTER, baselineY, cellCenterPaint)
                    canvas.drawText(row.cgstText, COL_CGST_CENTER, baselineY, cellCenterPaint)
                    canvas.drawText(row.sgstText, COL_SGST_CENTER, baselineY, cellCenterPaint)
                    canvas.drawText(row.totalText, COL_TOTAL_RIGHT, baselineY, cellRightPaint)

                    y += row.rowHeight
                    canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, thinRulePaint)
                }
            }

            // 5. LAST PAGE ONLY: Total In Words, Subtotal/CGST/SGST/Grand Total & Authorised Signatory
            if (isLastPage) {
                val summaryTopY = y + 18f

                // Left side: Total In Words + Notes
                var ly = summaryTopY + 10f
                canvas.drawText("Total In Words:", MARGIN_LEFT, ly, blockHeadingPaint)
                ly += 14.5f
                wordsWrapped.forEach { line ->
                    canvas.drawText(line, MARGIN_LEFT, ly, blockBodyPaint)
                    ly += 13f
                }
                if (notesWrapped.isNotEmpty()) {
                    ly += 8f
                    notesWrapped.forEach { line ->
                        canvas.drawText(line, MARGIN_LEFT, ly, cellSubPaint)
                        ly += 10.5f
                    }
                }

                // Right side: Subtotal / CGST / SGST / Grand Total
                var ry = summaryTopY + 10f
                val labelRightX = 482f
                summaryLines.forEach { sLine ->
                    if (sLine.isGrandTotal) {
                        canvas.drawLine(395f, ry - 9f, MARGIN_RIGHT, ry - 9f, thinRulePaint)
                        ry += 6f
                        canvas.drawText(sLine.label, labelRightX, ry, grandLabelPaint)
                        canvas.drawText(sLine.value, COL_TOTAL_RIGHT, ry, grandValuePaint)
                        ry += 20f
                    } else {
                        canvas.drawText(sLine.label, labelRightX, ry, summaryLabelPaint)
                        canvas.drawText(sLine.value, COL_TOTAL_RIGHT, ry, summaryValuePaint)
                        ry += 15f
                    }
                }

                // Authorised Signatory — STRICTLY ON LAST PAGE ONLY!
                val signTopY = maxOf(ry + 18f, ly + 12f).coerceAtMost(tableBottomLimitY - 62f)
                canvas.drawText(
                    "For ${company.companyName.trim().uppercase(Locale.ENGLISH)}",
                    MARGIN_RIGHT,
                    signTopY,
                    signHeadingPaint
                )
                val lineY = signTopY + 38f
                canvas.drawLine(440f, lineY, MARGIN_RIGHT, lineY, signLinePaint)
                canvas.drawText("Authorised Signatory", MARGIN_RIGHT, lineY + 13f, signLabelPaint)
            }

            // 6. Centered Page Indicator (above bottom ribbon)
            val pageIndicator = if (isLastPage) {
                "Page $pageNum of $totalPages"
            } else {
                "Page $pageNum of $totalPages — Continued on next page..."
            }
            canvas.drawText(pageIndicator, PAGE_WIDTH / 2f, 760f, pageNumberPaint)

            // 7. Bottom micro firm bar
            if (footerMicroText.isNotBlank()) {
                canvas.drawText(footerMicroText, PAGE_WIDTH / 2f, 833f, footerBarPaint)
            }

            pdf.finishPage(page)
        }

        return pdf
    }

    /**
     * Dedicated Sharda Sales Corporation (SSC) multi-page A4 letterhead renderer matching the
     * user's attached SSC Quotation/PI design:
     * - Sweeping warm-gold & coral-rose curved wave banner across the top with SSC emblem on top-right
     * - Classic black serif document title ("SALE ESTIMATE" / "PROFORMA INVOICE" + "(Page N)" on Page 2+)
     * - Page 1: Left Party Info ("ESTIMATE FOR:" / "PROFORMA INVOICE FOR:") + Right Sharda Sales Corporation details
     * - Clean soft-gray header items table: S.NO., ITEM DESCRIPTION, PRICE (₹), QTY, CGST, SGST, TOTAL (₹)
     * - Automatic multi-page overflow in the exact same SSC format
     * - LAST PAGE ONLY: Right-aligned SUBTOTAL / CGST / SGST / GRAND TOTAL + bottom-left PAYMENT DETAILS
     *   and bottom-right "For SHARDA SALES CORPORATION" / "Authorised Signatory"
     * - Bottom divider + centered Office | Contact | Email footer on every page.
     */
    private fun buildSscDocument(
        context: Context,
        order: Order,
        company: CompanyDetails
    ): PdfDocument {
        val pdf = PdfDocument()
        val isEstimate = order.isEstimate()
        val docTitleBase = if (isEstimate) "SALE ESTIMATE" else "PROFORMA INVOICE"
        val docNoLabel = if (isEstimate) "Estimate No" else "PI No"
        val partyHeading = if (isEstimate) "ESTIMATE FOR:" else "PROFORMA INVOICE FOR:"

        val orderMillis = order.placedDateTimeMillis().takeIf { it > 0L } ?: System.currentTimeMillis()
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(orderMillis))
        val financialYear = financialYearLabel(orderMillis)
        val placeOfSupply = resolvePlaceOfSupply(order).replace("(", "(Code: ")
        val logoBitmap = loadLetterheadLogoBitmap(context, BusinessFirm.SHARDA_SALES_CORPORATION)

        // SSC Column Anchors (7 clean columns matching the reference SSC letterhead)
        val colSnoCenter = 51f
        val colDescLeft = 72f
        val colDescMaxW = 200f
        val colPriceRight = 342f
        val colQtyCenter = 378f
        val colCgstCenter = 423f
        val colSgstCenter = 468f
        val colTotalRight = 556f

        // SSC Typography & Paints
        val serifTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = if (isEstimate) 26f else 20.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val titlePageTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B83B4A")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 9.5f
        }
        val companyNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val companyInfoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 8.1f
        }
        val blockHeadingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val partyNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val blockBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 9.1f
        }
        val tableHeaderBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F3F4F6")
            style = Paint.Style.FILL
        }
        val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tableHeaderCenterPaint = Paint(tableHeaderPaint).apply { textAlign = Paint.Align.CENTER }
        val tableHeaderRightPaint = Paint(tableHeaderPaint).apply { textAlign = Paint.Align.RIGHT }

        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 9.1f
        }
        val cellCenterPaint = Paint(cellPaint).apply { textAlign = Paint.Align.CENTER }
        val cellRightPaint = Paint(cellPaint).apply { textAlign = Paint.Align.RIGHT }
        val cellSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5563")
            textSize = 7.6f
        }
        val summaryLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 9.6f
            textAlign = Paint.Align.RIGHT
        }
        val summaryValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 9.6f
            textAlign = Paint.Align.RIGHT
        }
        val grandLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val grandValuePaint = Paint(grandLabelPaint)
        val signHeadingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val signLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 9.2f
            textAlign = Paint.Align.CENTER
        }
        val pageNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5563")
            textSize = 8.4f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
            textAlign = Paint.Align.CENTER
        }
        val footerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 7.3f
            textAlign = Paint.Align.CENTER
        }
        val headerRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9CA3AF")
            strokeWidth = 0.9f
        }
        val rowRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.7f
        }
        val darkRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5563")
            strokeWidth = 0.9f
        }

        // Right-column SSC details lines (left-aligned starting at x = 274f)
        val sscRightX = 274f
        val sscRightMaxW = MARGIN_RIGHT - sscRightX
        val sscFirmInfoLines = buildSscCompanyInfoLines(company, companyInfoPaint, sscRightMaxW)

        // Left-column Page 1 Party details
        val partyLines = buildPartyLines(order, blockBodyPaint, maxWidth = 228f)
        val infoTopY = 198f
        val leftInfoBottomY = infoTopY + 15f + partyLines.size * 13.2f
        val rightInfoBottomY = infoTopY + 14f + sscFirmInfoLines.size * 11.2f
        val page1TableTopY = maxOf(leftInfoBottomY, rightInfoBottomY) + 14f
        val contPageTableTopY = maxOf(178f, 150f + sscFirmInfoLines.size * 11.2f) + 14f
        val tableBottomLimitY = 786f

        // Prepare SSC item rows
        val preparedRows = order.items.mapIndexed { idx, item ->
            val titleLines = wrapText(item.productName.ifBlank { "Item ${idx + 1}" }, cellPaint, colDescMaxW)
            val subLines = mutableListOf<String>()
            if (item.sku.isNotBlank()) {
                subLines += "HSN/Code: ${item.sku.trim()}"
            }
            if (item.description.isNotBlank()) {
                subLines += wrapText(item.description.trim(), cellSubPaint, colDescMaxW)
            }
            if (item.hasDiscount()) {
                val pct = item.resolvedDiscountPercent()
                val amt = item.resolvedDiscountAmount()
                subLines += if (pct > 0.0) {
                    "Disc ${BdEntFormatter.formatQty(pct)}% (-${formatPlainInr(amt)})"
                } else {
                    "Disc -${formatPlainInr(amt)}"
                }
            }
            val itemGst = order.effectiveItemGstPercent(item)
            val halfGstText = "${BdEntFormatter.formatQty(itemGst / 2.0)}%"
            val qtyClean = BdEntFormatter.formatQty(item.quantity)
            val qtyWithUnit = if (item.unit.isNotBlank() && !item.unit.equals("Pcs", ignoreCase = true)) {
                "$qtyClean ${item.unit}"
            } else {
                qtyClean
            }
            val qtyDisplay = if (cellCenterPaint.measureText(qtyWithUnit) <= 44f) qtyWithUnit else qtyClean
            val contentH = (titleLines.size * 12.0f) + (subLines.size * 9.5f)
            val rowH = maxOf(22.5f, contentH + 10f)

            PreparedRow(
                serialLabel = String.format(Locale.ENGLISH, "%02d", idx + 1),
                titleLines = titleLines,
                subLines = subLines,
                hsn = item.sku.trim(),
                priceText = formatPlainInr(item.unitPrice),
                qtyText = qtyDisplay,
                cgstText = halfGstText,
                sgstText = halfGstText,
                totalText = formatPlainInr(item.lineTotal),
                rowHeight = rowH
            )
        }

        // Last-page Totals + Payment Details + Authorised Signatory measurements
        val summaryLines = buildSscSummaryLines(order)
        val totalsH = summaryLines.sumOf { if (it.isGrandTotal) 24 else 15 }.toFloat() + 12f
        val paymentRows = buildSscPaymentRows(company)
        val notesClean = order.cleanDisplayNotes().trim()
        val notesWrapped = if (notesClean.isNotBlank()) wrapText("Notes: $notesClean", cellSubPaint, 240f) else emptyList()
        val totalInWords = amountInIndianWords(order.grandTotal)
        val wordsWrapped = wrapText("In Words: $totalInWords", cellSubPaint, 260f)
        val paymentBlockH = 18f + paymentRows.size * 14f + (if (notesWrapped.isNotEmpty()) 8f + notesWrapped.size * 10f else 0f)
        val signatoryH = 84f
        val finalFooterBlockH = totalsH + 18f + maxOf(paymentBlockH, signatoryH)

        // --- PASS 1: EXACT PAGINATION ---
        val pagedRows = mutableListOf<MutableList<PreparedRow>>()
        var currentPageRows = mutableListOf<PreparedRow>()
        var cursorY = page1TableTopY + 24f

        if (preparedRows.isEmpty()) {
            pagedRows.add(currentPageRows)
        } else {
            for (row in preparedRows) {
                if (currentPageRows.isNotEmpty() && cursorY + row.rowHeight > tableBottomLimitY) {
                    pagedRows.add(currentPageRows)
                    currentPageRows = mutableListOf()
                    cursorY = contPageTableTopY + 24f
                }
                currentPageRows.add(row)
                cursorY += row.rowHeight
            }
            pagedRows.add(currentPageRows)
        }

        val lastPageEndY = cursorY
        if (lastPageEndY + 12f + finalFooterBlockH > tableBottomLimitY) {
            pagedRows.add(mutableListOf())
        }
        val totalPages = pagedRows.size
        val footerLineText = buildSscFooterLine(company)

        // --- PASS 2: RENDER ALL SSC PAGES ---
        pagedRows.forEachIndexed { pageIndex, rowsOnPage ->
            val pageNum = pageIndex + 1
            val isFirstPage = pageNum == 1
            val isLastPage = pageNum == totalPages

            val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            val canvas = page.canvas

            canvas.drawColor(Color.WHITE)
            // 1. Sweeping Coral-Gold Wave Banner + SSC Logo on top-right
            drawSscTopWaveAndBrand(canvas, company, logoBitmap)

            // 2. Left Title & Meta
            val titleY = 120f
            canvas.drawText(docTitleBase, MARGIN_LEFT, titleY, serifTitlePaint)
            if (pageNum > 1) {
                val tw = serifTitlePaint.measureText(docTitleBase)
                if (MARGIN_LEFT + tw + 60f < 280f) {
                    canvas.drawText(" (Page $pageNum)", MARGIN_LEFT + tw, titleY, titlePageTagPaint)
                } else {
                    canvas.drawText("(Page $pageNum)", MARGIN_LEFT, titleY + 14f, titlePageTagPaint)
                }
            }
            var my = if (pageNum > 1 && MARGIN_LEFT + serifTitlePaint.measureText(docTitleBase) + 60f >= 280f) {
                titleY + 30f
            } else {
                titleY + 22f
            }
            canvas.drawText("$docNoLabel: ${order.orderNumber}", MARGIN_LEFT, my, metaPaint)
            my += 15f
            canvas.drawText("Date: $dateStr", MARGIN_LEFT, my, metaPaint)
            my += 15f
            canvas.drawText("Place of Supply: $placeOfSupply", MARGIN_LEFT, my, metaPaint)

            // 3. Page 1: Party Block (Left) + SSC Company Details (Right); Page 2+: Compact SSC Details on Right
            if (isFirstPage) {
                var py = infoTopY
                canvas.drawText(partyHeading, MARGIN_LEFT, py, blockHeadingPaint)
                py += 16f
                partyLines.forEachIndexed { idx, line ->
                    val p = if (idx == 0) partyNamePaint else blockBodyPaint
                    canvas.drawText(line, MARGIN_LEFT, py, p)
                    py += if (idx == 0) 15f else 13.2f
                }

                var cy = infoTopY
                canvas.drawText(
                    "${company.companyName.trim().uppercase(Locale.ENGLISH)} ($financialYear)",
                    sscRightX,
                    cy,
                    companyNamePaint
                )
                cy += 14f
                sscFirmInfoLines.forEach { line ->
                    canvas.drawText(line, sscRightX, cy, companyInfoPaint)
                    cy += 11.2f
                }
            } else {
                var cy = 152f
                canvas.drawText(
                    "${company.companyName.trim().uppercase(Locale.ENGLISH)} ($financialYear)",
                    sscRightX,
                    cy,
                    companyNamePaint
                )
                cy += 14f
                sscFirmInfoLines.forEach { line ->
                    canvas.drawText(line, sscRightX, cy, companyInfoPaint)
                    cy += 11.2f
                }
            }

            // 4. Items Table
            var y = if (isFirstPage) page1TableTopY else contPageTableTopY
            if (rowsOnPage.isNotEmpty()) {
                canvas.drawRect(MARGIN_LEFT, y, MARGIN_RIGHT, y + 22f, tableHeaderBgPaint)
                canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, headerRulePaint)
                canvas.drawLine(MARGIN_LEFT, y + 22f, MARGIN_RIGHT, y + 22f, headerRulePaint)

                val hBase = y + 14.5f
                canvas.drawText("S.NO.", colSnoCenter, hBase, tableHeaderCenterPaint)
                canvas.drawText("ITEM DESCRIPTION", colDescLeft, hBase, tableHeaderPaint)
                canvas.drawText("PRICE (₹)", colPriceRight, hBase, tableHeaderRightPaint)
                canvas.drawText("QTY", colQtyCenter, hBase, tableHeaderCenterPaint)
                canvas.drawText("CGST", colCgstCenter, hBase, tableHeaderCenterPaint)
                canvas.drawText("SGST", colSgstCenter, hBase, tableHeaderCenterPaint)
                canvas.drawText("TOTAL (₹)", colTotalRight, hBase, tableHeaderRightPaint)
                y += 22f

                rowsOnPage.forEachIndexed { rIdx, row ->
                    val baseLine = y + 14f
                    canvas.drawText(row.serialLabel, colSnoCenter, baseLine, cellCenterPaint)
                    var dy = baseLine
                    row.titleLines.forEach { line ->
                        canvas.drawText(line, colDescLeft, dy, cellPaint)
                        dy += 12.0f
                    }
                    row.subLines.forEach { line ->
                        canvas.drawText(line, colDescLeft, dy - 1.5f, cellSubPaint)
                        dy += 9.5f
                    }
                    canvas.drawText(row.priceText, colPriceRight, baseLine, cellRightPaint)
                    canvas.drawText(row.qtyText, colQtyCenter, baseLine, cellCenterPaint)
                    canvas.drawText(row.cgstText, colCgstCenter, baseLine, cellCenterPaint)
                    canvas.drawText(row.sgstText, colSgstCenter, baseLine, cellCenterPaint)
                    canvas.drawText(row.totalText, colTotalRight, baseLine, cellRightPaint)

                    y += row.rowHeight
                    val rule = if (rIdx == rowsOnPage.lastIndex) headerRulePaint else rowRulePaint
                    canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, rule)
                }
            }

            // 5. LAST PAGE ONLY: Totals (Right) + Payment Details (Bottom Left) + Authorised Signatory (Bottom Right)
            if (isLastPage) {
                var ty = y + 16f
                // Total In Words cleanly on left beside Totals
                var wy = ty
                wordsWrapped.forEach { line ->
                    canvas.drawText(line, MARGIN_LEFT, wy, cellSubPaint)
                    wy += 10.5f
                }

                val labelRightX = 478f
                summaryLines.forEach { sLine ->
                    if (sLine.isGrandTotal) {
                        canvas.drawLine(390f, ty - 9f, MARGIN_RIGHT, ty - 9f, headerRulePaint)
                        ty += 6f
                        canvas.drawText(sLine.label, labelRightX, ty, grandLabelPaint)
                        canvas.drawText(sLine.value, colTotalRight, ty, grandValuePaint)
                        canvas.drawLine(390f, ty + 6f, MARGIN_RIGHT, ty + 6f, darkRulePaint)
                        ty += 22f
                    } else {
                        canvas.drawText(sLine.label, labelRightX, ty, summaryLabelPaint)
                        canvas.drawText(sLine.value, colTotalRight, ty, summaryValuePaint)
                        ty += 15f
                    }
                }

                val bottomSectionTopY = maxOf(ty + 10f, wy + 12f).coerceAtMost(tableBottomLimitY - 82f)

                // Left: PAYMENT DETAILS
                var payY = bottomSectionTopY
                canvas.drawText("PAYMENT DETAILS:", MARGIN_LEFT, payY, blockHeadingPaint)
                payY += 16f
                paymentRows.forEach { (lbl, value) ->
                    canvas.drawText(lbl, MARGIN_LEFT, payY, blockBodyPaint)
                    canvas.drawText(value, MARGIN_LEFT + 64f, payY, blockBodyPaint)
                    payY += 14f
                }
                if (notesWrapped.isNotEmpty()) {
                    payY += 4f
                    notesWrapped.forEach { line ->
                        canvas.drawText(line, MARGIN_LEFT, payY, cellSubPaint)
                        payY += 10f
                    }
                }

                // Right: For SHARDA SALES CORPORATION + Authorised Signatory (LAST PAGE ONLY!)
                canvas.drawText(
                    "For ${company.companyName.trim().uppercase(Locale.ENGLISH)}",
                    MARGIN_RIGHT,
                    bottomSectionTopY,
                    signHeadingPaint
                )
                val sigLineLeft = 396f
                val sigLineY = bottomSectionTopY + 52f
                canvas.drawLine(sigLineLeft, sigLineY, MARGIN_RIGHT, sigLineY, darkRulePaint)
                canvas.drawText(
                    "Authorised Signatory",
                    (sigLineLeft + MARGIN_RIGHT) / 2f,
                    sigLineY + 14f,
                    signLabelPaint
                )
            }

            // 6. Page Indicator (if multi-page or last page)
            if (totalPages > 1) {
                val indicator = if (isLastPage) {
                    "Page $pageNum of $totalPages"
                } else {
                    "Page $pageNum of $totalPages — Continued on next page..."
                }
                canvas.drawText(indicator, PAGE_WIDTH / 2f, 800f, pageNumPaint)
            }

            // 7. Bottom Footer Rule + Office / Contact / Email line
            canvas.drawLine(MARGIN_LEFT, 810f, MARGIN_RIGHT, 810f, rowRulePaint)
            if (footerLineText.isNotBlank()) {
                canvas.drawText(footerLineText, PAGE_WIDTH / 2f, 825f, footerTextPaint)
            }

            pdf.finishPage(page)
        }

        return pdf
    }

    private fun drawSscTopWaveAndBrand(
        canvas: Canvas,
        company: CompanyDetails,
        logoBitmap: Bitmap?
    ) {
        val w = PAGE_WIDTH.toFloat()

        // Lower soft gold/amber under-wave ribbon
        val goldWavePath = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, 162f)
            cubicTo(w * 0.72f, 184f, w * 0.44f, 64f, 0f, 68f)
            close()
        }
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w, 165f,
                intArrayOf(
                    Color.parseColor("#C9A35B"),
                    Color.parseColor("#EED18B"),
                    Color.parseColor("#D8A657")
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(goldWavePath, goldPaint)

        // Main sweeping sunset-orange to coral-crimson gradient wave
        val coralWavePath = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, 146f)
            cubicTo(w * 0.70f, 174f, w * 0.48f, 10f, 0f, 44f)
            close()
        }
        val coralPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w, 130f,
                intArrayOf(
                    Color.parseColor("#F5C77E"),
                    Color.parseColor("#F4955F"),
                    Color.parseColor("#E85C5D"),
                    Color.parseColor("#DE4757")
                ),
                floatArrayOf(0f, 0.30f, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(coralWavePath, coralPaint)

        // Exact SSC white sunburst-S + SSC + SHARDA SALES CORPORATION letterhead logo directly on the coral wave
        if (logoBitmap != null && logoBitmap.width > 0 && logoBitmap.height > 0) {
            val maxW = 154f
            val maxH = 82f
            val scale = minOf(maxW / logoBitmap.width, maxH / logoBitmap.height)
            val dw = (logoBitmap.width * scale).toInt().coerceAtLeast(1)
            val dh = (logoBitmap.height * scale).toInt().coerceAtLeast(1)
            val right = MARGIN_RIGHT.toInt()
            val left = right - dw
            val cy = 62
            val dst = Rect(left, cy - dh / 2, right, cy + dh / 2)
            canvas.drawBitmap(logoBitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            val sscBrandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 36f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                letterSpacing = 0.04f
            }
            val sscSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FFF1F2")
                textSize = 6.7f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                letterSpacing = 0.04f
            }
            canvas.drawText("SSC", 468f, 75f, sscBrandPaint)
            canvas.drawText("SHARDA SALES CORPORATION", 468f, 89f, sscSubPaint)
        }
    }

    /**
     * Loads the exact letterhead logos for BD Enterprises and Sharda Sales Corporation (SSC)
     * extracted from the user's official letterhead designs — keeping the in-app UI icons separate.
     */
    internal fun loadLetterheadLogoBitmap(context: Context, firm: BusinessFirm): Bitmap? {
        return when (firm) {
            BusinessFirm.BD_ENTERPRISES -> runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.letterhead_logo_bd)
            }.getOrNull()
            BusinessFirm.SHARDA_SALES_CORPORATION -> runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.letterhead_logo_ssc)
            }.getOrNull()
            BusinessFirm.SHREE_NARAYAN_GROUP -> CompanyDetailsStore.loadLogoBitmap(
                context = context,
                targetSizePx = 220,
                firm = firm
            )
        }
    }

    private fun buildSscCompanyInfoLines(
        company: CompanyDetails,
        paint: Paint,
        maxWidth: Float
    ): List<String> {
        val lines = mutableListOf<String>()
        if (company.msmeNumber.isNotBlank()) {
            lines += "MSME Registration No.: ${company.msmeNumber.trim()}"
        }
        if (company.gstNumber.isNotBlank()) {
            lines += "GSTIN/UIN: ${company.gstNumber.trim()}"
        }
        if (company.officeAddress.isNotBlank()) {
            lines += wrapText("Office: ${company.officeAddress.trim()}", paint, maxWidth)
        }
        if (company.godownAddress.isNotBlank()) {
            lines += wrapText("Godown: ${company.godownAddress.trim()}", paint, maxWidth)
        }
        lines += "State Name: Madhya Pradesh, Code: 23"
        val contactEmail = buildList {
            if (company.contactNumber.isNotBlank()) add("Contact: ${company.contactNumber.trim()}")
            if (company.email.isNotBlank()) add("E-Mail: ${company.email.trim()}")
        }.joinToString(" | ")
        if (contactEmail.isNotBlank()) {
            lines += wrapText(contactEmail, paint, maxWidth)
        }
        return lines
    }

    private fun buildSscSummaryLines(order: Order): List<SummaryLine> {
        val list = mutableListOf<SummaryLine>()
        val hasDisc = order.discountAmount > 0.004
        val freight = order.freightExtraAmount()

        list += SummaryLine("SUBTOTAL:", formatInrWithCommas(order.subtotal))
        if (hasDisc) {
            list += SummaryLine("DISCOUNT:", "-${formatInrWithCommas(order.discountAmount)}")
        }
        val slabs = order.gstSlabBreakdown()
        if (slabs.isEmpty()) {
            if (order.taxAmount > 0.004 || order.taxPercent > 0.0) {
                val cgst = order.taxAmount / 2.0
                val sgst = order.taxAmount - cgst
                val halfStr = BdEntFormatter.formatQty(order.taxPercent / 2.0)
                list += SummaryLine("CGST ($halfStr%):", formatInrWithCommas(cgst))
                list += SummaryLine("SGST ($halfStr%):", formatInrWithCommas(sgst))
            }
        } else {
            slabs.forEach { (slabRate, slabTax) ->
                val cgst = slabTax / 2.0
                val sgst = slabTax - cgst
                val halfStr = BdEntFormatter.formatQty(slabRate / 2.0)
                list += SummaryLine("CGST ($halfStr%):", formatInrWithCommas(cgst))
                list += SummaryLine("SGST ($halfStr%):", formatInrWithCommas(sgst))
            }
        }
        if (freight > 0.004) {
            list += SummaryLine("FREIGHT / EXTRA:", formatInrWithCommas(freight))
        }
        list += SummaryLine("GRAND TOTAL:", formatInrWithCommas(order.grandTotal), isGrandTotal = true)
        if (order.advancePaid > 0.004) {
            list += SummaryLine("ADVANCE PAID:", formatInrWithCommas(order.advancePaid))
            list += SummaryLine("BALANCE DUE:", formatInrWithCommas(order.balanceAfterAdvance()))
        }
        return list
    }

    private fun buildSscPaymentRows(company: CompanyDetails): List<Pair<String, String>> {
        val rows = mutableListOf<Pair<String, String>>()
        if (company.bankName.isNotBlank()) rows += "Bank:" to company.bankName.trim()
        if (company.bankAccountNumber.isNotBlank()) rows += "A/C No.:" to company.bankAccountNumber.trim()
        if (company.bankIfsc.isNotBlank()) rows += "IFSC Code:" to company.bankIfsc.trim()
        if (company.bankBranch.isNotBlank()) rows += "Branch:" to company.bankBranch.trim()
        if (rows.isEmpty() && company.bankAccountName.isNotBlank()) {
            rows += "A/C Name:" to company.bankAccountName.trim()
        }
        return rows
    }

    private fun buildSscFooterLine(company: CompanyDetails): String {
        val parts = mutableListOf<String>()
        if (company.officeAddress.isNotBlank()) {
            parts += "Office: ${company.officeAddress.trim()}"
        }
        if (company.contactNumber.isNotBlank()) {
            parts += "Contact: ${company.contactNumber.trim()}"
        }
        if (company.email.isNotBlank()) {
            parts += "Email: ${company.email.trim()}"
        }
        return parts.joinToString(" | ")
    }

    private fun formatInrWithCommas(amount: Double): String {
        val safe = if (amount.isNaN() || amount.isInfinite()) 0.0 else amount
        val nf = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
            isGroupingUsed = true
        }
        return "₹${nf.format(safe)}"
    }

    /**
     * Prints the EXACT multi-page Estimate / PI PDF directly via Android's native PrintManager
     * so printed hardcopies and Save-as-PDF outputs match our custom letterhead 100%.
     */
    fun printDocument(
        context: Context,
        order: Order,
        company: CompanyDetails = CompanyDetailsStore.loadFirmForOrder(context, order)
    ) {
        val hostContext = findActivity(context) ?: context
        val printManager = hostContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val docTag = if (order.isEstimate()) "SaleEstimate" else "PI"
        val safeNo = order.orderNumber.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "Doc" }
        val jobName = "BD_Ent_${docTag}_$safeNo"

        val adapter = object : PrintDocumentAdapter() {
            private var generatedPdf: PdfDocument? = null

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                generatedPdf?.close()
                val pdf = buildDocument(context, order, company)
                generatedPdf = pdf
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(pdf.pages.size)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onWriteCancelled()
                    return
                }
                val pdf = generatedPdf ?: buildDocument(context, order, company).also { generatedPdf = it }
                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        pdf.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }

            override fun onFinish() {
                generatedPdf?.close()
                generatedPdf = null
            }
        }

        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(jobName, adapter, attrs)
    }

    // --- RIBBON GEOMETRY ---

    private fun drawTopRibbon(
        canvas: Canvas,
        burntPaint: Paint,
        orangePaint: Paint,
        navyPaint: Paint
    ) {
        val w = PAGE_WIDTH.toFloat()
        // Burnt orange left accent strip
        val burntPath = Path().apply {
            moveTo(0f, 18f)
            lineTo(148f, 18f)
            lineTo(139f, 27f)
            lineTo(0f, 27f)
            close()
        }
        canvas.drawPath(burntPath, burntPaint)

        // Vibrant orange stepped bar sloping down on the right
        val orangePath = Path().apply {
            moveTo(155f, 18f)
            lineTo(405f, 18f)
            lineTo(434f, 47f)
            lineTo(w, 47f)
            lineTo(w, 56f)
            lineTo(430f, 56f)
            lineTo(401f, 27f)
            lineTo(146f, 27f)
            close()
        }
        canvas.drawPath(orangePath, orangePaint)

        // Deep navy parallel stepped bar directly below
        val navyPath = Path().apply {
            moveTo(0f, 32f)
            lineTo(397f, 32f)
            lineTo(426f, 61f)
            lineTo(w, 61f)
            lineTo(w, 69f)
            lineTo(422f, 69f)
            lineTo(393f, 40f)
            lineTo(0f, 40f)
            close()
        }
        canvas.drawPath(navyPath, navyPaint)
    }

    private fun drawBottomRibbon(
        canvas: Canvas,
        burntPaint: Paint,
        orangePaint: Paint,
        navyPaint: Paint
    ) {
        val w = PAGE_WIDTH.toFloat()
        // Deep navy stepped ribbon on top
        val navyPath = Path().apply {
            moveTo(0f, 773f)
            lineTo(404f, 773f)
            lineTo(433f, 802f)
            lineTo(w, 802f)
            lineTo(w, 810f)
            lineTo(429f, 810f)
            lineTo(400f, 781f)
            lineTo(0f, 781f)
            close()
        }
        canvas.drawPath(navyPath, navyPaint)

        // Burnt orange left bar beneath navy
        val burntLeft = Path().apply {
            moveTo(0f, 786f)
            lineTo(224f, 786f)
            lineTo(215f, 795f)
            lineTo(0f, 795f)
            close()
        }
        canvas.drawPath(burntLeft, burntPaint)

        // Vibrant orange middle stepped ribbon
        val orangeMid = Path().apply {
            moveTo(230f, 786f)
            lineTo(397f, 786f)
            lineTo(426f, 815f)
            lineTo(496f, 815f)
            lineTo(488f, 823f)
            lineTo(422f, 823f)
            lineTo(393f, 795f)
            lineTo(221f, 795f)
            close()
        }
        canvas.drawPath(orangeMid, orangePaint)

        // Burnt orange right tail
        val burntRight = Path().apply {
            moveTo(503f, 815f)
            lineTo(w, 815f)
            lineTo(w, 823f)
            lineTo(495f, 823f)
            close()
        }
        canvas.drawPath(burntRight, burntPaint)
    }

    // --- 3-COLUMN HEADER ---

    private fun drawHeader(
        canvas: Canvas,
        docTitleBase: String,
        pageNum: Int,
        docNoLabel: String,
        docNumber: String,
        docDateLabel: String,
        dateStr: String,
        placeOfSupply: String,
        logoBitmap: Bitmap?,
        companyTitle: String,
        companyRightLines: List<Pair<String, Boolean>>,
        titlePaint: Paint,
        titlePageSuffixPaint: Paint,
        metaPaint: Paint,
        companyHeaderPaint: Paint,
        companyDetailPaint: Paint,
        companyDetailBoldPaint: Paint
    ) {
        // Left column: Title + Document Meta
        val titleY = 104f
        canvas.drawText(docTitleBase, MARGIN_LEFT, titleY, titlePaint)
        if (pageNum > 1) {
            val baseW = titlePaint.measureText(docTitleBase)
            val pageTag = " (Page $pageNum)"
            if (MARGIN_LEFT + baseW + titlePageSuffixPaint.measureText(pageTag) <= 245f) {
                canvas.drawText(pageTag, MARGIN_LEFT + baseW, titleY, titlePageSuffixPaint)
            } else {
                canvas.drawText("(Page $pageNum)", MARGIN_LEFT, titleY + 14f, titlePageSuffixPaint)
            }
        }
        var my = if (pageNum > 1 && MARGIN_LEFT + titlePaint.measureText(docTitleBase) + titlePageSuffixPaint.measureText(" (Page $pageNum)") > 245f) {
            titleY + 30f
        } else {
            titleY + 19f
        }
        canvas.drawText("$docNoLabel: $docNumber", MARGIN_LEFT, my, metaPaint)
        my += 14.5f
        canvas.drawText("$docDateLabel: $dateStr", MARGIN_LEFT, my, metaPaint)
        my += 14.5f
        canvas.drawText("Place of Supply: $placeOfSupply", MARGIN_LEFT, my, metaPaint)

        // Center column: Firm Letterhead Logo
        if (logoBitmap != null && logoBitmap.width > 0 && logoBitmap.height > 0) {
            val maxLogoW = 86f
            val maxLogoH = 96f
            val scale = minOf(maxLogoW / logoBitmap.width, maxLogoH / logoBitmap.height)
            val drawW = (logoBitmap.width * scale).toInt().coerceAtLeast(1)
            val drawH = (logoBitmap.height * scale).toInt().coerceAtLeast(1)
            val cx = 297
            val cy = 126
            val dst = Rect(cx - drawW / 2, cy - drawH / 2, cx + drawW / 2, cy + drawH / 2)
            canvas.drawBitmap(logoBitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        }

        // Right column: Firm Name + Complete Right-Aligned Firm Details
        var ry = 98f
        canvas.drawText(companyTitle, MARGIN_RIGHT, ry, companyHeaderPaint)
        ry += 13f
        companyRightLines.forEach { (text, isBold) ->
            canvas.drawText(text, MARGIN_RIGHT, ry, if (isBold) companyDetailBoldPaint else companyDetailPaint)
            ry += 10.6f
        }
    }

    // --- DATA FORMATTING HELPERS ---

    private fun buildCompanyHeaderLines(
        company: CompanyDetails,
        paint: Paint,
        maxWidth: Float
    ): List<Pair<String, Boolean>> {
        val result = mutableListOf<Pair<String, Boolean>>()
        if (company.gstNumber.isNotBlank()) {
            result += "GSTIN/UIN: ${company.gstNumber.trim()}" to true
        }
        if (company.msmeNumber.isNotBlank()) {
            result += "MSME Reg No: ${company.msmeNumber.trim()}" to false
        }
        if (company.officeAddress.isNotBlank()) {
            wrapText("Office: ${company.officeAddress.trim()}", paint, maxWidth).forEach {
                result += it to false
            }
        }
        if (company.godownAddress.isNotBlank()) {
            wrapText("Godown: ${company.godownAddress.trim()}", paint, maxWidth).forEach {
                result += it to false
            }
        }
        result += "State Name: Madhya Pradesh, Code: 23" to false
        if (company.email.isNotBlank()) {
            result += "Email: ${company.email.trim()}" to false
        }
        if (company.contactNumber.isNotBlank()) {
            result += "Contact: ${company.contactNumber.trim()}" to false
        }
        return result
    }

    private fun buildBankLines(
        company: CompanyDetails,
        paint: Paint,
        maxWidth: Float
    ): List<String> {
        val lines = mutableListOf<String>()
        if (company.bankName.isNotBlank()) {
            lines += wrapText("Bank Name: ${company.bankName.trim()}", paint, maxWidth)
        }
        if (company.bankAccountNumber.isNotBlank()) {
            lines += "A/C No.: ${company.bankAccountNumber.trim()}"
        }
        if (company.bankIfsc.isNotBlank()) {
            lines += "IFSC Code: ${company.bankIfsc.trim()}"
        }
        if (company.bankBranch.isNotBlank()) {
            lines += wrapText("Branch: ${company.bankBranch.trim()}", paint, maxWidth)
        }
        if (lines.isEmpty() && company.bankAccountName.isNotBlank()) {
            lines += "A/C Name: ${company.bankAccountName.trim()}"
        }
        return lines
    }

    private fun buildPartyLines(
        order: Order,
        paint: Paint,
        maxWidth: Float
    ): List<String> {
        val lines = mutableListOf<String>()
        val partyTitle = order.partyName.trim().ifBlank { "WALK-IN PARTY" }.uppercase(Locale.ENGLISH)
        lines += wrapText(partyTitle, paint, maxWidth)
        val partyGst = order.extractedPartyGst()
        if (partyGst.isNotBlank()) {
            lines += "Client GSTIN: $partyGst"
        }
        if (order.partyMobile.isNotBlank()) {
            lines += "Mobile: ${order.partyMobile.trim()}"
        }
        val cleanAddr = order.partyGstOrAddress
            .replace(partyGst, "", ignoreCase = true)
            .replace(Regex("(?i)gstin\\s*[:\\-]?"), "")
            .trim()
            .trim(',', '-', '|', ' ')
        if (cleanAddr.isNotBlank()) {
            lines += wrapText("Address: $cleanAddr", paint, maxWidth)
        } else if (order.orderLocation.isNotBlank()) {
            lines += wrapText("Location: ${order.orderLocation.trim()}", paint, maxWidth)
        }
        return lines
    }

    private fun buildSummaryLines(order: Order): List<SummaryLine> {
        val list = mutableListOf<SummaryLine>()
        val taxable = order.taxableAmount()
        val hasDisc = order.discountAmount > 0.004
        val freight = order.freightExtraAmount()

        list += SummaryLine("Subtotal:", formatPlainInr(order.subtotal))
        if (hasDisc) {
            list += SummaryLine("Discount:", "-${formatPlainInr(order.discountAmount)}")
        }
        if (hasDisc && order.taxAmount > 0.004) {
            list += SummaryLine("Taxable Value:", formatPlainInr(taxable))
        }

        val slabs = order.gstSlabBreakdown()
        if (slabs.isEmpty()) {
            if (order.taxAmount > 0.004 || order.taxPercent > 0.0) {
                val cgst = order.taxAmount / 2.0
                val sgst = order.taxAmount - cgst
                val halfStr = BdEntFormatter.formatQty(order.taxPercent / 2.0)
                list += SummaryLine("CGST ($halfStr%):", formatPlainInr(cgst))
                list += SummaryLine("SGST ($halfStr%):", formatPlainInr(sgst))
            }
        } else {
            slabs.forEach { (slabRate, slabTax) ->
                val cgst = slabTax / 2.0
                val sgst = slabTax - cgst
                val halfStr = BdEntFormatter.formatQty(slabRate / 2.0)
                list += SummaryLine("CGST ($halfStr%):", formatPlainInr(cgst))
                list += SummaryLine("SGST ($halfStr%):", formatPlainInr(sgst))
            }
        }

        if (freight > 0.004) {
            list += SummaryLine("Freight / Extra:", formatPlainInr(freight))
        }

        list += SummaryLine(
            label = "Grand Total:",
            value = formatPlainInr(order.grandTotal),
            isGrandTotal = true
        )

        if (order.advancePaid > 0.004) {
            list += SummaryLine("Advance Paid:", formatPlainInr(order.advancePaid))
            list += SummaryLine("Balance Due:", formatPlainInr(order.balanceAfterAdvance()))
        }

        return list
    }

    private fun buildFooterMicroText(company: CompanyDetails): String {
        val parts = mutableListOf<String>()
        if (company.officeAddress.isNotBlank()) {
            val compactOffice = company.officeAddress.trim().take(50)
            parts += "Office: $compactOffice"
        }
        if (company.contactNumber.isNotBlank()) {
            parts += "Contact: ${company.contactNumber.trim()}"
        }
        if (company.email.isNotBlank()) {
            parts += "Email: ${company.email.trim()}"
        }
        if (company.gstNumber.isNotBlank()) {
            parts += "GSTIN: ${company.gstNumber.trim()}"
        }
        return parts.joinToString("  |  ")
    }

    private fun financialYearLabel(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val year = cal.get(Calendar.YEAR)
        val month0 = cal.get(Calendar.MONTH) // 0 = Jan, 3 = Apr
        val startYear = if (month0 >= Calendar.APRIL) year else year - 1
        val endShort = (startYear + 1) % 100
        return String.format(Locale.ENGLISH, "%d-%02d", startYear, endShort)
    }

    private fun resolvePlaceOfSupply(order: Order): String {
        val gst = order.extractedPartyGst()
        if (gst.length >= 2 && gst.substring(0, 2).all { it.isDigit() }) {
            val code = gst.substring(0, 2)
            val state = INDIAN_STATE_CODES[code]
            if (state != null) return "$state ($code)"
        }
        return "Madhya Pradesh (23)"
    }

    private fun formatPlainInr(amount: Double): String {
        val safe = if (amount.isNaN() || amount.isInfinite()) 0.0 else amount
        val nf = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
            isGroupingUsed = false
        }
        return "₹${nf.format(safe)}"
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        clean.split("\n").forEach { para ->
            val words = para.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) return@forEach
            var current = words.first()
            for (i in 1 until words.size) {
                val candidate = "$current ${words[i]}"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = candidate
                } else {
                    lines += current
                    current = words[i]
                }
            }
            lines += current
        }
        return lines
    }

    private fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    // --- INDIAN RUPEE AMOUNT IN WORDS ---

    private val ONES = arrayOf(
        "", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
        "seventeen", "eighteen", "nineteen"
    )
    private val TENS = arrayOf(
        "", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"
    )

    private fun twoDigitWords(n: Int): String {
        if (n <= 0) return ""
        return if (n < 20) ONES[n] else {
            val t = TENS[n / 10]
            val o = ONES[n % 10]
            if (o.isEmpty()) t else "$t-$o"
        }
    }

    private fun numberToIndianWords(num: Long): String {
        if (num == 0L) return "zero"
        val parts = mutableListOf<String>()
        var rem = num

        val crore = (rem / 10_000_000L).toInt()
        if (crore > 0) {
            parts += "${numberToIndianWords(crore.toLong())} crore"
            rem %= 10_000_000L
        }
        val lakh = (rem / 100_000L).toInt()
        if (lakh > 0) {
            parts += "${twoDigitWords(lakh)} lakh"
            rem %= 100_000L
        }
        val thousand = (rem / 1_000L).toInt()
        if (thousand > 0) {
            parts += "${twoDigitWords(thousand)} thousand"
            rem %= 1_000L
        }
        val hundred = (rem / 100L).toInt()
        if (hundred > 0) {
            parts += "${ONES[hundred]} hundred"
            rem %= 100L
        }
        if (rem > 0) {
            if (parts.isNotEmpty()) {
                parts += "and ${twoDigitWords(rem.toInt())}"
            } else {
                parts += twoDigitWords(rem.toInt())
            }
        }
        return parts.joinToString(" ")
    }

    private fun amountInIndianWords(amount: Double): String {
        val safe = if (amount.isNaN() || amount.isInfinite() || amount < 0.0) 0.0 else amount
        val totalPaise = (safe * 100.0).roundToLong()
        val rupees = totalPaise / 100L
        val paise = (totalPaise % 100L).toInt()
        val rupeePart = "${numberToIndianWords(rupees)} rupees"
        val full = if (paise > 0) {
            "$rupeePart and ${twoDigitWords(paise)} paise only."
        } else {
            "$rupeePart only."
        }
        return full.replaceFirstChar { it.uppercase(Locale.ENGLISH) }
    }

    private val INDIAN_STATE_CODES = mapOf(
        "07" to "Delhi",
        "08" to "Rajasthan",
        "09" to "Uttar Pradesh",
        "22" to "Chhattisgarh",
        "23" to "Madhya Pradesh",
        "24" to "Gujarat",
        "27" to "Maharashtra",
        "29" to "Karnataka",
        "33" to "Tamil Nadu"
    )
}
