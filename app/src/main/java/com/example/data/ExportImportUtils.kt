package com.example.data

import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLEncoder
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object BdEntFormatter {

    private val dateDisplayFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    private val dateTimeDisplayFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH)
    private val dateTimeFullDisplayFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
    private val dateFileFormat = SimpleDateFormat("yyyyMMdd_HHmm", Locale.ENGLISH)
    private val dateCsvFormat = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
    private val gstinRegex = Regex("\\b\\d{2}[A-Z]{5}\\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]\\b", RegexOption.IGNORE_CASE)
    private val labeledGstRegex = Regex(
        "(?:GSTIN|GST\\s*NO\\.?|GST)\\s*[:\\-#]?\\s*([0-9A-Z]{10,16})",
        RegexOption.IGNORE_CASE
    )

    /**
     * Formats a number into Indian Rupee notation (e.g. ₹1,24,500.00 or -₹2,500.00).
     */
    fun formatInr(amount: Double, showDecimals: Boolean = true): String {
        val negative = amount < -0.004
        val absVal = abs(amount)
        val rounded = if (showDecimals) {
            String.format(Locale.US, "%.2f", absVal)
        } else {
            String.format(Locale.US, "%.0f", absVal)
        }
        val parts = rounded.split(".")
        val intPart = parts[0]
        val formattedInt = formatIndianGrouping(intPart)
        val prefix = if (negative) "-₹" else "₹"
        return if (showDecimals && parts.size > 1) {
            "$prefix$formattedInt.${parts[1]}"
        } else {
            "$prefix$formattedInt"
        }
    }

    private fun formatIndianGrouping(digits: String): String {
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val rest = digits.dropLast(3)
        val sb = StringBuilder()
        var i = rest.length
        while (i > 0) {
            val start = maxOf(0, i - 2)
            if (sb.isNotEmpty()) sb.insert(0, ',')
            sb.insert(0, rest.substring(start, i))
            i = start
        }
        return "$sb,$lastThree"
    }

    fun formatQty(qty: Double): String {
        return if (abs(qty - qty.toLong().toDouble()) < 0.001) {
            qty.toLong().toString()
        } else {
            DecimalFormat("0.##").format(qty)
        }
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "—"
        return dateDisplayFormat.format(Date(millis))
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "Just now"
        return dateTimeDisplayFormat.format(Date(millis))
    }

    fun formatFullDateTime(millis: Long): String {
        if (millis <= 0L) return "—"
        return dateTimeFullDisplayFormat.format(Date(millis))
    }

    fun extractGstNumber(raw: String): String {
        val text = raw.trim()
        if (text.isEmpty()) return ""
        gstinRegex.find(text)?.let { match ->
            return match.value.uppercase(Locale.ROOT)
        }
        labeledGstRegex.find(text)?.let { match ->
            val candidate = match.groupValues.getOrNull(1)?.trim().orEmpty().uppercase(Locale.ROOT)
            if (candidate.length >= 10 && candidate.any { it.isDigit() } && candidate.any { it.isLetter() }) {
                return candidate
            }
        }
        return ""
    }

    fun formatCsvDate(millis: Long): String {
        if (millis <= 0L) return ""
        return dateCsvFormat.format(Date(millis))
    }

    fun fileTimestamp(): String = dateFileFormat.format(Date())
}

object ExportImportUtils {

    private const val UTF8_BOM = "\uFEFF"

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private fun Context.startActivitySafely(intent: Intent) {
        val activity = findActivity()
        if (activity != null) {
            activity.startActivity(intent)
        } else {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        }
    }

    private class PdfFilePrintDocumentAdapter(
        private val pdfFile: File,
        private val documentName: String
    ) : PrintDocumentAdapter() {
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
            if (!pdfFile.exists() || pdfFile.length() <= 0L) {
                callback.onLayoutFailed("Price List PDF file could not be prepared.")
                return
            }
            val info = PrintDocumentInfo.Builder(documentName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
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
            try {
                FileInputStream(pdfFile).use { input ->
                    FileOutputStream(destination.fileDescriptor).use { output ->
                        val buffer = ByteArray(8192)
                        var bytesRead = input.read(buffer)
                        while (bytesRead >= 0) {
                            if (cancellationSignal?.isCanceled == true) {
                                callback.onWriteCancelled()
                                return
                            }
                            if (bytesRead > 0) {
                                output.write(buffer, 0, bytesRead)
                            }
                            bytesRead = input.read(buffer)
                        }
                        output.flush()
                    }
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message ?: "Unable to write PDF to printer.")
            }
        }
    }

