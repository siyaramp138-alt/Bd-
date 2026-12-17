package com.example.data

import android.content.ClipData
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
import java.io.FileOutputStream
import java.util.Locale

/**
 * Branded multi-page A4 PDF & system Share helpers for Items Catalog, Single Items,
 * Price List items, Orders List, Parties Directory, Party Statements, and Reports.
 */
object CatalogPdfShareHelper {

    private fun exportsCacheDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun safeSlug(raw: String?, maxLen: Int = 28): String =
        raw.orEmpty()
            .trim()
            .replace(Regex("[^a-zA-Z0-9]+"), "_")
            .trim('_')
            .take(maxLen)

    /**
     * Saves any generated PDF [sourceFile] directly to Downloads/BD_Ent_Reports with zero storage permissions.
     */
    fun savePdfFileToDownloads(
        context: Context,
        sourceFile: File,
        subFolder: String = "BD_Ent_Reports"
    ): Result<ExportImportUtils.DownloadedPdfResult> = runCatching {
        val fileName = sourceFile.name
        val bytes = sourceFile.readBytes()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$subFolder")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create PDF in Downloads.")
            try {
                resolver.openOutputStream(uri)?.use { out -> out.write(bytes) }
                    ?: throw IllegalStateException("Unable to write PDF to Downloads.")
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
                locationLabel = "Downloads/$subFolder/$fileName"
            )
        } else {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir,
                subFolder
            ).apply { mkdirs() }
            val outFile = File(dir, fileName)
            outFile.writeBytes(bytes)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            ExportImportUtils.DownloadedPdfResult(
                uri = uri,
                fileName = fileName,
                locationLabel = "Downloads/$subFolder/$fileName"
            )
        }
    }

    // -------------------------------------------------------------------------
    // 1. ITEMS CATALOG PDF (Full List / Opened Group / Selected Items)
    // -------------------------------------------------------------------------
    fun generateItemsCatalogPdfFile(
        context: Context,
        products: List<Product>,
        groupTitle: String? = null,
        company: CompanyDetails = CompanyDetailsStore.load(context)
    ): Result<File> = runCatching {
        require(products.isNotEmpty()) { "No items available to export." }
        val pageWidth = 595
        val pageHeight = 842
        val margin = 28f
        val contentWidth = pageWidth - (margin * 2f)

        val pdfDocument = PdfDocument()
        var pageNum = 1
        var currentPage = pdfDocument.startPage(
            PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        )
        var canvas = currentPage.canvas

        val headerBgPaint = Paint().apply { color = Color.parseColor("#0F3D91") }
        val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 9.5f
        }
        val rightSubPaint = Paint(headerSubPaint).apply { textAlign = Paint.Align.RIGHT }
        val groupBgPaint = Paint().apply { color = Color.parseColor("#E8EFFC") }
        val groupTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F3D91")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tableHeaderPaint = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rightThPaint = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }
        val itemNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val itemSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 8.2f
        }
        val ratePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F3D91")
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val rightMutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 8.2f
            textAlign = Paint.Align.RIGHT
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 0.7f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.3f
        }
        val rightFooterPaint = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }

        val dateStr = BdEntFormatter.formatDate(System.currentTimeMillis())
        val bannerTitle = if (groupTitle.isNullOrBlank()) {
            "ITEMS CATALOG (${products.size} ITEMS)"
        } else {
            "ITEMS CATALOG — ${groupTitle.uppercase(Locale.ROOT)} (${products.size})"
        }
        val brandName = company.companyName.ifBlank { "B D ENTERPRISES" }

        fun drawHeader(c: Canvas, isFirstPage: Boolean): Float {
            var y = margin
            val bannerH = if (isFirstPage) 64f else 40f
            c.drawRoundRect(margin, y, margin + contentWidth, y + bannerH, 8f, 8f, headerBgPaint)
            c.drawText(brandName.take(36), margin + 14f, y + 23f, headerTitlePaint)
            c.drawText(bannerTitle.take(64), margin + 14f, y + 38f, headerSubPaint)
            if (isFirstPage) {
                val info = listOfNotNull(
                    company.contactNumber.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
                    company.gstNumber.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" },
                    "Date: $dateStr"
                ).joinToString("  |  ")
                c.drawText(info.take(92), margin + 14f, y + 53f, headerSubPaint)
            } else {
                c.drawText("Date: $dateStr", margin + contentWidth - 14f, y + 24f, rightSubPaint)
            }
            y += bannerH + 8f
            c.drawRect(margin, y, margin + contentWidth, y + 19f, tableHeaderPaint)
            c.drawText("#", margin + 5f, y + 13f, thPaint)
            c.drawText("Item Name & Description", margin + 30f, y + 13f, thPaint)
            c.drawText("Unit", margin + 365f, y + 13f, thPaint)
            c.drawText("GST %", margin + 452f, y + 13f, rightThPaint)
            c.drawText("Rate (INR)", margin + contentWidth - 6f, y + 13f, rightThPaint)
            return y + 22f
        }

        fun drawFooter(c: Canvas, page: Int) {
            val fy = pageHeight - 15f
            c.drawLine(margin, fy - 9f, margin + contentWidth, fy - 9f, linePaint)
            c.drawText("$brandName • Items Catalog (${products.size} items)", margin, fy, footerPaint)
            c.drawText("Page $page", margin + contentWidth, fy, rightFooterPaint)
        }

        var cursorY = drawHeader(canvas, true)

        fun ensureSpace(needed: Float) {
            if (cursorY + needed > pageHeight - 32f) {
                drawFooter(canvas, pageNum)
                pdfDocument.finishPage(currentPage)
                pageNum += 1
                currentPage = pdfDocument.startPage(
                    PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                )
                canvas = currentPage.canvas
                cursorY = drawHeader(canvas, false)
            }
        }

        val grouped = products
            .groupBy { it.effectiveGroup() }
            .toList()
            .sortedBy { it.first.lowercase(Locale.ROOT) }

        var serial = 1
        grouped.forEach { (grpName, grpProducts) ->
            ensureSpace(24f)
            canvas.drawRoundRect(margin, cursorY, margin + contentWidth, cursorY + 19f, 4f, 4f, groupBgPaint)
            canvas.drawText("${grpName.take(54)} (${grpProducts.size})", margin + 8f, cursorY + 13f, groupTextPaint)
            cursorY += 22f

            grpProducts.forEach { prod ->
                val hasPhoto = prod.hasPhoto()
                val subLine = buildList {
                    if (prod.subGroup.isNotBlank()) add(prod.subGroup.trim())
                    if (prod.sku.isNotBlank()) add("SKU: ${prod.sku.trim()}")
                    if (prod.description.isNotBlank()) add(prod.description.trim())
                }.joinToString(" • ")
                val rowHeight = when {
                    hasPhoto -> 40f
                    subLine.isNotBlank() -> 28f
                    else -> 20f
                }
                ensureSpace(rowHeight + 2f)

                val rowTop = cursorY
                canvas.drawText(serial.toString(), margin + 4f, rowTop + 13f, itemSubPaint)

                val textStartX = if (hasPhoto) {
                    val bmp = OrderPhotoHelper.decodeBase64ToBitmap(prod.photoBase64)
                    if (bmp != null) {
                        canvas.drawBitmap(bmp, null, RectF(margin + 26f, rowTop + 2f, margin + 58f, rowTop + 34f), null)
                        bmp.recycle()
                    }
                    margin + 64f
                } else {
                    margin + 30f
                }

                val maxNameChars = if (hasPhoto) 46 else 54
                canvas.drawText(prod.name.take(maxNameChars), textStartX, rowTop + 12.5f, itemNamePaint)
                if (subLine.isNotBlank()) {
                    canvas.drawText(subLine.take(if (hasPhoto) 54 else 64), textStartX, rowTop + 23.5f, itemSubPaint)
                }

                canvas.drawText(prod.unit.ifBlank { "Pcs" }.take(12), margin + 365f, rowTop + 13f, itemSubPaint)
                val gstLabel = if (prod.gstPercent > 0.0) "${BdEntFormatter.formatQty(prod.gstPercent)}%" else "0%"
                canvas.drawText(gstLabel, margin + 452f, rowTop + 13f, rightMutedPaint)

                canvas.drawText(BdEntFormatter.formatInr(prod.sellingRate), margin + contentWidth - 6f, rowTop + 13f, ratePaint)
                if (prod.gstPercent > 0.0 && rowHeight >= 28f) {
                    canvas.drawText(
                        "Incl: ${BdEntFormatter.formatInr(prod.rateWithGst())}",
                        margin + contentWidth - 6f,
                        rowTop + 23.5f,
                        rightMutedPaint
                    )
                }

                cursorY += rowHeight
                canvas.drawLine(margin, cursorY - 1.5f, margin + contentWidth, cursorY - 1.5f, linePaint)
                serial += 1
            }
            cursorY += 4f
        }

        drawFooter(canvas, pageNum)
        pdfDocument.finishPage(currentPage)

        val slug = safeSlug(groupTitle)
        val fileName = if (slug.isNotBlank()) {
            "BD_Ent_Items_${slug}_${BdEntFormatter.fileTimestamp()}.pdf"
        } else {
            "BD_Ent_Items_${BdEntFormatter.fileTimestamp()}.pdf"
        }
        val outFile = File(exportsCacheDir(context), fileName)
        try {
            FileOutputStream(outFile).use { fos -> pdfDocument.writeTo(fos) }
        } finally {
            pdfDocument.close()
        }
        outFile
    }

    // -------------------------------------------------------------------------
    // 2. SINGLE ITEM / PRICE LIST ITEM SHARE TEXT & BRANDED CARD PDF
    // -------------------------------------------------------------------------
    fun buildProductShareText(product: Product, company: CompanyDetails): String = buildString {
        append("*${company.companyName.ifBlank { "B D ENTERPRISES" }}*\n")
        append("📦 *${product.name}*\n")
        if (product.category.isNotBlank()) {
            append("Group: ${product.effectiveGroup()}")
            if (product.subGroup.isNotBlank()) append(" › ${product.subGroup.trim()}")
            append("\n")
        }
        append("Rate: *${BdEntFormatter.formatInr(product.sellingRate)}* / ${product.unit.ifBlank { "Pcs" }}\n")
        if (product.gstPercent > 0.0) {
            append("GST: ${BdEntFormatter.formatQty(product.gstPercent)}% (Incl. GST: ${BdEntFormatter.formatInr(product.rateWithGst())})\n")
        }
        if (product.sku.isNotBlank()) append("Code/SKU: ${product.sku}\n")
        if (product.description.isNotBlank()) append("Details: ${product.description}\n")
        if (company.contactNumber.isNotBlank()) append("\nPh: ${company.contactNumber}")
    }

    fun buildPriceListItemShareText(item: PriceListItem, company: CompanyDetails): String = buildString {
        append("*${company.companyName.ifBlank { "B D ENTERPRISES" }} — Price List*\n")
        append("🏷️ *${item.name}*\n")
        append("Group: ${item.effectiveGroup()}")
        if (item.subGroup.isNotBlank()) append(" › ${item.subGroup.trim()}")
        append("\n")
        append("Rate: *${BdEntFormatter.formatInr(item.rate)}* / ${item.unit.ifBlank { "Pcs" }}\n")
        if (item.mrp > 0.0) append("MRP: ${BdEntFormatter.formatInr(item.mrp)}\n")
        if (item.gstPercent > 0.0) {
            append("GST: ${BdEntFormatter.formatQty(item.gstPercent)}% (Incl. GST: ${BdEntFormatter.formatInr(item.rateWithGst())})\n")
        }
        if (item.minOrderQty.isNotBlank()) append("Min Order Qty: ${item.minOrderQty}\n")
        if (item.description.isNotBlank()) append("Specs: ${item.description}\n")
        if (company.contactNumber.isNotBlank()) append("\nPh: ${company.contactNumber}")
    }

    fun shareItemWithOptionalPhoto(
        context: Context,
        title: String,
        shareText: String,
        photoBase64: String
    ): Result<Unit> = runCatching {
        if (photoBase64.isNotBlank()) {
            val bmp = OrderPhotoHelper.decodeBase64ToBitmap(photoBase64)
            if (bmp != null) {
                val imgFile = File(exportsCacheDir(context), "item_${safeSlug(title, 20)}_${System.currentTimeMillis()}.jpg")
                FileOutputStream(imgFile).use { out ->
                    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
                }
                bmp.recycle()
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imgFile)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, shareText)
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    clipData = ClipData.newRawUri(imgFile.name, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(intent, "Share $title").apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                return@runCatching
            }
        }
        ExportImportUtils.sharePlainTextReport(context, title, shareText).getOrThrow()
    }

    fun generateSingleItemCardPdfFile(
        context: Context,
        itemName: String,
        groupName: String,
        subGroupName: String,
        unit: String,
        rate: Double,
        gstPercent: Double,
        mrp: Double = 0.0,
        skuOrMoqLabel: String = "",
        skuOrMoqValue: String = "",
        description: String = "",
        photoBase64: String = "",
        badgeTitle: String = "ITEM CATALOG SHEET",
        company: CompanyDetails = CompanyDetailsStore.load(context)
    ): Result<File> = runCatching {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val contentWidth = pageWidth - (margin * 2f)

        val pdfDocument = PdfDocument()
        val page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas = page.canvas

        val brandBlue = Color.parseColor("#0F3D91")
        val headerBg = Paint().apply { color = brandBlue }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 10.5f
        }
        val itemTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rateHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brandBlue
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11.5f
        }
        val cardBg = Paint().apply { color = Color.parseColor("#F8FAFC") }
        val cardBorder = Paint().apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        // Top Banner
        canvas.drawRoundRect(margin, margin, margin + contentWidth, margin + 84f, 12f, 12f, headerBg)
        canvas.drawText(company.companyName.ifBlank { "B D ENTERPRISES" }.take(32), margin + 18f, margin + 34f, titleWhite)
        canvas.drawText(badgeTitle, margin + 18f, margin + 54f, subWhite)
        val infoLine = listOfNotNull(
            company.contactNumber.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
            company.gstNumber.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" },
            "Date: ${BdEntFormatter.formatDate(System.currentTimeMillis())}"
        ).joinToString("  •  ")
        canvas.drawText(infoLine.take(78), margin + 18f, margin + 72f, subWhite)

        var y = margin + 110f

        // Optional Photo Box
        if (photoBase64.isNotBlank()) {
            val bmp = OrderPhotoHelper.decodeBase64ToBitmap(photoBase64)
            if (bmp != null) {
                val photoBox = RectF(margin, y, margin + 220f, y + 220f)
                canvas.drawRoundRect(photoBox, 14f, 14f, cardBg)
                canvas.drawBitmap(bmp, null, RectF(margin + 6f, y + 6f, margin + 214f, y + 214f), Paint(Paint.FILTER_BITMAP_FLAG))
                canvas.drawRoundRect(photoBox, 14f, 14f, cardBorder)
                bmp.recycle()

                // Right side rate & group summary
                val rx = margin + 242f
                drawWrappedText(canvas, itemName, rx, y + 26f, contentWidth - 246f, itemTitlePaint, 26f, 3)
                canvas.drawText(BdEntFormatter.formatInr(rate), rx, y + 124f, rateHighlightPaint)
                canvas.drawText("per ${unit.ifBlank { "Pcs" }}", rx, y + 144f, labelPaint)
                if (gstPercent > 0.0) {
                    val incl = rate + (rate * gstPercent / 100.0)
                    canvas.drawText(
                        "GST ${BdEntFormatter.formatQty(gstPercent)}%  •  Incl: ${BdEntFormatter.formatInr(incl)}",
                        rx,
                        y + 168f,
                        valuePaint
                    )
                }
                if (mrp > 0.0) {
                    canvas.drawText("MRP: ${BdEntFormatter.formatInr(mrp)}", rx, y + 190f, valuePaint)
                }
                y += 244f
            }
        } else {
            y = drawWrappedText(canvas, itemName, margin, y + 20f, contentWidth, itemTitlePaint, 26f, 3) + 12f
            canvas.drawText("${BdEntFormatter.formatInr(rate)}  / ${unit.ifBlank { "Pcs" }}", margin, y + 16f, rateHighlightPaint)
            y += 38f
        }

        // Specs Card
        val rows = buildList {
            add("Item Group" to groupName.ifBlank { "General" })
            if (subGroupName.isNotBlank()) add("Sub Group" to subGroupName)
            add("Unit" to unit.ifBlank { "Pcs" })
            add("Selling Rate" to BdEntFormatter.formatInr(rate))
            if (gstPercent > 0.0) {
                add("GST %" to "${BdEntFormatter.formatQty(gstPercent)}%")
                add("Rate Incl. GST" to BdEntFormatter.formatInr(rate + (rate * gstPercent / 100.0)))
            }
            if (mrp > 0.0) add("MRP" to BdEntFormatter.formatInr(mrp))
            if (skuOrMoqLabel.isNotBlank() && skuOrMoqValue.isNotBlank()) add(skuOrMoqLabel to skuOrMoqValue)
        }

        val cardTop = y
        val cardH = (rows.size * 28f) + 28f
        canvas.drawRoundRect(margin, cardTop, margin + contentWidth, cardTop + cardH, 12f, 12f, cardBg)
        canvas.drawRoundRect(margin, cardTop, margin + contentWidth, cardTop + cardH, 12f, 12f, cardBorder)
        var ry = cardTop + 26f
        rows.forEach { (k, v) ->
            canvas.drawText(k, margin + 16f, ry, labelPaint)
            canvas.drawText(v.take(54), margin + 170f, ry, valuePaint)
            ry += 28f
        }
        y = cardTop + cardH + 22f

        if (description.isNotBlank()) {
            canvas.drawText("ITEM DESCRIPTION / SPECIFICATIONS", margin, y, labelPaint)
            y += 20f
            drawWrappedText(canvas, description, margin, y, contentWidth, valuePaint, 18f, 10)
        }

        pdfDocument.finishPage(page)

        val fileName = "BD_Ent_Item_${safeSlug(itemName, 24).ifBlank { "Item" }}_${BdEntFormatter.fileTimestamp()}.pdf"
        val outFile = File(exportsCacheDir(context), fileName)
        try {
            FileOutputStream(outFile).use { fos -> pdfDocument.writeTo(fos) }
        } finally {
            pdfDocument.close()
        }
        outFile
    }

    // -------------------------------------------------------------------------
    // 3. ORDERS LIST PDF
    // -------------------------------------------------------------------------
    fun generateOrdersListPdfFile(
        context: Context,
        orders: List<Order>,
        reportTitle: String = "ORDERS & ESTIMATES SUMMARY",
        company: CompanyDetails = CompanyDetailsStore.load(context)
    ): Result<File> = runCatching {
        require(orders.isNotEmpty()) { "No orders to export." }
        val pageWidth = 595
        val pageHeight = 842
        val margin = 28f
        val contentWidth = pageWidth - (margin * 2f)

        val pdfDocument = PdfDocument()
        var pageNum = 1
        var currentPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = currentPage.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#0F3D91") }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 16.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DBEAFE"); textSize = 9.2f }
        val thBg = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155"); textSize = 8.8f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rightTh = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 9.4f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#475569"); textSize = 8.2f }
        val rightBold = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT; color = Color.parseColor("#0F3D91") }
        val linePaint = Paint().apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 0.7f }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#64748B"); textSize = 8.2f }
        val rightFooter = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }

        val brandName = company.companyName.ifBlank { "B D ENTERPRISES" }
        val dateStr = BdEntFormatter.formatDate(System.currentTimeMillis())

        fun drawHeader(c: Canvas, first: Boolean): Float {
            var y = margin
            val h = if (first) 60f else 38f
            c.drawRoundRect(margin, y, margin + contentWidth, y + h, 8f, 8f, headerBg)
            c.drawText(brandName.take(36), margin + 12f, y + 22f, titleWhite)
            c.drawText("${reportTitle.take(48)} (${orders.size})  •  $dateStr", margin + 12f, y + 38f, subWhite)
            if (first) {
                val totalAmt = orders.sumOf { it.grandTotal }
                c.drawText("Total Value: ${BdEntFormatter.formatInr(totalAmt)}", margin + 12f, y + 52f, subWhite)
            }
            y += h + 8f
            c.drawRect(margin, y, margin + contentWidth, y + 19f, thBg)
            c.drawText("Order # / Date", margin + 6f, y + 13f, thPaint)
            c.drawText("Party & Location", margin + 132f, y + 13f, thPaint)
            c.drawText("Status", margin + 370f, y + 13f, thPaint)
            c.drawText("Amount", margin + contentWidth - 6f, y + 13f, rightTh)
            return y + 22f
        }

        fun drawFooter(c: Canvas, p: Int) {
            val fy = pageHeight - 15f
            c.drawLine(margin, fy - 9f, margin + contentWidth, fy - 9f, linePaint)
            c.drawText("$brandName • Orders Report", margin, fy, footerPaint)
            c.drawText("Page $p", margin + contentWidth, fy, rightFooter)
        }

        var cursorY = drawHeader(canvas, true)
        orders.forEach { order ->
            if (cursorY + 34f > pageHeight - 32f) {
                drawFooter(canvas, pageNum)
                pdfDocument.finishPage(currentPage)
                pageNum += 1
                currentPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = currentPage.canvas
                cursorY = drawHeader(canvas, false)
            }
            canvas.drawText(order.orderNumber.take(18), margin + 6f, cursorY + 12f, boldPaint)
            canvas.drawText(BdEntFormatter.formatDate(order.orderDateMillis), margin + 6f, cursorY + 23f, mutedPaint)

            canvas.drawText(order.partyName.take(36), margin + 132f, cursorY + 12f, boldPaint)
            val meta = listOfNotNull(
                order.orderLocation.takeIf { it.isNotBlank() },
                "${order.items.size} items",
                order.transportName.takeIf { it.isNotBlank() }?.let { "Tr: $it" }
            ).joinToString(" • ")
            canvas.drawText(meta.take(40), margin + 132f, cursorY + 23f, mutedPaint)

            val statusLabel = if (order.isEstimate()) "Estimate" else order.resolvedStatus().label
            canvas.drawText(statusLabel.take(14), margin + 370f, cursorY + 14f, mutedPaint)
            canvas.drawText(BdEntFormatter.formatInr(order.grandTotal), margin + contentWidth - 6f, cursorY + 15f, rightBold)

            cursorY += 30f
            canvas.drawLine(margin, cursorY - 2f, margin + contentWidth, cursorY - 2f, linePaint)
        }

        drawFooter(canvas, pageNum)
        pdfDocument.finishPage(currentPage)

        val outFile = File(exportsCacheDir(context), "BD_Ent_Orders_${BdEntFormatter.fileTimestamp()}.pdf")
        try {
            FileOutputStream(outFile).use { fos -> pdfDocument.writeTo(fos) }
        } finally {
            pdfDocument.close()
        }
        outFile
    }

    // -------------------------------------------------------------------------
    // 4. PARTIES DIRECTORY PDF & SINGLE PARTY STATEMENT PDF
    // -------------------------------------------------------------------------
    fun generatePartiesDirectoryPdfFile(
        context: Context,
        summaries: List<PartyLedgerSummary>,
        resolvedCities: Map<String, String>,
        cityTitle: String? = null,
        company: CompanyDetails = CompanyDetailsStore.load(context)
    ): Result<File> = runCatching {
        require(summaries.isNotEmpty()) { "No parties to export." }
        val pageWidth = 595
        val pageHeight = 842
        val margin = 28f
        val contentWidth = pageWidth - (margin * 2f)

        val pdfDocument = PdfDocument()
        var pageNum = 1
        var currentPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = currentPage.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#0F3D91") }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 16.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DBEAFE"); textSize = 9.2f }
        val thBg = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155"); textSize = 8.8f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rightTh = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 9.4f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#475569"); textSize = 8.1f }
        val rightBold = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT; color = Color.parseColor("#0F3D91") }
        val linePaint = Paint().apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 0.7f }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#64748B"); textSize = 8.2f }
        val rightFooter = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }

        val brandName = company.companyName.ifBlank { "B D ENTERPRISES" }
        val dateStr = BdEntFormatter.formatDate(System.currentTimeMillis())
        val titleBanner = if (cityTitle.isNullOrBlank()) {
            "PARTY DIRECTORY (${summaries.size} PARTIES)"
        } else {
            "PARTY DIRECTORY — ${cityTitle.uppercase(Locale.ROOT)} (${summaries.size})"
        }

        fun drawHeader(c: Canvas, first: Boolean): Float {
            var y = margin
            val h = if (first) 56f else 38f
            c.drawRoundRect(margin, y, margin + contentWidth, y + h, 8f, 8f, headerBg)
            c.drawText(brandName.take(36), margin + 12f, y + 22f, titleWhite)
            c.drawText("$titleBanner  •  $dateStr", margin + 12f, y + 39f, subWhite)
            y += h + 8f
            c.drawRect(margin, y, margin + contentWidth, y + 19f, thBg)
            c.drawText("#", margin + 5f, y + 13f, thPaint)
            c.drawText("Party Name & Contact", margin + 28f, y + 13f, thPaint)
            c.drawText("City / Transport", margin + 305f, y + 13f, thPaint)
            c.drawText("Orders", margin + contentWidth - 6f, y + 13f, rightTh)
            return y + 22f
        }

        fun drawFooter(c: Canvas, p: Int) {
            val fy = pageHeight - 15f
            c.drawLine(margin, fy - 9f, margin + contentWidth, fy - 9f, linePaint)
            c.drawText("$brandName • Party Directory", margin, fy, footerPaint)
            c.drawText("Page $p", margin + contentWidth, fy, rightFooter)
        }

        var cursorY = drawHeader(canvas, true)
        summaries.forEachIndexed { idx, s ->
            val city = resolvedCities[s.party.id].orEmpty().ifBlank { s.party.effectiveCity() }
            val subInfo = listOfNotNull(
                s.party.mobile.takeIf { it.isNotBlank() },
                s.party.gstOrAddress.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            val rowH = if (subInfo.isNotBlank() || s.party.transportName.isNotBlank()) 28f else 20f
            if (cursorY + rowH + 4f > pageHeight - 32f) {
                drawFooter(canvas, pageNum)
                pdfDocument.finishPage(currentPage)
                pageNum += 1
                currentPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = currentPage.canvas
                cursorY = drawHeader(canvas, false)
            }
            canvas.drawText((idx + 1).toString(), margin + 4f, cursorY + 12f, mutedPaint)
            canvas.drawText(s.party.name.take(42), margin + 28f, cursorY + 12f, boldPaint)
            if (subInfo.isNotBlank()) {
                canvas.drawText(subInfo.take(46), margin + 28f, cursorY + 23f, mutedPaint)
            }
            canvas.drawText(city.take(24), margin + 305f, cursorY + 12f, boldPaint)
            if (s.party.transportName.isNotBlank()) {
                canvas.drawText("Tr: ${s.party.transportName.take(22)}", margin + 305f, cursorY + 23f, mutedPaint)
            }
            val ordStr = if (s.orderCount > 0) "${s.orderCount} (${BdEntFormatter.formatInr(s.totalOrderAmount, false)})" else "0"
            canvas.drawText(ordStr, margin + contentWidth - 6f, cursorY + 13f, rightBold)
            cursorY += rowH
            canvas.drawLine(margin, cursorY - 1.5f, margin + contentWidth, cursorY - 1.5f, linePaint)
        }

        drawFooter(canvas, pageNum)
        pdfDocument.finishPage(currentPage)

        val slug = safeSlug(cityTitle)
        val fileName = if (slug.isNotBlank()) {
            "BD_Ent_Parties_${slug}_${BdEntFormatter.fileTimestamp()}.pdf"
        } else {
            "BD_Ent_Parties_${BdEntFormatter.fileTimestamp()}.pdf"
        }
        val outFile = File(exportsCacheDir(context), fileName)
        try {
            FileOutputStream(outFile).use { fos -> pdfDocument.writeTo(fos) }
        } finally {
            pdfDocument.close()
        }
        outFile
    }

    fun generatePartyStatementPdfFile(
        context: Context,
        summary: PartyLedgerSummary,
        resolvedCity: String,
        orders: List<Order>,
        company: CompanyDetails = CompanyDetailsStore.load(context)
    ): Result<File> = runCatching {
        val text = buildString {
            appendLine("PARTY: ${summary.party.name}")
            if (resolvedCity.isNotBlank()) appendLine("City: $resolvedCity")
            if (summary.party.mobile.isNotBlank()) appendLine("Mobile: ${summary.party.mobile}")
            if (summary.party.transportName.isNotBlank()) appendLine("Transport: ${summary.party.transportName}")
            if (summary.party.gstOrAddress.isNotBlank()) appendLine("GST / Address: ${summary.party.gstOrAddress}")
            appendLine()
            appendLine("SUMMARY")
            appendLine("Total Orders: ${summary.orderCount}")
            appendLine("Total Order Amount: ${BdEntFormatter.formatInr(summary.totalOrderAmount)}")
            if (summary.totalPaidAmount > 0.0) appendLine("Total Paid: ${BdEntFormatter.formatInr(summary.totalPaidAmount)}")
            if (summary.pendingDue > 0.0) appendLine("Pending Balance: ${BdEntFormatter.formatInr(summary.pendingDue)}")
            appendLine()
            appendLine("ORDERS & ESTIMATES (${orders.size})")
            if (orders.isEmpty()) {
                appendLine("No orders recorded for this party yet.")
            } else {
                orders.forEachIndexed { idx, o ->
                    val status = if (o.isEstimate()) "Estimate" else o.resolvedStatus().label
                    appendLine(
                        "${idx + 1}. ${o.orderNumber}  |  ${BdEntFormatter.formatDate(o.orderDateMillis)}  |  $status  |  ${BdEntFormatter.formatInr(o.grandTotal)}"
                    )
                    if (o.orderLocation.isNotBlank() || o.transportName.isNotBlank()) {
                        appendLine("   Location: ${o.orderLocation.ifBlank { "-" }}  •  Transport: ${o.transportName.ifBlank { "-" }}")
                    }
                }
            }
        }
        generateTextReportPdfFile(
            context = context,
            title = "PARTY STATEMENT — ${summary.party.name}",
            subtitle = listOfNotNull(
                resolvedCity.takeIf { it.isNotBlank() },
                summary.party.mobile.takeIf { it.isNotBlank() }
            ).joinToString(" • "),
            reportText = text,
            filePrefix = "BD_Ent_Party_${safeSlug(summary.party.name, 20).ifBlank { "Statement" }}",
            company = company
        ).getOrThrow()
    }

    // -------------------------------------------------------------------------
    // 5. GENERIC TEXT / REPORT PDF (ReportsScreen Day & Month Report, Party Statement, etc.)
    // -------------------------------------------------------------------------
    fun generateTextReportPdfFile(
        context: Context,
        title: String,
        subtitle: String = "",
        reportText: String,
        filePrefix: String = "BD_Ent_Report",
        company: CompanyDetails = CompanyDetailsStore.load(context)
    ): Result<File> = runCatching {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - (margin * 2f)

        val pdfDocument = PdfDocument()
        var pageNum = 1
        var currentPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = currentPage.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#0F3D91") }
        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 16.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DBEAFE"); textSize = 9.5f }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A"); textSize = 10f }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F3D91"); textSize = 10.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val linePaint = Paint().apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 0.7f }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#64748B"); textSize = 8.2f }
        val rightFooter = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }

        val brandName = company.companyName.ifBlank { "B D ENTERPRISES" }
        val dateStr = BdEntFormatter.formatDate(System.currentTimeMillis())

        fun drawHeader(c: Canvas): Float {
            val h = 58f
            c.drawRoundRect(margin, margin, margin + contentWidth, margin + h, 8f, 8f, headerBg)
            c.drawText(brandName.take(36), margin + 14f, margin + 23f, titleWhite)
            c.drawText(title.take(66), margin + 14f, margin + 39f, subWhite)
            val subLine = listOfNotNull(subtitle.takeIf { it.isNotBlank() }, "Generated: $dateStr").joinToString("  •  ")
            c.drawText(subLine.take(78), margin + 14f, margin + 52f, subWhite)
            return margin + h + 18f
        }

        fun drawFooter(c: Canvas, p: Int) {
            val fy = pageHeight - 16f
            c.drawLine(margin, fy - 9f, margin + contentWidth, fy - 9f, linePaint)
            c.drawText("$brandName • ${title.take(42)}", margin, fy, footerPaint)
            c.drawText("Page $p", margin + contentWidth, fy, rightFooter)
        }

        var cursorY = drawHeader(canvas)
        val rawLines = reportText.replace("\r\n", "\n").split("\n")
        rawLines.forEach { rawLine ->
            val trimmed = rawLine.trimEnd()
            if (trimmed.isBlank()) {
                cursorY += 8f
                return@forEach
            }
            val isHeading = trimmed == trimmed.uppercase(Locale.ROOT) && trimmed.any { it.isLetter() } && trimmed.length <= 52
            val paint = if (isHeading) boldPaint else bodyPaint
            val wrapped = wrapLine(trimmed, contentWidth, paint)
            wrapped.forEach { line ->
                if (cursorY + 16f > pageHeight - 32f) {
                    drawFooter(canvas, pageNum)
                    pdfDocument.finishPage(currentPage)
                    pageNum += 1
                    currentPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = currentPage.canvas
                    cursorY = drawHeader(canvas)
                }
                canvas.drawText(line, margin, cursorY, paint)
                cursorY += 15f
            }
        }

        drawFooter(canvas, pageNum)
        pdfDocument.finishPage(currentPage)

        val outFile = File(exportsCacheDir(context), "${filePrefix}_${BdEntFormatter.fileTimestamp()}.pdf")
        try {
            FileOutputStream(outFile).use { fos -> pdfDocument.writeTo(fos) }
        } finally {
            pdfDocument.close()
        }
        outFile
    }

    private fun wrapLine(text: String, maxWidth: Float, paint: Paint): List<String> {
        if (paint.measureText(text) <= maxWidth) return listOf(text)
        val result = mutableListOf<String>()
        val words = text.split(" ")
        val current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current.clear()
                current.append(candidate)
            } else {
                if (current.isNotEmpty()) {
                    result.add(current.toString())
                    current.clear()
                }
                if (paint.measureText(word) <= maxWidth) {
                    current.append(word)
                } else {
                    var idx = 0
                    while (idx < word.length) {
                        val count = paint.breakText(word, idx, word.length, true, maxWidth, null).coerceAtLeast(1)
                        result.add(word.substring(idx, idx + count))
                        idx += count
                    }
                }
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint,
        lineHeight: Float,
        maxLines: Int
    ): Float {
        val lines = wrapLine(text, maxWidth, paint).take(maxLines)
        var y = startY
        lines.forEach { line ->
            canvas.drawText(line, x, y, paint)
            y += lineHeight
        }
        return y
    }
}