    private fun csvEscape(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n') || escaped.contains('\r')) {
            "\"$escaped\""
        } else {
            escaped
        }
    }

    private fun appendOrdersCsvRows(sb: StringBuilder, orders: List<Order>) {
        sb.appendLine("Order Number,Type,Order Date,Party Name,Location,Transport,Mobile,Status,Items Count,Items Summary,Subtotal (INR),Discount (INR),GST Amount (INR),Grand Total (INR),Advance Paid (INR),Balance Due (INR),Notes")
        orders.sortedByDescending { it.orderDateMillis }.forEach { o ->
            val itemsSummary = o.items.joinToString("; ") { item ->
                val qtyStr = BdEntFormatter.formatQty(item.quantity)
                val unitPart = if (item.unit.isNotBlank()) " ${item.unit}" else ""
                val discPart = if (item.hasDiscount()) {
                    val pct = item.resolvedDiscountPercent()
                    if (pct > 0.0) " -${BdEntFormatter.formatQty(pct)}% disc"
                    else " -${BdEntFormatter.formatInr(item.resolvedDiscountAmount())} disc"
                } else {
                    ""
                }
                "${item.productName} ($qtyStr$unitPart$discPart)"
            }
            val combinedDiscount = o.totalItemDiscountAmount() + o.discountAmount
            sb.appendLine(
                listOf(
                    csvEscape(o.orderNumber),
                    csvEscape(o.resolvedDocumentType().label),
                    csvEscape(BdEntFormatter.formatCsvDate(o.orderDateMillis)),
                    csvEscape(o.partyName),
                    csvEscape(o.orderLocation),
                    csvEscape(o.transportName),
                    csvEscape(o.partyMobile),
                    csvEscape(if (o.isEstimate()) "Estimate" else o.resolvedStatus().label),
                    o.items.size.toString(),
                    csvEscape(itemsSummary),
                    String.format(Locale.US, "%.2f", o.subtotal),
                    String.format(Locale.US, "%.2f", combinedDiscount),
                    String.format(Locale.US, "%.2f", o.taxAmount),
                    String.format(Locale.US, "%.2f", o.grandTotal),
                    String.format(Locale.US, "%.2f", o.advancePaid),
                    String.format(Locale.US, "%.2f", if (o.isEstimate()) 0.0 else o.balanceAfterAdvance()),
                    csvEscape(o.notes)
                ).joinToString(",")
            )
        }
    }

    private fun appendStockCsvRows(sb: StringBuilder, products: List<Product>) {
        sb.appendLine("Item Name,SKU,Item Group,Item Sub Group,Location,Unit,Description,Purchase Rate (INR),Selling Rate (INR),Default GST %,Current Stock,Min Alert Level,Stock Value (INR),Alert Status")
        products.sortedBy { it.name.lowercase(Locale.ROOT) }.forEach { p ->
            val status = when {
                p.outOfStock() -> "OUT OF STOCK"
                p.lowStockAlert() -> "LOW STOCK"
                else -> "OK"
            }
            sb.appendLine(
                listOf(
                    csvEscape(p.name),
                    csvEscape(p.sku),
                    csvEscape(p.category),
                    csvEscape(p.subGroup),
                    csvEscape(p.location),
                    csvEscape(p.unit),
                    csvEscape(p.description),
                    String.format(Locale.US, "%.2f", p.purchaseRate),
                    String.format(Locale.US, "%.2f", p.sellingRate),
                    String.format(Locale.US, "%.2f", p.gstPercent),
                    BdEntFormatter.formatQty(p.stockQty),
                    BdEntFormatter.formatQty(p.minAlertLevel),
                    String.format(Locale.US, "%.2f", p.stockValue()),
                    status
                ).joinToString(",")
            )
        }
    }

    fun buildOrdersCsv(orders: List<Order>): String {
        val sb = StringBuilder(UTF8_BOM)
        appendOrdersCsvRows(sb, orders)
        return sb.toString()
    }

    fun buildStockCsv(products: List<Product>): String {
        val sb = StringBuilder(UTF8_BOM)
        appendStockCsvRows(sb, products)
        return sb.toString()
    }

    /**
     * Generates a single Excel-compatible UTF-8 CSV containing both the current Inventory List
     * and the complete Order History in clearly delimited sections.
     */
    fun buildInventoryAndOrdersCsv(
        products: List<Product>,
        orders: List<Order>
    ): String {
        val sb = StringBuilder(UTF8_BOM)
        sb.appendLine("Report,Exported At,Inventory Items,Orders Count")
        sb.appendLine(
            listOf(
                csvEscape("BD Enterprises — Inventory & Order History"),
                csvEscape(BdEntFormatter.formatDateTime(System.currentTimeMillis())),
                products.size.toString(),
                orders.size.toString()
            ).joinToString(",")
        )
        sb.appendLine()
        sb.appendLine("SECTION: INVENTORY LIST")
        appendStockCsvRows(sb, products)
        sb.appendLine()
        sb.appendLine("SECTION: ORDER HISTORY")
        appendOrdersCsvRows(sb, orders)
        return sb.toString()
    }

    fun buildPartyDuesCsv(summaries: List<PartyLedgerSummary>): String {
        val sb = StringBuilder(UTF8_BOM)
        sb.appendLine("Party Name,City,Type,Mobile,GST / Address,Transport,Opening Balance (INR),Total Orders (INR),Total Paid (INR),Pending Due (INR),Order Count,Payment Count")
        summaries.sortedByDescending { it.pendingDue }.forEach { s ->
            sb.appendLine(
                listOf(
                    csvEscape(s.party.name),
                    csvEscape(s.party.effectiveCity()),
                    csvEscape(s.party.resolvedType().label),
                    csvEscape(s.party.mobile),
                    csvEscape(s.party.gstOrAddress),
                    csvEscape(s.party.transportName),
                    String.format(Locale.US, "%.2f", s.party.openingBalance),
                    String.format(Locale.US, "%.2f", s.totalOrderAmount),
                    String.format(Locale.US, "%.2f", s.totalPaidAmount),
                    String.format(Locale.US, "%.2f", s.pendingDue),
                    s.orderCount.toString(),
                    s.paymentCount.toString()
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildJsonBackup(
        parties: List<Party>,
        products: List<Product>,
        orders: List<Order>,
        payments: List<Payment>
    ): String {
        val root = JSONObject().apply {
            put("company", "BD Ent")
            put("schemaVersion", 1)
            put("exportedAtMillis", System.currentTimeMillis())
            put("parties", JSONArray().apply {
                parties.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("mobile", p.mobile)
                        put("gstOrAddress", p.gstOrAddress)
                        put("city", p.city)
                        put("transportName", p.transportName)
                        put("partyType", p.partyType)
                        put("openingBalance", p.openingBalance)
                    })
                }
            })
            put("products", JSONArray().apply {
                products.forEach { pr ->
                    put(JSONObject().apply {
                        put("id", pr.id)
                        put("name", pr.name)
                        put("sku", pr.sku)
                        put("unit", pr.unit)
                        put("category", pr.category)
                        put("subGroup", pr.subGroup)
                        put("location", pr.location)
                        put("purchaseRate", pr.purchaseRate)
                        put("sellingRate", pr.sellingRate)
                        put("gstPercent", pr.gstPercent)
                        put("stockQty", pr.stockQty)
                        put("minAlertLevel", pr.minAlertLevel)
                        put("description", pr.description)
                        put("photoBase64", pr.photoBase64)
                    })
                }
            })
            put("orders", JSONArray().apply {
                orders.forEach { o ->
                    put(JSONObject().apply {
                        put("id", o.id)
                        put("orderNumber", o.orderNumber)
                        put("documentType", o.documentType)
                        put("firmId", o.resolvedFirmId())
                        put("partyId", o.partyId)
                        put("partyName", o.partyName)
                        put("partyMobile", o.partyMobile)
                        put("partyGstOrAddress", o.partyGstOrAddress)
                        put("orderLocation", o.orderLocation)
                        put("transportName", o.transportName)
                        put("orderDateMillis", o.orderDateMillis)
                        put("status", o.status)
                        put("subtotal", o.subtotal)
                        put("taxPercent", o.taxPercent)
                        put("taxAmount", o.taxAmount)
                        put("gstInclusive", false)
                        put("discountAmount", o.discountAmount)
                        put("grandTotal", o.grandTotal)
                        put("advancePaid", o.advancePaid)
                        put("notes", o.notes)
                        put("photoBase64", o.primaryPhotoBase64())
                        put("photoBase64List", JSONArray().apply {
                            o.allPhotosBase64().forEach { put(it) }
                        })
                        put("items", JSONArray().apply {
                            o.items.forEach { it ->
                                put(JSONObject().apply {
                                    put("productId", it.productId)
                                    put("productName", it.productName)
                                    put("sku", it.sku)
                                    put("unit", it.unit)
                                    put("quantity", it.quantity)
                                    put("unitPrice", it.unitPrice)
                                    put("discountPercent", it.discountPercent)
                                    put("discountAmount", it.discountAmount)
                                    put("gstPercent", it.gstPercent)
                                    put("gstAmount", it.gstAmount)
                                    put("lineTotal", it.lineTotal)
                                    put("delivered", it.delivered)
                                    put("notStock", it.notStock)
                                    put("cancelled", it.cancelled)
                                    put("trashed", it.trashed)
                                    put("trashedQty", it.trashedQty)
                                    put("trashedAtMillis", it.trashedAtMillis)
                                })
                            }
                        })
                    })
                }
            })
            put("payments", JSONArray().apply {
                payments.forEach { pay ->
                    put(JSONObject().apply {
                        put("id", pay.id)
                        put("partyId", pay.partyId)
                        put("partyName", pay.partyName)
                        put("orderId", pay.orderId)
                        put("orderNumber", pay.orderNumber)
                        put("amount", pay.amount)
                        put("paymentMode", pay.paymentMode)
                        put("paymentDateMillis", pay.paymentDateMillis)
                        put("referenceNote", pay.referenceNote)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun parseJsonBackup(jsonText: String): Result<BackupPayload> = runCatching {
        val root = JSONObject(jsonText)
        val partiesArr = root.optJSONArray("parties") ?: JSONArray()
        val productsArr = root.optJSONArray("products") ?: JSONArray()
        val ordersArr = root.optJSONArray("orders") ?: JSONArray()
        val paymentsArr = root.optJSONArray("payments") ?: JSONArray()

        val parties = buildList {
            for (i in 0 until partiesArr.length()) {
                val o = partiesArr.getJSONObject(i)
                add(
                    Party(
                        id = o.optString("id", ""),
                        name = o.optString("name", ""),
                        mobile = o.optString("mobile", ""),
                        gstOrAddress = o.optString("gstOrAddress", ""),
                        city = o.optString("city", ""),
                        transportName = o.optString("transportName", ""),
                        partyType = o.optString("partyType", PartyType.CUSTOMER.name),
                        openingBalance = o.optDouble("openingBalance", 0.0)
                    )
                )
            }
        }

        val products = buildList {
            for (i in 0 until productsArr.length()) {
                val o = productsArr.getJSONObject(i)
                add(
                    Product(
                        id = o.optString("id", ""),
                        name = o.optString("name", ""),
                        sku = o.optString("sku", ""),
                        unit = o.optString("unit", "Pcs"),
                        category = o.optString("category", ""),
                        subGroup = o.optString("subGroup", ""),
                        location = o.optString("location", ""),
                        purchaseRate = o.optDouble("purchaseRate", 0.0),
                        sellingRate = o.optDouble("sellingRate", 0.0),
                        gstPercent = o.optDouble("gstPercent", 0.0),
                        stockQty = o.optDouble("stockQty", 0.0),
                        minAlertLevel = o.optDouble("minAlertLevel", 5.0),
                        description = o.optString("description", ""),
                        photoBase64 = o.optString("photoBase64", "")
                    )
                )
            }
        }

        val orders = buildList {
            for (i in 0 until ordersArr.length()) {
                val o = ordersArr.getJSONObject(i)
                val itemsArr = o.optJSONArray("items") ?: JSONArray()
                val items = buildList {
                    for (j in 0 until itemsArr.length()) {
                        val itemObj = itemsArr.getJSONObject(j)
                        add(
                            OrderLineItem(
                                productId = itemObj.optString("productId", ""),
                                productName = itemObj.optString("productName", ""),
                                sku = itemObj.optString("sku", ""),
                                unit = itemObj.optString("unit", "Pcs"),
                                quantity = itemObj.optDouble("quantity", 1.0),
                                unitPrice = itemObj.optDouble("unitPrice", 0.0),
                                discountPercent = itemObj.optDouble("discountPercent", 0.0),
                                discountAmount = itemObj.optDouble("discountAmount", 0.0),
                                gstPercent = itemObj.optDouble("gstPercent", 0.0),
                                gstAmount = itemObj.optDouble("gstAmount", 0.0),
                                lineTotal = itemObj.optDouble("lineTotal", 0.0),
                                delivered = itemObj.optBoolean("delivered", false),
                                notStock = itemObj.optBoolean("notStock", false),
                                cancelled = itemObj.optBoolean("cancelled", false),
                                trashed = itemObj.optBoolean("trashed", false),
                                trashedQty = itemObj.optDouble("trashedQty", 0.0),
                                trashedAtMillis = itemObj.optLong("trashedAtMillis", 0L)
                            )
                        )
                    }
                }
                add(
                    Order(
                        id = o.optString("id", ""),
                        orderNumber = o.optString("orderNumber", ""),
                        documentType = o.optString("documentType", OrderDocumentType.ORDER.name),
                        partyId = o.optString("partyId", ""),
                        partyName = o.optString("partyName", ""),
                        partyMobile = o.optString("partyMobile", ""),
                        partyGstOrAddress = o.optString("partyGstOrAddress", ""),
                        orderLocation = o.optString("orderLocation", ""),
                        transportName = o.optString("transportName", ""),
                        orderDateMillis = o.optLong("orderDateMillis", System.currentTimeMillis()),
                        status = o.optString("status", OrderStatus.PENDING.name),
                        items = items,
                        subtotal = o.optDouble("subtotal", 0.0),
                        taxPercent = o.optDouble("taxPercent", 0.0),
                        taxAmount = o.optDouble("taxAmount", 0.0),
                        gstInclusive = false,
                        discountAmount = o.optDouble("discountAmount", 0.0),
                        grandTotal = o.optDouble("grandTotal", 0.0),
                        advancePaid = o.optDouble("advancePaid", 0.0),
                        notes = o.optString("notes", ""),
                        photoBase64 = o.optString("photoBase64", ""),
                        photoBase64List = buildList {
                            val arr = o.optJSONArray("photoBase64List")
                            if (arr != null) {
                                for (k in 0 until arr.length()) {
                                    val p = arr.optString(k, "")
                                    if (p.isNotBlank()) add(p)
                                }
                            }
                        },
                        firmId = o.optString("firmId", "")
                    )
                )
            }
        }

        val payments = buildList {
            for (i in 0 until paymentsArr.length()) {
                val o = paymentsArr.getJSONObject(i)
                add(
                    Payment(
                        id = o.optString("id", ""),
                        partyId = o.optString("partyId", ""),
                        partyName = o.optString("partyName", ""),
                        orderId = o.optString("orderId", ""),
                        orderNumber = o.optString("orderNumber", ""),
                        amount = o.optDouble("amount", 0.0),
                        paymentMode = o.optString("paymentMode", PaymentMode.UPI.name),
                        paymentDateMillis = o.optLong("paymentDateMillis", System.currentTimeMillis()),
                        referenceNote = o.optString("referenceNote", "")
                    )
                )
            }
        }

        BackupPayload(
            exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis()),
            parties = parties,
            products = products,
            orders = orders,
            payments = payments
        )
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
        } ?: error("Unable to open output stream for selected file.")
    }

    fun readTextFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("Unable to read selected backup file.")
    }

    data class SavedCsvResult(
        val uri: Uri,
        val fileName: String,
        val locationLabel: String
    )

    /**
     * Saves a CSV report directly to the device's Downloads/BD_Ent_Reports folder using
     * zero-permission MediaStore on Android 10+ (API 29+) and app-specific external Downloads
     * with FileProvider fallback on Android 9 and below.
     */
    fun saveCsvToDownloads(
        context: Context,
        fileName: String,
        content: String
    ): Result<SavedCsvResult> = runCatching {
        val safeName = if (fileName.endsWith(".csv", ignoreCase = true)) fileName else "$fileName.csv"
        val bytes = content.toByteArray(Charsets.UTF_8)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, "text/csv")
                put(
                    MediaStore.Downloads.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DOWNLOADS}/BD_Ent_Reports"
                )
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create CSV file in Downloads.")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: throw IllegalStateException("Unable to write CSV to Downloads.")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
            SavedCsvResult(
                uri = uri,
                fileName = safeName,
                locationLabel = "Downloads/BD_Ent_Reports/$safeName"
            )
        } else {
            val downloadsDir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir,
                "BD_Ent_Reports"
            ).apply { mkdirs() }
            val csvFile = File(downloadsDir, safeName)
            csvFile.writeBytes(bytes)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", csvFile)
            SavedCsvResult(
                uri = uri,
                fileName = safeName,
                locationLabel = "Downloads/BD_Ent_Reports/$safeName"
            )
        }
    }

    /**
     * Opens a saved CSV [Uri] in an installed spreadsheet / CSV viewer app.
     */
    fun openCsvUri(context: Context, uri: Uri): Result<Unit> = runCatching {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/csv")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(viewIntent, "Open CSV File").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivitySafely(chooser)
    }

    fun shareTextFile(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String,
        chooserTitle: String
    ): Result<Unit> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        file.writeText(content, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
            clipData = ClipData.newRawUri(fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivitySafely(chooser)
    }

    fun buildWhatsAppReminderMessage(summary: PartyLedgerSummary): String {
        val dueFormatted = BdEntFormatter.formatInr(summary.pendingDue)
        return buildString {
            append("Hello ${summary.party.name},\n\n")
            append("This is a friendly payment reminder from *BD Ent*.\n")
            append("Your current pending due balance is *$dueFormatted*.\n\n")
            append("Kindly arrange the payment at your earliest convenience via UPI, Bank Transfer, or Cash. ")
            append("Please ignore if already paid.\n\n")
            append("Thank you for your business!\n")
            append("— BD Ent")
        }
    }

    fun launchWhatsAppReminder(context: Context, summary: PartyLedgerSummary): Result<Unit> = runCatching {
        val message = buildWhatsAppReminderMessage(summary)
        val encoded = URLEncoder.encode(message, "UTF-8")
        val digitsOnly = summary.party.mobile.filter { it.isDigit() }
        val normalizedPhone = when {
            digitsOnly.length == 10 -> "91$digitsOnly"
            digitsOnly.length > 10 -> digitsOnly
            else -> ""
        }
        val url = if (normalizedPhone.isNotEmpty()) {
            "https://wa.me/$normalizedPhone?text=$encoded"
        } else {
            "https://wa.me/?text=$encoded"
        }
        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try {
            context.startActivity(viewIntent)
        } catch (_: Exception) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Send Payment Reminder"))
        }
    }

    data class DownloadedPdfResult(
        val uri: Uri,
        val fileName: String,
        val locationLabel: String
    )

    private fun invoicePdfMeta(order: Order): Pair<String, String> {
        val safeOrderNo = order.orderNumber.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "Order" }
        val filePrefix = when {
            order.isEstimate() -> "BD_Ent_Estimate"
            order.isPurchaseOrder() -> "BD_Ent_PI"
            order.isDeliveryNote() -> "BD_Ent_Delivery_Note"
            else -> "BD_Ent_Order"
        }
        val docLabel = when {
            order.isEstimate() -> "Sale Estimate"
            order.isPurchaseOrder() -> "PI"
            order.isDeliveryNote() -> "Delivery Note"
            else -> "Order"
        }
        return "${filePrefix}_$safeOrderNo.pdf" to docLabel
    }

    /**
     * Generates a crisp multi-page A4 PDF Order Invoice and saves it directly to the device's
     * Downloads/BD_Ent_Invoices folder (zero-permission MediaStore on Android 10+, app Downloads
     * directory with FileProvider fallback on Android 9 and below).
     */
    fun downloadInvoicePdf(
        context: Context,
        order: Order,
        company: CompanyDetails = CompanyDetailsStore.load(context)
    ): Result<DownloadedPdfResult> = runCatching {
        val (fileName, _) = invoicePdfMeta(order)
        val pdfDocument = buildInvoicePdfDocument(context, order, company)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/BD_Ent_Invoices"
                    )
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Unable to create PDF file in Downloads.")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        pdfDocument.writeTo(out)
                    } ?: throw IllegalStateException("Unable to write PDF to Downloads.")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
                DownloadedPdfResult(
                    uri = uri,
                    fileName = fileName,
                    locationLabel = "Downloads/BD_Ent_Invoices/$fileName"
                )
            } else {
                val downloadsDir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir,
                    "BD_Ent_Invoices"
                ).apply { mkdirs() }
                val pdfFile = File(downloadsDir, fileName)
                pdfFile.outputStream().use { out ->
                    pdfDocument.writeTo(out)
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
                DownloadedPdfResult(
                    uri = uri,
                    fileName = fileName,
                    locationLabel = "Downloads/BD_Ent_Invoices/$fileName"
                )
            }
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Generates a complete multi-page A4 Order Status & Split Dispatch History PDF
     * (Full Order summary, Item-wise Full / Dispatched / Remaining breakdown, and every
     * timestamped split/dispatch entry with Date & Time) and saves it to Downloads/BD_Ent_Invoices.
     */
    fun downloadOrderStatusPdf(
        context: Context,
        order: Order,
        summary: OrderSplitFamilySummary,
        company: CompanyDetails = CompanyDetailsStore.load(context)
    ): Result<DownloadedPdfResult> = runCatching {
        val safeRoot = summary.rootOrderNumber
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .ifBlank { order.orderNumber.replace(Regex("[^A-Za-z0-9_-]"), "_") }
            .ifBlank { "Order" }
        val fileName = "OrderStatus_${safeRoot}_${BdEntFormatter.fileTimestamp()}.pdf"
        val pdfDocument = buildOrderStatusPdfDocument(order, summary, company)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/BD_Ent_Invoices"
                    )
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Unable to create Order Status PDF in Downloads.")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        pdfDocument.writeTo(out)
                    } ?: throw IllegalStateException("Unable to write Order Status PDF to Downloads.")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
                DownloadedPdfResult(
                    uri = uri,
                    fileName = fileName,
                    locationLabel = "Downloads/BD_Ent_Invoices/$fileName"
                )
            } else {
                val downloadsDir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir,
                    "BD_Ent_Invoices"
                ).apply { mkdirs() }
                val pdfFile = File(downloadsDir, fileName)
                pdfFile.outputStream().use { out ->
                    pdfDocument.writeTo(out)
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
                DownloadedPdfResult(
                    uri = uri,
                    fileName = fileName,
                    locationLabel = "Downloads/BD_Ent_Invoices/$fileName"
                )
            }
        } finally {
            pdfDocument.close()
        }
    }

    private fun buildOrderStatusPdfDocument(
        order: Order,
        summary: OrderSplitFamilySummary,
        company: CompanyDetails
    ): PdfDocument {
        val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val brandColor = Color.parseColor("#1D4ED8")
        val darkInk = Color.parseColor("#0F172A")
        val mutedInk = Color.parseColor("#475569")
        val greenInk = Color.parseColor("#15803D")
        val amberInk = Color.parseColor("#B45309")
        val redInk = Color.parseColor("#DC2626")
        val purpleInk = Color.parseColor("#7C3AED")

        val headerBg = Paint().apply { color = brandColor }
        val cardBg = Paint().apply { color = Color.parseColor("#F8FAFC") }
        val tableHeaderBg = Paint().apply { color = Color.parseColor("#E8EFFA") }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 10.5f
        }
        val rightWhiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rightWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 9.5f
            textAlign = Paint.Align.RIGHT
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brandColor
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk
            textSize = 9.8f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk
            textSize = 9.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk
            textSize = 9f
        }
        val rightBody = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBold = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightMuted = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }

        var pageNum = 1
        var currentPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = currentPage.canvas

        fun drawFooter(c: Canvas, pNum: Int) {
            c.drawLine(36f, 798f, 559f, 798f, linePaint)
            c.drawText(
                "${company.companyName}  •  Order Status Report (${summary.rootOrderNumber})".take(80),
                36f,
                814f,
                mutedPaint
            )
            c.drawText("Page $pNum", 559f, 814f, rightMuted)
        }

        fun startNextPage(): Float {
            drawFooter(canvas, pageNum)
            pdfDocument.finishPage(currentPage)
            pageNum += 1
            currentPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = currentPage.canvas
            canvas.drawRect(0f, 0f, 595f, 50f, headerBg)
            val contTitle = Paint(titlePaint).apply { textSize = 14f }
            canvas.drawText(company.companyName.take(30), 36f, 30f, contTitle)
            canvas.drawText(
                "Order Status: ${summary.rootOrderNumber}  •  Page $pageNum",
                559f,
                30f,
                rightWhiteBold
            )
            return 72f
        }

        fun ensureSpace(currentY: Float, neededHeight: Float): Float {
            return if (currentY + neededHeight > 780f) startNextPage() else currentY
        }

        // Page 1 Header
        canvas.drawRect(0f, 0f, 595f, 86f, headerBg)
        canvas.drawText(company.companyName.take(30), 36f, 34f, titlePaint)
        canvas.drawText("ORDER STATUS & SPLIT DISPATCH REPORT", 36f, 54f, subtitlePaint)
        canvas.drawText("Generated: ${BdEntFormatter.formatFullDateTime(System.currentTimeMillis())}", 36f, 71f, subtitlePaint)

        canvas.drawText("Main Order: ${summary.rootOrderNumber}", 559f, 34f, rightWhiteBold)
        val mainOrderRef = summary.mainOrder ?: order
        canvas.drawText("Order Date: ${BdEntFormatter.formatFullDateTime(mainOrderRef.placedDateTimeMillis())}", 559f, 52f, rightWhite)
        canvas.drawText("Total Splits: ${summary.splitCount}", 559f, 69f, rightWhiteBold)

        var y = 104f

        // Party Details Box
        val partyLines = buildList {
            add("Party: ${order.partyName}")
            if (order.partyMobile.isNotBlank()) add("Mobile: ${order.partyMobile}")
            if (order.partyGstOrAddress.isNotBlank()) add("Address / Details: ${order.partyGstOrAddress}")
            val extras = listOfNotNull(
                order.orderLocation.takeIf { it.isNotBlank() }?.let { "Location: $it" },
                order.transportName.takeIf { it.isNotBlank() }?.let { "Transport: $it" }
            ).joinToString("   |   ")
            if (extras.isNotBlank()) add(extras)
        }
        val partyBoxHeight = 16f + (partyLines.size * 14f)
        canvas.drawRoundRect(RectF(36f, y, 559f, y + partyBoxHeight), 8f, 8f, cardBg)
        canvas.drawRoundRect(
            RectF(36f, y, 559f, y + partyBoxHeight),
            8f,
            8f,
            Paint(linePaint).apply { style = Paint.Style.STROKE }
        )
        var py = y + 18f
        partyLines.forEachIndexed { index, line ->
            canvas.drawText(line.take(92), 46f, py, if (index == 0) boldPaint else mutedPaint)
            py += 14f
        }
        y += partyBoxHeight + 14f

        // 3-Column KPI Strip: Full Order | Dispatched (Gaya) | Remaining (Baki)
        val kpiHeight = 46f
        val kpiGap = 8f
        val kpiWidth = (523f - (kpiGap * 2f)) / 3f
        val kpis = listOf(
            Triple("FULL ORDER", summary.totalOrderedQtyLabel.ifBlank { "0" }, darkInk),
            Triple("DISPATCHED (GAYA)", summary.totalDispatchedQtyLabel.ifBlank { "0" }, greenInk),
            Triple(
                "REMAINING (BAKI)",
                if (summary.hasRemaining) summary.remainingQtyLabel else "0 (Done)",
                if (summary.hasRemaining) redInk else greenInk
            )
        )
        kpis.forEachIndexed { idx, (label, value, valueColor) ->
            val left = 36f + idx * (kpiWidth + kpiGap)
            val rect = RectF(left, y, left + kpiWidth, y + kpiHeight)
            canvas.drawRoundRect(rect, 8f, 8f, cardBg)
            canvas.drawRoundRect(rect, 8f, 8f, Paint(linePaint).apply { style = Paint.Style.STROKE })
            canvas.drawText(label, left + 10f, y + 16f, mutedPaint)
            val valPaint = Paint(boldPaint).apply {
                color = valueColor
                textSize = 11.5f
            }
            canvas.drawText(value.take(26), left + 10f, y + 34f, valPaint)
        }
        y += kpiHeight + 12f

        if (summary.hasCancelled) {
            y = ensureSpace(y, 34f)
            val cancelRect = RectF(36f, y, 559f, y + 26f)
            canvas.drawRoundRect(
                cancelRect,
                6f,
                6f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") }
            )
            canvas.drawText(
                "CANCELLED ITEMS (${summary.cancelledItemCount}): ${summary.cancelledQtyLabel}",
                46f,
                y + 17f,
                Paint(boldPaint).apply { color = redInk }
            )
            y += 34f
        } else {
            y += 6f
        }

        // Section 1: Item-Wise Full Order Summary
        if (summary.productSummaries.isNotEmpty()) {
            y = ensureSpace(y, 50f)
            canvas.drawText("1. ITEM-WISE FULL ORDER SUMMARY", 36f, y, sectionPaint)
            y += 10f
            canvas.drawRect(36f, y, 559f, y + 20f, tableHeaderBg)
            canvas.drawText("#", 42f, y + 13f, boldPaint)
            canvas.drawText("Item Name", 62f, y + 13f, boldPaint)
            canvas.drawText("Full Order", 355f, y + 13f, rightBold)
            canvas.drawText("Gaya (Sent)", 455f, y + 13f, rightBold)
            canvas.drawText("Baki (Rem)", 552f, y + 13f, rightBold)
            y += 22f

            summary.productSummaries.forEachIndexed { idx, prod ->
                y = ensureSpace(y, if (prod.cancelledQty > 0.0001) 32f else 20f)
                val fullLbl = "${BdEntFormatter.formatQty(prod.fullOrderQty)} ${prod.unit}"
                val sentLbl = "${BdEntFormatter.formatQty(prod.sentQty)} ${prod.unit}"
                val remLbl = if (prod.remainingQty > 0.0001) {
                    "${BdEntFormatter.formatQty(prod.remainingQty)} ${prod.unit}"
                } else {
                    "0 (Done)"
                }
                canvas.drawText("${idx + 1}", 42f, y + 12f, mutedPaint)
                canvas.drawText(prod.productName.take(44), 62f, y + 12f, boldPaint)
                canvas.drawText(fullLbl, 355f, y + 12f, rightBold)
                canvas.drawText(sentLbl, 455f, y + 12f, Paint(rightBold).apply { color = greenInk })
                canvas.drawText(
                    remLbl,
                    552f,
                    y + 12f,
                    Paint(rightBold).apply { color = if (prod.remainingQty > 0.0001) redInk else greenInk }
                )
                y += 18f
                if (prod.cancelledQty > 0.0001) {
                    canvas.drawText(
                        "Cancelled: ${BdEntFormatter.formatQty(prod.cancelledQty)} ${prod.unit}",
                        62f,
                        y + 10f,
                        Paint(mutedPaint).apply { color = redInk }
                    )
                    y += 14f
                }
                canvas.drawLine(36f, y, 559f, y, Paint(linePaint).apply { color = Color.parseColor("#E2E8F0") })
            }
            y += 16f
        }

        // Section 2: Complete Split & Dispatch Entries (Date & Time Wise)
        y = ensureSpace(y, 44f)
        canvas.drawText("2. FULL SPLIT & DISPATCH HISTORY (DATE & TIME)", 36f, y, sectionPaint)
        y += 12f

        if (summary.statusEntries.isEmpty()) {
            canvas.drawText("No split or dispatch entries recorded yet.", 36f, y + 12f, mutedPaint)
        } else {
            summary.statusEntries.forEach { entry ->
                val neededH = 44f + (entry.items.size * 15f)
                y = ensureSpace(y, minOf(neededH, 110f))
                val entryColor = if (entry.isTrashed) {
                    Color.parseColor("#BE123C")
                } else {
                    when (entry.status) {
                        OrderStatus.DELIVERED -> greenInk
                        OrderStatus.DISPATCHED -> amberInk
                        OrderStatus.NOT_STOCK -> purpleInk
                        OrderStatus.CANCELLED -> Color.parseColor("#475569")
                        OrderStatus.PENDING -> redInk
                    }
                }
                val statusLabel = if (entry.isTrashed) {
                    "REMAINING ITEM TRASH"
                } else {
                    when (entry.status) {
                        OrderStatus.DELIVERED -> "DELIVERED"
                        OrderStatus.DISPATCHED -> "DISPATCHED"
                        OrderStatus.NOT_STOCK -> "NOT STOCK"
                        OrderStatus.CANCELLED -> "CANCELLED"
                        OrderStatus.PENDING -> "PENDING"
                    }
                }

                // Entry Header Strip
                val headerRect = RectF(36f, y, 559f, y + 24f)
                canvas.drawRoundRect(headerRect, 6f, 6f, tableHeaderBg)
                val headLeft = if (entry.isTrashed) {
                    "#${entry.entryIndex}  •  Remaining Item Trash (${entry.orderNumber})"
                } else {
                    "#${entry.entryIndex}  •  ${entry.splitTag} (${entry.orderNumber})"
                }
                canvas.drawText(headLeft.take(54), 44f, y + 15f, boldPaint)
                canvas.drawText(statusLabel, 551f, y + 15f, Paint(rightBold).apply { color = entryColor })
                y += 28f

                // Date & Time + Qty Summary Row
                val qtyPrefix = when {
                    entry.isTrashed -> "Trashed"
                    entry.isCancelled -> "Cancelled"
                    entry.isDispatchedOrDelivered -> "Gaya (Sent)"
                    else -> "Baki (Remaining)"
                }
                canvas.drawText("Date & Time: ${entry.dateTimeLabel}", 44f, y + 10f, boldPaint)
                canvas.drawText(
                    "$qtyPrefix: ${entry.qtySummary}  •  ${BdEntFormatter.formatInr(entry.amount)}",
                    551f,
                    y + 10f,
                    Paint(rightBold).apply { color = entryColor }
                )
                y += 18f

                // All items in this entry
                entry.items.forEach { item ->
                    y = ensureSpace(y, 16f)
                    val qtyText = "${BdEntFormatter.formatQty(item.quantity)} ${item.unit}"
                    canvas.drawText("•  ${item.productName.take(56)}", 52f, y + 10f, bodyPaint)
                    canvas.drawText(qtyText, 465f, y + 10f, rightBold)
                    canvas.drawText(BdEntFormatter.formatInr(item.lineTotal), 551f, y + 10f, rightBody)
                    y += 15f
                }

                y += 6f
                canvas.drawLine(36f, y, 559f, y, linePaint)
                y += 10f
            }
        }

        // Section 3: Separate Split Deliveries, Delivery Boy Entry, Return Items & Outside Bilty/Bus Details
        val familyOrdersForDelivery = buildList {
            summary.mainOrder?.let { add(it) }
            addAll(summary.splitOrders)
            if (isEmpty()) add(order)
        }.distinctBy { it.id }
            .filter {
                !it.isCancelled() && (
                    it.isDeliveredOrderRecord() ||
                        it.hasDeliveredPortion() ||
                        it.deliveryProof() != null ||
                        it.hasReturnedItems() ||
                        it.isFinalDeliveryDone()
                    )
            }

        if (familyOrdersForDelivery.isNotEmpty()) {
            y = ensureSpace(y, 54f)
            canvas.drawText(
                if (summary.hasSplits || familyOrdersForDelivery.size > 1) {
                    "3. SPLIT DELIVERIES (${familyOrdersForDelivery.size}) & RETURN RECORD"
                } else {
                    "3. DELIVERY BOY ENTRY & RETURN RECORD"
                },
                36f,
                y,
                sectionPaint
            )
            y += 12f
            familyOrdersForDelivery.forEach { delOrd ->
                val proof = delOrd.deliveryProof()
                val retItems = delOrd.returnedItemsWithIndex()
                val delivPreview = delOrd.deliveredPortionItemsPreview()
                val splitTag = delOrd.splitPartNumber()?.let { "Split #$it" }
                    ?: if (summary.hasSplits || familyOrdersForDelivery.size > 1) "Main Order" else ""
                y = ensureSpace(y, 64f)

                val headRect = RectF(36f, y, 559f, y + 22f)
                canvas.drawRoundRect(headRect, 6f, 6f, tableHeaderBg)
                val boyLabel = delOrd.deliveryBoyName.ifBlank { delOrd.deliveryBoyId.ifBlank { "Direct Delivered" } }
                val headPrefix = if (splitTag.isNotBlank()) "[$splitTag] ${delOrd.orderNumber}" else delOrd.orderNumber
                canvas.drawText(
                    "$headPrefix  •  $boyLabel".take(58),
                    44f,
                    y + 14f,
                    boldPaint
                )
                val modeLabel = proof?.proofType?.labelEn ?: "DELIVERED"
                canvas.drawText(modeLabel, 551f, y + 14f, Paint(rightBold).apply { color = greenInk })
                y += 27f
                if (delivPreview.isNotEmpty()) {
                    y = ensureSpace(y, 16f)
                    canvas.drawText(
                        "Delivered Items: ${delivPreview.joinToString(", ")}".take(92),
                        44f,
                        y + 10f,
                        Paint(bodyPaint).apply { color = greenInk }
                    )
                    y += 15f
                }

                if (proof != null) {
                    if (proof.location.isNotBlank()) {
                        y = ensureSpace(y, 16f)
                        canvas.drawText("Location: ${proof.location}".take(90), 44f, y + 10f, bodyPaint)
                        y += 15f
                    }
                    if (proof.completedAtMillis > 0L) {
                        y = ensureSpace(y, 16f)
                        canvas.drawText(
                            "Completed: ${BdEntFormatter.formatFullDateTime(proof.completedAtMillis)}",
                            44f,
                            y + 10f,
                            mutedPaint
                        )
                        y += 15f
                    }
                    if (proof.hasOutsideTransportDetails()) {
                        y = ensureSpace(y, 32f)
                        when (proof.resolvedOutsideMode()) {
                            OutsideTransportMode.BILTY -> {
                                canvas.drawText(
                                    "Bilty No: ${proof.biltyNumber}   |   Location: ${proof.biltyLocation}".take(92),
                                    44f,
                                    y + 10f,
                                    boldPaint
                                )
                                y += 15f
                            }
                            OutsideTransportMode.BUS -> {
                                canvas.drawText(
                                    "Bus No: ${proof.busNumber}   |   Driver: ${proof.busDriverPhone}".take(92),
                                    44f,
                                    y + 10f,
                                    boldPaint
                                )
                                y += 15f
                                if (proof.busLocation.isNotBlank()) {
                                    canvas.drawText("Bus Location: ${proof.busLocation}".take(92), 44f, y + 10f, bodyPaint)
                                    y += 15f
                                }
                            }
                            null -> Unit
                        }
                    }
                    if (proof.note.isNotBlank()) {
                        y = ensureSpace(y, 16f)
                        canvas.drawText("Receiver / Note: ${proof.note}".take(92), 44f, y + 10f, mutedPaint)
                        y += 15f
                    }
                    if (proof.editedByName.isNotBlank()) {
                        y = ensureSpace(y, 16f)
                        canvas.drawText(
                            "Edited by Admin: ${proof.editedByName}".take(92),
                            44f,
                            y + 10f,
                            Paint(mutedPaint).apply { color = brandColor }
                        )
                        y += 15f
                    }
                }

                if (retItems.isNotEmpty()) {
                    y = ensureSpace(y, 18f)
                    canvas.drawText(
                        "Returned Items (${retItems.size}):",
                        44f,
                        y + 10f,
                        Paint(boldPaint).apply { color = redInk }
                    )
                    y += 15f
                    retItems.forEach { (_, item) ->
                        y = ensureSpace(y, 26f)
                        val rQty = delOrd.itemReturnedQty(item)
                        canvas.drawText(
                            "• ${item.productName} — Ret: ${BdEntFormatter.formatQty(rQty)}/${BdEntFormatter.formatQty(item.quantity)} ${item.unit}".take(90),
                            52f,
                            y + 10f,
                            bodyPaint
                        )
                        y += 14f
                        if (item.returnReason.isNotBlank()) {
                            canvas.drawText("   Note: ${item.returnReason}".take(90), 52f, y + 10f, mutedPaint)
                            y += 14f
                        }
                    }
                }

                if (proof?.hasExtraReturnItems() == true) {
                    y = ensureSpace(y, 24f)
                    canvas.drawText(
                        "Extra Return Item: ${proof.extraReturnItems}".take(92),
                        44f,
                        y + 10f,
                        Paint(boldPaint).apply { color = redInk }
                    )
                    y += 16f
                }

                y += 4f
                canvas.drawLine(36f, y, 559f, y, linePaint)
                y += 10f
            }
        }

        drawFooter(canvas, pageNum)
        pdfDocument.finishPage(currentPage)
        return pdfDocument
    }

    /**
     * Opens a saved PDF [Uri] in an installed PDF viewer app.
     */
    fun openPdfUri(context: Context, uri: Uri): Result<Unit> = runCatching {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(viewIntent, "Open Invoice PDF").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivitySafely(chooser)
    }

    /**
     * Generates a crisp multi-page A4 PDF Invoice/Order Slip for B D ENTERPRISES with logo & company details,
     * and shares it via FileProvider.
     */
    fun generateAndShareInvoicePdf(
        context: Context,
        order: Order,
        company: CompanyDetails = CompanyDetailsStore.load(context)
    ): Result<Unit> = runCatching {
        val (fileName, docLabel) = invoicePdfMeta(order)
        val pdfDocument = buildInvoicePdfDocument(context, order, company)
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val pdfFile = File(exportDir, fileName)
        try {
            pdfFile.outputStream().use { out ->
                pdfDocument.writeTo(out)
            }
        } finally {
            pdfDocument.close()
        }

        sharePdfFile(
            context = context,
            pdfFile = pdfFile,
            subject = "${company.companyName} $docLabel ${order.orderNumber}",
            chooserTitle = "Share $docLabel PDF"
        ).getOrThrow()
    }

    private fun buildInvoicePdfDocument(
        context: Context,
        order: Order,
        company: CompanyDetails
    ): PdfDocument {
        if (order.isEstimate() || order.isPurchaseOrder()) {
            return EstimatePiPdfGenerator.buildDocument(context, order, company)
        }
        val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val isEst = order.isEstimate()
        val isPurchase = order.isPurchaseOrder()
        val isDeliveryNote = order.isDeliveryNote()
        val brandBlue = Color.parseColor(
            when {
                isEst -> "#2563EB"
                isPurchase -> "#7C3AED"
                isDeliveryNote -> "#0F766E"
                else -> "#0F3D91"
            }
        )
        val slateDark = Color.parseColor("#0F172A")
        val slateMuted = Color.parseColor("#475569")
        val borderLight = Color.parseColor("#CBD5E1")
        val rowTint = Color.parseColor("#F4F7FB")

        val fillPaint = Paint().apply { style = Paint.Style.FILL; color = brandBlue }
        val logoBitmap = CompanyDetailsStore.loadLogoBitmap(context, targetSizePx = 160, firm = company.resolvedFirm())
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 10.5f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brandBlue
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 10.5f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMuted
            textSize = 9.5f
        }
        val linePaint = Paint().apply {
            color = borderLight
            strokeWidth = 1f
        }
        val tableHeaderBg = Paint().apply { color = rowTint }
        val rightBold = Paint(boldBodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBody = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightMuted = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }

        val footerText = buildString {
            append(company.companyName)
            if (company.contactNumber.isNotBlank()) append("  •  ${company.contactNumber}")
            if (company.email.isNotBlank()) append("  •  ${company.email}")
        }

        fun drawFooter(canvas: Canvas, pageNum: Int) {
            canvas.drawLine(36f, 798f, 559f, 798f, linePaint)
            canvas.drawText(footerText.take(86), 36f, 814f, mutedPaint)
            canvas.drawText("Page $pageNum", 559f, 814f, rightMuted)
        }

        fun drawTableHeader(canvas: Canvas, startY: Float): Float {
            var y = startY
            canvas.drawRect(36f, y - 13f, 559f, y + 9f, tableHeaderBg)
            canvas.drawText("#", 42f, y + 2f, boldBodyPaint)
            canvas.drawText("Item", 62f, y + 2f, boldBodyPaint)
            canvas.drawText("Qty", 295f, y + 2f, boldBodyPaint)
            canvas.drawText("Rate", 415f, y + 2f, rightBold)
            canvas.drawText("GST %", 468f, y + 2f, rightBold)
            canvas.drawText("Amount", 553f, y + 2f, rightBold)
            y += 14f
            canvas.drawLine(36f, y, 559f, y, linePaint)
            return y
        }

        fun drawContinuationHeader(canvas: Canvas, pageNum: Int): Float {
            canvas.drawRect(0f, 0f, 595f, 54f, fillPaint)
            val compactTitle = Paint(titlePaint).apply { textSize = 15f }
            canvas.drawText(company.companyName.take(32), 36f, 32f, compactTitle)
            val rightCont = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 10.5f
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("${order.orderNumber}  •  Page $pageNum (Continued)", 559f, 32f, rightCont)
            return 76f
        }

        // Start Page 1
        var pageNum = 1
        var currentPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = currentPage.canvas

        // Top Brand Header
        canvas.drawRect(0f, 0f, 595f, 102f, fillPaint)
        var textStartX = 36f
        if (logoBitmap != null) {
            val whiteFramePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawRoundRect(RectF(32f, 18f, 96f, 82f), 8f, 8f, whiteFramePaint)
            canvas.drawBitmap(logoBitmap, null, RectF(35f, 21f, 93f, 79f), Paint(Paint.FILTER_BITMAP_FLAG))
            textStartX = 108f
        }

        canvas.drawText(company.companyName.take(28), textStartX, 42f, titlePaint)
        canvas.drawText(
            when {
                isEst -> "SALE ESTIMATE / QUOTATION"
                isPurchase -> "PROFORMA INVOICE (PI)"
                isDeliveryNote -> "DELIVERY NOTE / CHALLAN"
                else -> "SALE ORDER / ORDER SLIP"
            },
            textStartX,
            60f,
            subtitlePaint
        )
        if (company.contactNumber.isNotBlank() || company.email.isNotBlank()) {
            val contactLine = listOfNotNull(
                company.contactNumber.takeIf { it.isNotBlank() },
                company.email.takeIf { it.isNotBlank() }
            ).joinToString("  •  ")
            canvas.drawText(contactLine.take(48), textStartX, 78f, subtitlePaint)
        }

        val firmShortCode = order.resolvedFirm(context).shortCode
        val rightHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11.5f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(
            "[$firmShortCode] ${when {
                isEst -> "Estimate #"
                isPurchase -> "PI #"
                isDeliveryNote -> "DN #"
                else -> "Order #"
            }}: ${order.orderNumber}",
            559f,
            40f,
            rightHeaderPaint
        )
        rightHeaderPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        canvas.drawText("Date: ${BdEntFormatter.formatFullDateTime(order.placedDateTimeMillis())}", 559f, 58f, rightHeaderPaint)
        canvas.drawText(
            if (isEst) "Type: SALE ESTIMATE" else "Status: ${order.resolvedStatus().label.uppercase(Locale.ENGLISH)}",
            559f,
            76f,
            rightHeaderPaint
        )

        // Company Office / Godown / MSME Letterhead Strip
        var y = 118f
        val companyLines = buildList {
            if (company.officeAddress.isNotBlank()) add("Office: ${company.officeAddress}")
            if (company.godownAddress.isNotBlank()) add("Godown: ${company.godownAddress}")
            val regParts = listOfNotNull(
                company.msmeNumber.takeIf { it.isNotBlank() }?.let { "MSME Reg. No.: $it" },
                company.gstNumber.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" }
            )
            if (regParts.isNotEmpty()) add(regParts.joinToString("   |   "))
        }
        if (companyLines.isNotEmpty()) {
            val stripTop = y - 11f
            val stripBottom = y + (companyLines.size * 13f) + 2f
            canvas.drawRect(36f, stripTop, 559f, stripBottom, Paint().apply { color = rowTint })
            companyLines.forEach { line ->
                canvas.drawText(line.take(96), 44f, y + 2f, mutedPaint)
                y += 13f
            }
            y += 14f
        }

        canvas.drawText(
            when {
                isEst -> "ESTIMATE FOR"
                isPurchase -> "SUPPLIER / VENDOR"
                isDeliveryNote -> "DELIVER TO"
                else -> "BILL TO"
            },
            36f,
            y,
            sectionPaint
        )
        y += 16f
        canvas.drawText(order.partyName, 36f, y, boldBodyPaint)
        y += 14f
        if (order.partyMobile.isNotBlank()) {
            canvas.drawText("Mobile: ${order.partyMobile}", 36f, y, mutedPaint)
            y += 13f
        }
        val extractedPartyGst = order.extractedPartyGst()
        val partyGstLine = if (extractedPartyGst.isNotEmpty()) {
            "GSTIN: $extractedPartyGst"
        } else {
            "GST: GST Not Available"
        }
        canvas.drawText(partyGstLine, 36f, y, boldBodyPaint)
        y += 13f
        if (order.partyGstOrAddress.isNotBlank()) {
            canvas.drawText("Address: ${order.partyGstOrAddress.take(78)}", 36f, y, mutedPaint)
            y += 13f
        }
        if (order.orderLocation.isNotBlank()) {
            canvas.drawText("Location: ${order.orderLocation.take(78)}", 36f, y, mutedPaint)
            y += 13f
        }
        if (order.transportName.isNotBlank()) {
            canvas.drawText("Transport: ${order.transportName.take(78)}", 36f, y, mutedPaint)
            y += 13f
        }

        y += 10f
        y = drawTableHeader(canvas, y)

        val maxContentY = 776f
        val descPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 8.6f
        }
        val discountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#15803D")
            textSize = 8.8f
        }
        fun wrapItemDesc(text: String, maxCharsPerLine: Int = 44, maxLines: Int = 3): List<String> {
            val cleaned = text.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
            if (cleaned.isEmpty()) return emptyList()
            val lines = mutableListOf<String>()
            var remaining = cleaned
            while (remaining.isNotEmpty() && lines.size < maxLines) {
                if (remaining.length <= maxCharsPerLine || lines.size == maxLines - 1) {
                    val piece = if (remaining.length > maxCharsPerLine) {
                        remaining.take(maxCharsPerLine - 1).trimEnd() + "…"
                    } else {
                        remaining
                    }
                    lines.add(piece)
                    break
                }
                val splitAt = remaining.lastIndexOf(' ', maxCharsPerLine).let { if (it > 8) it else maxCharsPerLine }
                lines.add(remaining.substring(0, splitAt).trimEnd())
                remaining = remaining.substring(splitAt).trimStart()
            }
            return lines
        }
        order.items.forEachIndexed { idx, item ->
            val hasDisc = item.hasDiscount()
            val isPartial = order.isItemPartiallyDelivered(item)
            val descLines = wrapItemDesc(item.description)
            val rowNeeded = 24f + (descLines.size * 10.5f) + (if (isPartial) 11f else 0f) + (if (hasDisc) 11f else 0f)
            if (y + rowNeeded > maxContentY) {
                drawFooter(canvas, pageNum)
                pdfDocument.finishPage(currentPage)
                pageNum += 1
                currentPage = pdfDocument.startPage(
                    PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                )
                canvas = currentPage.canvas
                y = drawContinuationHeader(canvas, pageNum)
                y = drawTableHeader(canvas, y)
            }
            y += 16f
            val itemGstPct = order.effectiveItemGstPercent(item)
            val gstLabel = if (itemGstPct > 0.0) "${BdEntFormatter.formatQty(itemGstPct)}%" else "0%"
            canvas.drawText("${idx + 1}", 42f, y, bodyPaint)
            canvas.drawText(item.productName.take(34), 62f, y, bodyPaint)
            canvas.drawText("${BdEntFormatter.formatQty(item.quantity)} ${item.unit}".take(12), 295f, y, bodyPaint)
            canvas.drawText(BdEntFormatter.formatInr(item.unitPrice), 415f, y, rightBody)
            canvas.drawText(gstLabel, 468f, y, rightBody)
            canvas.drawText(BdEntFormatter.formatInr(item.lineTotal), 553f, y, rightBody)
            descLines.forEach { dLine ->
                y += 10.5f
                canvas.drawText(dLine, 62f, y, descPaint)
            }
            if (isPartial) {
                y += 11f
                val sent = BdEntFormatter.formatQty(order.itemDeliveredQty(item))
                val pend = BdEntFormatter.formatQty(order.itemPendingQty(item))
                canvas.drawText("Sent: $sent ${item.unit}  |  Pending: $pend ${item.unit}", 62f, y, descPaint)
            }
            if (hasDisc) {
                y += 11f
                val discPct = item.resolvedDiscountPercent()
                val discAmt = item.resolvedDiscountAmount()
                val discText = if (discPct > 0.0) {
                    "Disc: ${BdEntFormatter.formatQty(discPct)}% (-${BdEntFormatter.formatInr(discAmt)})"
                } else {
                    "Disc: -${BdEntFormatter.formatInr(discAmt)}"
                }
                canvas.drawText(discText, 62f, y, discountPaint)
            }
            y += 7f
            canvas.drawLine(36f, y, 559f, y, linePaint)
        }

        val gstSlabs = order.gstSlabBreakdown()
        val showBankAndSignatory = isEst || isPurchase
        val hasItemDiscounts = order.hasItemWiseDiscount()
        val extraSlabHeight = maxOf(0, gstSlabs.size - 1) * 32f
        val summaryHeightNeeded = 152f + extraSlabHeight +
            (if (hasItemDiscounts) 34f else 0f) +
            (if (order.notes.isNotBlank()) 28f else 0f) +
            (if (isDeliveryNote) 64f else 0f) +
            (if (showBankAndSignatory) 140f else 0f)
        if (y + summaryHeightNeeded > maxContentY) {
            drawFooter(canvas, pageNum)
            pdfDocument.finishPage(currentPage)
            pageNum += 1
            currentPage = pdfDocument.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            )
            canvas = currentPage.canvas
            y = drawContinuationHeader(canvas, pageNum)
        }

        y += 20f
        fun drawTotalRow(label: String, value: String, bold: Boolean = false) {
            val lp = if (bold) boldBodyPaint else mutedPaint
            val vp = if (bold) rightBold else rightBody
            canvas.drawText(label, 342f, y, lp)
            canvas.drawText(value, 553f, y, vp)
            y += 16f
        }

        if (hasItemDiscounts) {
            drawTotalRow("Gross Amount", BdEntFormatter.formatInr(order.grossSubtotal()))
            drawTotalRow("Item Discounts", "-${BdEntFormatter.formatInr(order.totalItemDiscountAmount())}")
        }
        drawTotalRow("Items Subtotal", BdEntFormatter.formatInr(order.subtotal))
        if (order.discountAmount > 0.0) {
            drawTotalRow(if (hasItemDiscounts) "Extra Discount" else "Discount", "-${BdEntFormatter.formatInr(order.discountAmount)}")
        }
        val pdfTaxable = order.taxableAmount()
        drawTotalRow("Taxable Value", BdEntFormatter.formatInr(pdfTaxable))
        if (gstSlabs.isEmpty()) {
            val pdfCgst = order.taxAmount / 2.0
            val pdfSgst = order.taxAmount - pdfCgst
            val pdfHalfGstStr = BdEntFormatter.formatQty(order.taxPercent / 2.0)
            drawTotalRow("CGST ($pdfHalfGstStr%)", "+${BdEntFormatter.formatInr(pdfCgst)}")
            drawTotalRow("SGST ($pdfHalfGstStr%)", "+${BdEntFormatter.formatInr(pdfSgst)}")
        } else {
            gstSlabs.forEach { (slabRate, slabTaxAmt) ->
                val slabHalfStr = BdEntFormatter.formatQty(slabRate / 2.0)
                val slabCgst = slabTaxAmt / 2.0
                val slabSgst = slabTaxAmt - slabCgst
                drawTotalRow("CGST ($slabHalfStr%)", "+${BdEntFormatter.formatInr(slabCgst)}")
                drawTotalRow("SGST ($slabHalfStr%)", "+${BdEntFormatter.formatInr(slabSgst)}")
            }
        }
        val pdfFreight = order.freightExtraAmount()
        if (pdfFreight > 0.004) {
            drawTotalRow("Freight / Extra", "+${BdEntFormatter.formatInr(pdfFreight)}")
        }
        canvas.drawLine(342f, y - 9f, 559f, y - 9f, linePaint)
        val totalBaseLabel = when {
            isEst -> "Net GST Estimate Total"
            isPurchase -> "Net GST PI Total"
            isDeliveryNote -> "Net GST Delivery Total"
            else -> "Net GST Order Total"
        }
        drawTotalRow(
            totalBaseLabel,
            BdEntFormatter.formatInr(order.grandTotal),
            bold = true
        )
        if (!isEst) {
            drawTotalRow("Advance Paid", BdEntFormatter.formatInr(order.advancePaid))
            drawTotalRow("Balance Due", BdEntFormatter.formatInr(order.balanceAfterAdvance()), bold = true)
        }

        val pdfCleanNotes = order.cleanDisplayNotes()
        if (pdfCleanNotes.isNotBlank()) {
            y += 12f
            canvas.drawText("Notes: ${pdfCleanNotes.take(85)}", 36f, y, mutedPaint)
        }

        if (showBankAndSignatory) {
            val boxTop = minOf(maxOf(y + 18f, 650f), 662f)
            val boxBottom = boxTop + 114f
            val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.parseColor("#F8FAFC")
            }
            val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                color = borderLight
            }
            canvas.drawRoundRect(RectF(36f, boxTop, 559f, boxBottom), 8f, 8f, boxFill)
            canvas.drawRoundRect(RectF(36f, boxTop, 559f, boxBottom), 8f, 8f, boxBorder)

            val sectionHeaderPaint = Paint(boldBodyPaint).apply {
                color = brandBlue
                textSize = 10f
            }
            val bankValuePaint = Paint(bodyPaint).apply {
                color = slateDark
                textSize = 9.5f
            }
            val bankBoldPaint = Paint(boldBodyPaint).apply {
                color = slateDark
                textSize = 9.5f
            }

            // Left column: Bank Details
            var bankY = boxTop + 18f
            canvas.drawText("BANK DETAILS", 46f, bankY, sectionHeaderPaint)
            bankY += 15f
            if (company.bankAccountName.isNotBlank()) {
                canvas.drawText("A/C Name: ${company.bankAccountName.take(36)}", 46f, bankY, bankBoldPaint)
                bankY += 14f
            }
            if (company.bankName.isNotBlank()) {
                canvas.drawText("Bank: ${company.bankName.take(38)}", 46f, bankY, bankValuePaint)
                bankY += 14f
            }
            if (company.bankAccountNumber.isNotBlank()) {
                canvas.drawText("A/C No.: ${company.bankAccountNumber.take(32)}", 46f, bankY, bankBoldPaint)
                bankY += 14f
            }
            if (company.bankIfsc.isNotBlank()) {
                canvas.drawText("IFSC: ${company.bankIfsc.take(24)}", 46f, bankY, bankValuePaint)
                bankY += 14f
            }
            if (company.bankBranch.isNotBlank()) {
                canvas.drawText("Branch: ${company.bankBranch.take(36)}", 46f, bankY, bankValuePaint)
            }

            // Center column: Scan to Pay QR Code
            val qrBitmap = CompanyDetailsStore.loadPaymentQrBitmap(context, targetSizePx = 220)
            if (qrBitmap != null) {
                val qrBoxLeft = 292f
                val qrBoxTop = boxTop + 10f
                val qrSize = 84f
                val whiteBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                canvas.drawRoundRect(
                    RectF(qrBoxLeft - 3f, qrBoxTop - 3f, qrBoxLeft + qrSize + 3f, qrBoxTop + qrSize + 3f),
                    6f,
                    6f,
                    whiteBg
                )
                canvas.drawBitmap(
                    qrBitmap,
                    null,
                    RectF(qrBoxLeft, qrBoxTop, qrBoxLeft + qrSize, qrBoxTop + qrSize),
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
                val qrCaptionPaint = Paint(mutedPaint).apply {
                    textAlign = Paint.Align.CENTER
                    textSize = 8.5f
                }
                canvas.drawText("Scan to Pay", qrBoxLeft + qrSize / 2f, qrBoxTop + qrSize + 13f, qrCaptionPaint)
                qrBitmap.recycle()
            }

            // Right column: For B D ENTERPRISES & Authorised Signatory
            val rightSignPaint = Paint(boldBodyPaint).apply {
                textAlign = Paint.Align.RIGHT
                textSize = 10f
                color = slateDark
            }
            val rightSubSignPaint = Paint(mutedPaint).apply {
                textAlign = Paint.Align.RIGHT
                textSize = 9.5f
            }
            canvas.drawText("For ${company.companyName.take(24)}", 549f, boxTop + 20f, rightSignPaint)
            val sigLineY = boxBottom - 26f
            canvas.drawLine(402f, sigLineY, 549f, sigLineY, linePaint)
            canvas.drawText("Authorised Signatory", 549f, sigLineY + 14f, rightSubSignPaint)
        } else if (isDeliveryNote) {
            val sigY = minOf(maxOf(y + 42f, 740f), 768f)
            canvas.drawLine(36f, sigY, 210f, sigY, linePaint)
            canvas.drawText("Receiver's Signature & Name", 36f, sigY + 13f, mutedPaint)
            canvas.drawLine(385f, sigY, 559f, sigY, linePaint)
            canvas.drawText("Authorized Signatory", 385f, sigY + 13f, mutedPaint)
        }

        drawFooter(canvas, pageNum)
        pdfDocument.finishPage(currentPage)
        return pdfDocument
    }

    // Hold strong reference to active print WebView until print dialog takes over
    @Volatile
    private var activePrintWebView: WebView? = null

    /**
     * Triggers Android's native Print / Save as PDF dialog using a styled HTML invoice slip
     * complete with the B D ENTERPRISES logo, item-wise GST %, and full company details.
     */
    fun printInvoiceHtml(
        context: Context,
        order: Order,
        company: CompanyDetails = CompanyDetailsStore.load(context)
    ) {
        if (order.isEstimate() || order.isPurchaseOrder()) {
            EstimatePiPdfGenerator.printDocument(context, order, company)
            return
        }
        val webView = WebView(context)
        activePrintWebView = webView
        val rowsHtml = order.items.mapIndexed { idx, item ->
            val itemGstPct = order.effectiveItemGstPercent(item)
            val gstCell = if (itemGstPct > 0.0) "${BdEntFormatter.formatQty(itemGstPct)}%" else "0%"
            val descHtml = if (item.description.isNotBlank()) {
                "<div style='color:#475569;font-size:11px;margin-top:2px;'>${escapeHtml(item.description)}</div>"
            } else {
                ""
            }
            val discHtml = if (item.hasDiscount()) {
                val pct = item.resolvedDiscountPercent()
                val amt = item.resolvedDiscountAmount()
                val label = if (pct > 0.0) {
                    "Disc ${BdEntFormatter.formatQty(pct)}% (-${BdEntFormatter.formatInr(amt)})"
                } else {
                    "Disc -${BdEntFormatter.formatInr(amt)}"
                }
                "<div style='color:#15803D;font-size:11px;margin-top:2px;'>$label</div>"
            } else {
                ""
            }
            val partialHtml = if (order.isItemPartiallyDelivered(item)) {
                val sent = BdEntFormatter.formatQty(order.itemDeliveredQty(item))
                val pend = BdEntFormatter.formatQty(order.itemPendingQty(item))
                "<div style='color:#B45309;font-size:11px;font-weight:bold;margin-top:2px;'>Sent: $sent ${escapeHtml(item.unit)} &bull; Pending: $pend ${escapeHtml(item.unit)}</div>"
            } else {
                ""
            }
            """
            <tr>
              <td>${idx + 1}</td>
              <td><strong>${escapeHtml(item.productName)}</strong>$descHtml$partialHtml$discHtml</td>
              <td class="num">${BdEntFormatter.formatQty(item.quantity)} ${escapeHtml(item.unit)}</td>
              <td class="num">${BdEntFormatter.formatInr(item.unitPrice)}</td>
              <td class="num">$gstCell</td>
              <td class="num">${BdEntFormatter.formatInr(item.lineTotal)}</td>
            </tr>
            """.trimIndent()
        }.joinToString("\n")
        val gstSlabs = order.gstSlabBreakdown()
        val htmlTaxable = order.taxableAmount()
        val gstRowsHtml = buildString {
            append("<tr><td>Taxable Value</td><td class='num'>${BdEntFormatter.formatInr(htmlTaxable)}</td></tr>")
            if (gstSlabs.isEmpty()) {
                val htmlCgst = order.taxAmount / 2.0
                val htmlSgst = order.taxAmount - htmlCgst
                val htmlHalfGstStr = BdEntFormatter.formatQty(order.taxPercent / 2.0)
                append("<tr style='color:#1E4E5F;'><td>CGST ($htmlHalfGstStr%)</td><td class='num'>+${BdEntFormatter.formatInr(htmlCgst)}</td></tr>")
                append("<tr style='color:#1E4E5F;'><td>SGST ($htmlHalfGstStr%)</td><td class='num'>+${BdEntFormatter.formatInr(htmlSgst)}</td></tr>")
            } else {
                gstSlabs.forEach { (slabRate, slabTaxAmt) ->
                    val slabHalfStr = BdEntFormatter.formatQty(slabRate / 2.0)
                    val slabCgst = slabTaxAmt / 2.0
                    val slabSgst = slabTaxAmt - slabCgst
                    append("<tr style='color:#1E4E5F;'><td>CGST ($slabHalfStr%)</td><td class='num'>+${BdEntFormatter.formatInr(slabCgst)}</td></tr>")
                    append("<tr style='color:#1E4E5F;'><td>SGST ($slabHalfStr%)</td><td class='num'>+${BdEntFormatter.formatInr(slabSgst)}</td></tr>")
                }
            }
        }
        val htmlPartyGst = order.extractedPartyGst()
        val htmlPartyGstLine = if (htmlPartyGst.isNotEmpty()) {
            "<div style='color:#15803D;font-weight:bold;'>GSTIN: ${escapeHtml(htmlPartyGst)}</div>"
        } else {
            "<div style='color:#B45309;font-weight:bold;'>GST: GST Not Available</div>"
        }

        val isEst = order.isEstimate()
        val isPurchase = order.isPurchaseOrder()
        val isDeliveryNote = order.isDeliveryNote()
        val accentHex = when {
            isEst -> "#2563EB"
            isPurchase -> "#7C3AED"
            isDeliveryNote -> "#0F766E"
            else -> "#0F3D91"
        }
        val logoBase64 = CompanyDetailsStore.loadLogoBase64Png(context, targetSizePx = 160, firm = company.resolvedFirm())
        val logoHtml = if (logoBase64.isNotBlank()) {
            """<img src='data:image/png;base64,$logoBase64' class='logo' alt='Logo' />"""
        } else {
            ""
        }
        val companyDetailsHtml = buildString {
            if (company.officeAddress.isNotBlank()) {
                append("<div><strong>Office:</strong> ${escapeHtml(company.officeAddress)}</div>")
            }
            if (company.godownAddress.isNotBlank()) {
                append("<div><strong>Godown:</strong> ${escapeHtml(company.godownAddress)}</div>")
            }
            val metaLine = buildList {
                if (company.msmeNumber.isNotBlank()) add("<strong>MSME Reg. No.:</strong> ${escapeHtml(company.msmeNumber)}")
                if (company.gstNumber.isNotBlank()) add("<strong>GSTIN:</strong> ${escapeHtml(company.gstNumber)}")
            }
            if (metaLine.isNotEmpty()) {
                append("<div>${metaLine.joinToString(" &nbsp;|&nbsp; ")}</div>")
            }
            val contactLine = buildList {
                if (company.contactNumber.isNotBlank()) add("<strong>Contact:</strong> ${escapeHtml(company.contactNumber)}")
                if (company.email.isNotBlank()) add("<strong>E-Mail:</strong> ${escapeHtml(company.email)}")
            }
            if (contactLine.isNotEmpty()) {
                append("<div>${contactLine.joinToString(" &nbsp;|&nbsp; ")}</div>")
            }
        }
        val photoHtml = if (order.photoBase64.isNotBlank()) {
            """<div class='photo'><strong>Attached Photo:</strong><br/><img src='data:image/jpeg;base64,${order.photoBase64}' style='max-width:240px;max-height:240px;border-radius:8px;margin-top:8px;border:1px solid #CBD5E1;' /></div>"""
        } else {
            ""
        }

        val qrBase64 = if (isEst || isPurchase) {
            CompanyDetailsStore.loadPaymentQrBase64Jpeg(context, targetSizePx = 200)
        } else {
            ""
        }
        val bankAndSignatoryHtml = if (isEst || isPurchase) {
            val qrHtml = if (qrBase64.isNotBlank()) {
                """<div style='text-align:center;'><img src='data:image/jpeg;base64,$qrBase64' style='width:104px;height:104px;border-radius:8px;border:1px solid #CBD5E1;background:#fff;padding:3px;' /><div style='font-size:10px;color:#64748B;margin-top:3px;'>Scan to Pay</div></div>"""
            } else {
                ""
            }
            """
            <div style='margin-top:26px;padding:14px;background:#F8FAFC;border:1px solid #CBD5E1;border-radius:10px;display:flex;justify-content:space-between;align-items:flex-end;gap:16px;'>
              <div style='font-size:12px;line-height:1.65;color:#1E293B;flex:1;'>
                <div style='font-weight:bold;color:$accentHex;margin-bottom:4px;'>BANK DETAILS</div>
                ${if (company.bankAccountName.isNotBlank()) "<div><strong>A/C Name:</strong> ${escapeHtml(company.bankAccountName)}</div>" else ""}
                ${if (company.bankName.isNotBlank()) "<div><strong>Bank:</strong> ${escapeHtml(company.bankName)}</div>" else ""}
                ${if (company.bankAccountNumber.isNotBlank()) "<div><strong>A/C No.:</strong> ${escapeHtml(company.bankAccountNumber)}</div>" else ""}
                ${if (company.bankIfsc.isNotBlank()) "<div><strong>IFSC:</strong> ${escapeHtml(company.bankIfsc)}</div>" else ""}
                ${if (company.bankBranch.isNotBlank()) "<div><strong>Branch:</strong> ${escapeHtml(company.bankBranch)}</div>" else ""}
              </div>
              $qrHtml
              <div style='min-width:170px;text-align:right;font-size:12px;'>
                <div style='font-weight:bold;color:#0F172A;'>For ${escapeHtml(company.companyName)}</div>
                <div style='height:54px;'></div>
                <div style='border-top:1px solid #94A3B8;padding-top:5px;color:#475569;font-size:11px;'>Authorised Signatory</div>
              </div>
            </div>
            """.trimIndent()
        } else if (isDeliveryNote) {
            "<div class='sig-row'><div class='sig-box'>Receiver's Signature &amp; Name</div><div class='sig-box' style='text-align:right;'>Authorized Signatory</div></div>"
        } else {
            ""
        }

        val html = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <style>
                body { font-family: sans-serif; color: #0F172A; margin: 24px; }
                .header { background: $accentHex; color: white; padding: 18px 20px; border-radius: 10px 10px 0 0; display: flex; justify-content: space-between; align-items: center; gap: 14px; }
                .brand-row { display: flex; align-items: center; gap: 14px; }
                .logo { width: 64px; height: 64px; border-radius: 10px; background: white; padding: 3px; object-fit: cover; }
                .title { font-size: 22px; font-weight: bold; letter-spacing: 0.4px; }
                .sub { font-size: 11px; color: #DBEAFE; margin-top: 3px; }
                .meta { text-align: right; font-size: 13px; line-height: 1.6; }
                .company-box { background: #F8FAFC; border: 1px solid #CBD5E1; border-top: none; border-radius: 0 0 10px 10px; padding: 11px 16px; font-size: 12px; color: #334155; line-height: 1.55; margin-bottom: 16px; }
                .party { margin: 14px 0 18px 0; padding: 14px; background: #F4F7FB; border-radius: 8px; }
                table { width: 100%; border-collapse: collapse; margin-top: 12px; }
                th { background: #E7EEF8; text-align: left; padding: 10px; font-size: 12px; }
                td { border-bottom: 1px solid #E2E8F0; padding: 10px; font-size: 13px; }
                .num { text-align: right; }
                .muted { color: #64748B; font-size: 11px; }
                .totals { margin-top: 18px; width: 280px; margin-left: auto; }
                .totals tr td { border: none; padding: 5px 8px; }
                .grand { font-weight: bold; font-size: 15px; border-top: 2px solid $accentHex !important; color: $accentHex; }
                .notes { margin-top: 24px; font-size: 12px; color: #475569; }
                .photo { margin-top: 18px; font-size: 12px; color: #475569; }
                .sig-row { margin-top: 42px; display: flex; justify-content: space-between; gap: 36px; }
                .sig-box { flex: 1; border-top: 1px solid #94A3B8; padding-top: 6px; font-size: 11px; color: #475569; }
              </style>
            </head>
            <body>
              <div class="header">
                <div class="brand-row">
                  $logoHtml
                  <div>
                    <div class="title">${escapeHtml(company.companyName)}</div>
                    <div class="sub">${when {
                        isEst -> "SALE ESTIMATE / QUOTATION"
                        isPurchase -> "PROFORMA INVOICE (PI)"
                        isDeliveryNote -> "DELIVERY NOTE / CHALLAN"
                        else -> "SALE ORDER / ORDER SLIP"
                    }}</div>
                  </div>
                </div>
                <div class="meta">
                  <div><strong>[${escapeHtml(company.resolvedFirm().shortCode)}] ${when {
                      isEst -> "Estimate #"
                      isPurchase -> "PI #"
                      isDeliveryNote -> "DN #"
                      else -> "Order #"
                  }}: ${escapeHtml(order.orderNumber)}</strong></div>
                  <div>Date: ${BdEntFormatter.formatFullDateTime(order.placedDateTimeMillis())}</div>
                  <div>${if (isEst) "Type: Sale Estimate" else "Status: ${escapeHtml(order.resolvedStatus().label)}"}</div>
                </div>
              </div>
              <div class="company-box">$companyDetailsHtml</div>
              <div class="party">
                <div class="muted">${when {
                    isEst -> "ESTIMATE FOR"
                    isPurchase -> "SUPPLIER / VENDOR"
                    isDeliveryNote -> "DELIVER TO"
                    else -> "BILL TO"
                }}</div>
                <div><strong>${escapeHtml(order.partyName)}</strong></div>
                ${if (order.partyMobile.isNotBlank()) "<div>Mobile: ${escapeHtml(order.partyMobile)}</div>" else ""}
                $htmlPartyGstLine
                ${if (order.partyGstOrAddress.isNotBlank()) "<div>Address: ${escapeHtml(order.partyGstOrAddress)}</div>" else ""}
                ${if (order.orderLocation.isNotBlank()) "<div>Location: ${escapeHtml(order.orderLocation)}</div>" else ""}
                ${if (order.transportName.isNotBlank()) "<div>Transport: ${escapeHtml(order.transportName)}</div>" else ""}
              </div>
              <table>
                <thead>
                  <tr><th>#</th><th>Item</th><th class="num">Qty</th><th class="num">Rate</th><th class="num">GST %</th><th class="num">Amount</th></tr>
                </thead>
                <tbody>$rowsHtml</tbody>
              </table>
              <table class="totals" style="background:#FFF3E6;border:1.5px solid #F6C296;border-radius:10px;padding:8px;width:300px;">
                ${if (order.hasItemWiseDiscount()) "<tr><td>Gross Amount</td><td class='num'>${BdEntFormatter.formatInr(order.grossSubtotal())}</td></tr><tr><td style='color:#15803D;'>Item Discounts</td><td class='num' style='color:#15803D;'>-${BdEntFormatter.formatInr(order.totalItemDiscountAmount())}</td></tr>" else ""}
                <tr><td>Items Subtotal</td><td class="num">${BdEntFormatter.formatInr(order.subtotal)}</td></tr>
                ${if (order.discountAmount > 0.0) "<tr><td>${if (order.hasItemWiseDiscount()) "Extra Discount" else "Discount"}</td><td class='num'>-${BdEntFormatter.formatInr(order.discountAmount)}</td></tr>" else ""}
                $gstRowsHtml
                ${if (order.freightExtraAmount() > 0.004) "<tr><td>Freight / Extra</td><td class='num'>+${BdEntFormatter.formatInr(order.freightExtraAmount())}</td></tr>" else ""}
                <tr class="grand" style="color:#E66A12;"><td>${when {
                    isEst -> "Net GST Estimate Total"
                    isPurchase -> "Net GST PI Total"
                    isDeliveryNote -> "Net GST Delivery Total"
                    else -> "Net GST Order Total"
                }}</td><td class="num">${BdEntFormatter.formatInr(order.grandTotal)}</td></tr>
                ${if (!isEst) "<tr><td>Advance Paid</td><td class='num'>${BdEntFormatter.formatInr(order.advancePaid)}</td></tr><tr><td><strong>Balance Due</strong></td><td class='num'><strong>${BdEntFormatter.formatInr(order.balanceAfterAdvance())}</strong></td></tr>" else ""}
              </table>
              ${if (order.cleanDisplayNotes().isNotBlank()) "<div class='notes'><strong>Notes:</strong> ${escapeHtml(order.cleanDisplayNotes())}</div>" else ""}
              $bankAndSignatoryHtml
              $photoHtml
            </body>
            </html>
        """.trimIndent()

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
            override fun onPageFinished(view: WebView?, url: String?) {
                val hostContext = context.findActivity() ?: context
                val printManager = hostContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
                val jobTag = when {
                    isEst -> "Estimate"
                    isPurchase -> "PI"
                    isDeliveryNote -> "DeliveryNote"
                    else -> "Order"
                }
                val jobName = "BD_Ent_${jobTag}_${order.orderNumber}"
                val adapter = webView.createPrintDocumentAdapter(jobName)
                printManager.print(jobName, adapter, PrintAttributes.Builder().build())
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    fun sharePlainTextReport(context: Context, subject: String, body: String): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivitySafely(Intent.createChooser(intent, subject))
    }

    /**
     * Shares a generated PDF [File] via FileProvider with proper ClipData and chooser read permissions.
     * MUST be called on the Main thread.
     */
    fun sharePdfFile(
        context: Context,
        pdfFile: File,
        subject: String,
        chooserTitle: String
    ): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TITLE, pdfFile.name)
            clipData = ClipData.newRawUri(pdfFile.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivitySafely(chooser)
    }

    /**
     * Generates a clean, multi-page branded Price List PDF file (with optional item thumbnails and group headers)
     * in app cache for reliable WhatsApp / system sharing via [sharePdfFile].
     */
    fun generatePriceListPdfFile(
        context: Context,
        items: List<PriceListItem>,
        groupTitle: String? = null,
        company: CompanyDetails = CompanyDetailsStore.load(context)
    ): Result<File> = runCatching {
        require(items.isNotEmpty()) { "No price list items to export." }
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
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 9.5f
        }
        val groupBgPaint = Paint().apply { color = Color.parseColor("#E8EFFC") }
        val groupTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F3D91")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tableHeaderPaint = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val itemNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val itemSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 8.5f
        }
        val ratePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F3D91")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val rightMutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 8.8f
            textAlign = Paint.Align.RIGHT
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 0.8f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
        }

        val dateStr = BdEntFormatter.formatDate(System.currentTimeMillis())
        val titleBanner = if (groupTitle.isNullOrBlank()) "PRICE LIST CATALOG" else "PRICE LIST — ${groupTitle.uppercase()}"

        fun drawHeader(c: Canvas, isFirstPage: Boolean): Float {
            var y = margin
            val bannerH = if (isFirstPage) 68f else 42f
            c.drawRoundRect(margin, y, margin + contentWidth, y + bannerH, 8f, 8f, headerBgPaint)
            c.drawText(company.companyName.ifBlank { "B D ENTERPRISES" }, margin + 14f, y + 24f, headerTitlePaint)
            c.drawText(titleBanner, margin + 14f, y + 39f, headerSubPaint)
            if (isFirstPage) {
                val infoLine = listOfNotNull(
                    company.contactNumber.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
                    company.gstNumber.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" },
                    "Date: $dateStr"
                ).joinToString("  |  ")
                c.drawText(infoLine.take(92), margin + 14f, y + 55f, headerSubPaint)
            } else {
                val rightSub = Paint(headerSubPaint).apply { textAlign = Paint.Align.RIGHT }
                c.drawText("Date: $dateStr", margin + contentWidth - 14f, y + 25f, rightSub)
            }
            y += bannerH + 10f
            // Column headers
            c.drawRect(margin, y, margin + contentWidth, y + 20f, tableHeaderPaint)
            c.drawText("#", margin + 6f, y + 13.5f, thPaint)
            c.drawText("Item Details", margin + 62f, y + 13.5f, thPaint)
            c.drawText("Unit / MOQ", margin + 335f, y + 13.5f, thPaint)
            val rightTh = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }
            c.drawText("GST %", margin + 455f, y + 13.5f, rightTh)
            c.drawText("Rate (INR)", margin + contentWidth - 8f, y + 13.5f, rightTh)
            return y + 24f
        }

        fun drawFooter(c: Canvas, page: Int) {
            val fy = pageHeight - 16f
            c.drawLine(margin, fy - 10f, margin + contentWidth, fy - 10f, linePaint)
            c.drawText("${company.companyName.ifBlank { "B D ENTERPRISES" }} • Price List (${items.size} items)", margin, fy, footerPaint)
            val rightFooter = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }
            c.drawText("Page $page", margin + contentWidth, fy, rightFooter)
        }

        var cursorY = drawHeader(canvas, true)

        fun ensureSpace(neededHeight: Float) {
            if (cursorY + neededHeight > pageHeight - 36f) {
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

        val grouped = items
            .groupBy { it.effectiveGroup() }
            .toList()
            .sortedBy { it.first.lowercase() }

        var serial = 1
        grouped.forEach { (grpName, grpItems) ->
            ensureSpace(26f)
            canvas.drawRoundRect(margin, cursorY, margin + contentWidth, cursorY + 20f, 4f, 4f, groupBgPaint)
            canvas.drawText("$grpName (${grpItems.size})", margin + 10f, cursorY + 14f, groupTextPaint)
            cursorY += 24f

            val sortedItems = grpItems.sortedBy { it.name.lowercase() }
            sortedItems.forEach { item ->
                val rowHeight = if (item.hasPhoto() || item.description.isNotBlank()) 44f else 32f
                ensureSpace(rowHeight + 4f)

                val rowTop = cursorY
                canvas.drawText(serial.toString(), margin + 6f, rowTop + 15f, itemSubPaint)

                // Optional thumbnail
                val textStartX = if (item.hasPhoto()) {
                    val bmp = OrderPhotoHelper.decodeBase64ToBitmap(item.photoBase64)
                    if (bmp != null) {
                        val dest = RectF(margin + 24f, rowTop + 2f, margin + 56f, rowTop + 34f)
                        canvas.drawBitmap(bmp, null, dest, null)
                        bmp.recycle()
                    }
                    margin + 62f
                } else {
                    margin + 26f
                }

                val displayName = item.name.take(44)
                canvas.drawText(displayName, textStartX, rowTop + 14f, itemNamePaint)

                val subParts = buildList {
                    if (item.subGroup.isNotBlank()) add(item.subGroup.trim())
                    if (item.mrp > 0.0) add("MRP ${BdEntFormatter.formatInr(item.mrp)}")
                    if (item.description.isNotBlank()) add(item.description.trim().take(48))
                }.joinToString(" • ")
                if (subParts.isNotBlank()) {
                    canvas.drawText(subParts.take(56), textStartX, rowTop + 26f, itemSubPaint)
                }

                val unitLine = item.unit.ifBlank { "Pcs" }
                canvas.drawText(unitLine, margin + 335f, rowTop + 14f, itemSubPaint)
                if (item.minOrderQty.isNotBlank()) {
                    canvas.drawText("MOQ: ${item.minOrderQty.take(14)}", margin + 335f, rowTop + 26f, itemSubPaint)
                }

                val gstLabel = if (item.gstPercent > 0.0) "${BdEntFormatter.formatQty(item.gstPercent)}%" else "0%"
                canvas.drawText(gstLabel, margin + 455f, rowTop + 14f, rightMutedPaint)

                canvas.drawText(BdEntFormatter.formatInr(item.rate), margin + contentWidth - 8f, rowTop + 15f, ratePaint)
                if (item.gstPercent > 0.0) {
                    canvas.drawText("Incl: ${BdEntFormatter.formatInr(item.rateWithGst())}", margin + contentWidth - 8f, rowTop + 27f, rightMutedPaint)
                }

                cursorY += rowHeight
                canvas.drawLine(margin, cursorY - 2f, margin + contentWidth, cursorY - 2f, linePaint)
                serial += 1
            }
            cursorY += 6f
        }

        drawFooter(canvas, pageNum)
        pdfDocument.finishPage(currentPage)

        val dir = File(context.cacheDir, "bd_ent_exports").apply { mkdirs() }
        val safeGroup = groupTitle
            ?.trim()
            ?.replace(Regex("[^a-zA-Z0-9]+"), "_")
            ?.trim('_')
            ?.take(28)
            ?.takeIf { it.isNotBlank() }
        val fileName = if (safeGroup != null) {
            "BD_Ent_PriceList_${safeGroup}_${BdEntFormatter.fileTimestamp()}.pdf"
        } else {
            "BD_Ent_PriceList_${BdEntFormatter.fileTimestamp()}.pdf"
        }
        val outFile = File(dir, fileName)
        try {
            FileOutputStream(outFile).use { fos ->
                pdfDocument.writeTo(fos)
            }
        } finally {
            pdfDocument.close()
        }
        outFile
    }

    /**
     * Triggers Android's native Print / Save as PDF dialog for the Price List catalog
     * with branded header, group sections, item photos, rates, GST, and MRP.
     */
    fun printPriceListHtml(
        context: Context,
        items: List<PriceListItem>,
        groupTitle: String? = null,
        company: CompanyDetails = CompanyDetailsStore.load(context)
    ) {
        if (items.isEmpty()) return
        val webView = WebView(context)
        activePrintWebView = webView
        val logoBase64 = CompanyDetailsStore.loadLogoBase64Png(context, targetSizePx = 140, firm = company.resolvedFirm())
        val logoHtml = if (logoBase64.isNotBlank()) {
            """<img src='data:image/png;base64,$logoBase64' class='logo' alt='Logo' />"""
        } else {
            ""
        }
        val grouped = items
            .groupBy { it.effectiveGroup() }
            .toList()
            .sortedBy { it.first.lowercase() }

        var serial = 1
        val bodySectionsHtml = buildString {
            grouped.forEach { (grpName, grpItems) ->
                append("<tr class='group-row'><td colspan='6'><strong>${escapeHtml(grpName)}</strong> (${grpItems.size})</td></tr>")
                grpItems.sortedBy { it.name.lowercase() }.forEach { item ->
                    val thumbHtml = if (item.hasPhoto()) {
                        "<img src='data:image/jpeg;base64,${item.photoBase64}' class='thumb' />"
                    } else {
                        "<div class='thumb-empty'>—</div>"
                    }
                    val metaParts = buildList {
                        if (item.subGroup.isNotBlank()) add(escapeHtml(item.subGroup.trim()))
                        if (item.mrp > 0.0) add("MRP: ${BdEntFormatter.formatInr(item.mrp)}")
                        if (item.minOrderQty.isNotBlank()) add("MOQ: ${escapeHtml(item.minOrderQty.trim())}")
                    }.joinToString(" &bull; ")
                    val descHtml = if (item.description.isNotBlank()) {
                        "<div class='muted'>${escapeHtml(item.description.trim())}</div>"
                    } else {
                        ""
                    }
                    val gstText = if (item.gstPercent > 0.0) "${BdEntFormatter.formatQty(item.gstPercent)}%" else "0%"
                    val inclHtml = if (item.gstPercent > 0.0) {
                        "<div class='muted'>Incl: ${BdEntFormatter.formatInr(item.rateWithGst())}</div>"
                    } else {
                        ""
                    }
                    append(
                        """
                        <tr>
                          <td>${serial++}</td>
                          <td>$thumbHtml</td>
                          <td>
                            <strong>${escapeHtml(item.name)}</strong>
                            ${if (metaParts.isNotBlank()) "<div class='muted'>$metaParts</div>" else ""}
                            $descHtml
                          </td>
                          <td>${escapeHtml(item.unit.ifBlank { "Pcs" })}</td>
                          <td class="num">$gstText</td>
                          <td class="num"><strong>${BdEntFormatter.formatInr(item.rate)}</strong>$inclHtml</td>
                        </tr>
                        """.trimIndent()
                    )
                }
            }
        }

        val subtitle = if (groupTitle.isNullOrBlank()) "PRICE LIST CATALOG" else "PRICE LIST — ${escapeHtml(groupTitle)}"
        val dateStr = BdEntFormatter.formatDate(System.currentTimeMillis())
        val html = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <style>
                body { font-family: sans-serif; color: #0F172A; margin: 20px; }
                .header { background: #0F3D91; color: white; padding: 16px 18px; border-radius: 10px; display: flex; justify-content: space-between; align-items: center; gap: 12px; }
                .brand { display: flex; align-items: center; gap: 12px; }
                .logo { width: 54px; height: 54px; border-radius: 8px; background: white; padding: 2px; object-fit: cover; }
                .title { font-size: 20px; font-weight: bold; }
                .sub { font-size: 11px; color: #DBEAFE; margin-top: 2px; }
                .meta { text-align: right; font-size: 12px; line-height: 1.5; }
                table { width: 100%; border-collapse: collapse; margin-top: 14px; }
                th { background: #E7EEF8; text-align: left; padding: 8px; font-size: 11px; color: #1E293B; }
                td { border-bottom: 1px solid #E2E8F0; padding: 8px; font-size: 12px; vertical-align: middle; }
                .group-row td { background: #F1F5F9; color: #0F3D91; font-size: 12px; padding: 7px 10px; }
                .thumb { width: 42px; height: 42px; border-radius: 6px; object-fit: cover; border: 1px solid #CBD5E1; }
                .thumb-empty { width: 42px; height: 42px; border-radius: 6px; background: #F8FAFC; color: #94A3B8; display: flex; align-items: center; justify-content: center; font-size: 11px; border: 1px solid #E2E8F0; }
                .num { text-align: right; white-space: nowrap; }
                .muted { color: #64748B; font-size: 10.5px; margin-top: 2px; }
              </style>
            </head>
            <body>
              <div class="header">
                <div class="brand">
                  $logoHtml
                  <div>
                    <div class="title">${escapeHtml(company.companyName.ifBlank { "B D ENTERPRISES" })}</div>
                    <div class="sub">$subtitle</div>
                  </div>
                </div>
                <div class="meta">
                  <div><strong>Date:</strong> $dateStr</div>
                  <div><strong>Total Items:</strong> ${items.size}</div>
                  ${if (company.contactNumber.isNotBlank()) "<div>${escapeHtml(company.contactNumber)}</div>" else ""}
                </div>
              </div>
              <table>
                <thead>
                  <tr>
                    <th>#</th>
                    <th>Photo</th>
                    <th>Item Name &amp; Details</th>
                    <th>Unit</th>
                    <th class="num">GST</th>
                    <th class="num">Rate</th>
                  </tr>
                </thead>
                <tbody>$bodySectionsHtml</tbody>
              </table>
            </body>
            </html>
        """.trimIndent()

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
            override fun onPageFinished(view: WebView?, url: String?) {
                val hostContext = context.findActivity() ?: context
                val printManager = hostContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
                val safeTag = groupTitle?.replace(Regex("[^a-zA-Z0-9]+"), "_")?.take(20).orEmpty()
                val jobName = if (safeTag.isNotBlank()) "BD_Ent_PriceList_$safeTag" else "BD_Ent_PriceList"
                val adapter = webView.createPrintDocumentAdapter(jobName)
                printManager.print(jobName, adapter, PrintAttributes.Builder().build())
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    private fun escapeHtml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
