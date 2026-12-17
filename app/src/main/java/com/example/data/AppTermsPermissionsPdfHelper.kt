package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates a clean, printable multi-page A4 PDF summarizing:
 * 1. Built-in Admin Accounts & Role Hierarchy
 * 2. Live Team Members & Exact Assigned Permissions (Admin, Employee, Delivery Boy)
 * 3. Active App Terms, Conditions, Locks & Business Rules
 * 4. All 3 Sister Firms & Invoice/Bank Profile Status
 */
object AppTermsPermissionsPdfHelper {

    fun saveTermsAndPermissionsPdfToDownloads(
        context: Context,
        staffList: List<StaffMember>,
        allFirms: List<CompanyDetails>,
        activeCompany: CompanyDetails,
        generatedByName: String,
        generatedByEmail: String
    ): Result<ExportImportUtils.DownloadedPdfResult> = runCatching {
        val fileTag = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date())
        val fileName = "BD_Ent_Terms_And_Permissions_${fileTag}_${BdEntFormatter.fileTimestamp()}.pdf"
        val pdfDocument = buildPdfDocument(
            context = context,
            staffList = staffList,
            allFirms = allFirms,
            activeCompany = activeCompany,
            generatedByName = generatedByName,
            generatedByEmail = generatedByEmail
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/BD_Ent_Reports"
                    )
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Unable to create PDF in Downloads.")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        pdfDocument.writeTo(out)
                    } ?: throw IllegalStateException("Unable to write PDF output stream.")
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

    fun shareTermsAndPermissionsPdf(
        context: Context,
        staffList: List<StaffMember>,
        allFirms: List<CompanyDetails>,
        activeCompany: CompanyDetails,
        generatedByName: String,
        generatedByEmail: String
    ): Result<Unit> = runCatching {
        val fileTag = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date())
        val fileName = "BD_Ent_Terms_And_Permissions_${fileTag}_${BdEntFormatter.fileTimestamp()}.pdf"
        val pdfDocument = buildPdfDocument(
            context = context,
            staffList = staffList,
            allFirms = allFirms,
            activeCompany = activeCompany,
            generatedByName = generatedByName,
            generatedByEmail = generatedByEmail
        )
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
            putExtra(Intent.EXTRA_SUBJECT, "${activeCompany.companyName} — App Terms, Rules & Team Permissions")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Open or Share App Rules & Permissions PDF"))
    }

    fun openPdfUri(context: Context, uri: android.net.Uri): Result<Unit> = runCatching {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(viewIntent, "Open PDF"))
    }

    private fun buildPdfDocument(
        context: Context,
        staffList: List<StaffMember>,
        allFirms: List<CompanyDetails>,
        activeCompany: CompanyDetails,
        generatedByName: String,
        generatedByEmail: String
    ): PdfDocument {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val left = 34f
        val right = pageWidth - 34f
        val contentWidth = right - left
        val bottomLimit = pageHeight - 48f

        val navy = Color.parseColor("#0F2342")
        val indigo = Color.parseColor("#1D4ED8")
        val teal = Color.parseColor("#0F766E")
        val amber = Color.parseColor("#B45309")
        val green = Color.parseColor("#15803D")
        val red = Color.parseColor("#B91C1C")
        val slateDark = Color.parseColor("#0F172A")
        val slateMid = Color.parseColor("#334155")
        val slateMuted = Color.parseColor("#64748B")
        val borderLight = Color.parseColor("#CBD5E1")
        val bgSoft = Color.parseColor("#F1F5F9")
        val bgTintBlue = Color.parseColor("#EFF6FF")
        val bgTintGreen = Color.parseColor("#ECFDF5")
        val bgTintAmber = Color.parseColor("#FFFBEB")
        val bgTintRed = Color.parseColor("#FEF2F2")

        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy }
        val sectionBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") }
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderLight
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderLight
            strokeWidth = 0.7f
        }
        val pillFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        val whiteTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 8.8f
        }
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMuted
            textSize = 8.5f
            textAlign = Paint.Align.RIGHT
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMid
            textSize = 8.6f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMuted
            textSize = 8.0f
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMuted
            textSize = 7.8f
        }

        val generatedAtStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())

        var pageNum = 1
        var currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas: Canvas = currentPage.canvas
        var y = 0f

        fun drawFooter(c: Canvas, pNum: Int) {
            c.drawLine(left, pageHeight - 32f, right, pageHeight - 32f, dividerPaint)
            c.drawText(
                "${activeCompany.companyName} • App Terms, Rules & Team Permissions Summary",
                left,
                pageHeight - 18f,
                footerPaint
            )
            val rightFooter = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }
            c.drawText("Page $pNum • Generated $generatedAtStr", right, pageHeight - 18f, rightFooter)
        }

        fun startNewPage() {
            drawFooter(canvas, pageNum)
            pdf.finishPage(currentPage)
            pageNum++
            currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = currentPage.canvas
            // Compact continuation header
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 34f, headerBgPaint)
            val contTitle = Paint(whiteTitlePaint).apply { textSize = 10.5f }
            canvas.drawText("${activeCompany.companyName} — App Terms & Team Permissions (Cont.)", left, 21f, contTitle)
            y = 50f
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > bottomLimit) {
                startNewPage()
            }
        }

        fun wrapLines(text: String, paint: Paint, maxWidth: Float): List<String> {
            val clean = text.trim()
            if (clean.isEmpty()) return emptyList()
            val lines = mutableListOf<String>()
            clean.split("\n").forEach { paragraph ->
                val words = paragraph.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                if (words.isEmpty()) {
                    lines += ""
                    return@forEach
                }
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

        fun drawSectionBanner(numberLabel: String, title: String, rightNote: String = "") {
            ensureSpace(34f)
            val rect = RectF(left, y, right, y + 22f)
            canvas.drawRoundRect(rect, 5f, 5f, sectionBgPaint)
            val accentBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = indigo }
            canvas.drawRoundRect(RectF(left, y, left + 4f, y + 22f), 2f, 2f, accentBar)
            canvas.drawText("$numberLabel  $title", left + 11f, y + 14.5f, sectionTitlePaint)
            if (rightNote.isNotBlank()) {
                canvas.drawText(rightNote, right - 10f, y + 14.5f, sectionRightPaint)
            }
            y += 30f
        }

        fun drawPill(x: Float, topY: Float, label: String, bgColor: Int, textColor: Int = Color.WHITE): Float {
            val p = Paint(badgeTextPaint).apply { color = textColor }
            val textW = p.measureText(label)
            val pillW = textW + 12f
            pillFillPaint.color = bgColor
            canvas.drawRoundRect(RectF(x, topY, x + pillW, topY + 13.5f), 6.5f, 6.5f, pillFillPaint)
            canvas.drawText(label, x + 6f, topY + 9.6f, p)
            return pillW
        }

        // --- PAGE 1 TOP COVER BANNER ---
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 92f, headerBgPaint)
        val logoBitmap = CompanyDetailsStore.loadLogoBitmap(context, targetSizePx = 110, firm = activeCompany.resolvedFirm())
        var titleLeft = left
        if (logoBitmap != null) {
            val logoBox = RectF(left, 16f, left + 58f, 74f)
            val whiteBox = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawRoundRect(logoBox, 10f, 10f, whiteBox)
            val dst = Rect((left + 4f).toInt(), 20, (left + 54f).toInt(), 70)
            canvas.drawBitmap(logoBitmap, null, dst, null)
            titleLeft = left + 70f
        }
        canvas.drawText("APP TERMS, RULES & TEAM PERMISSIONS", titleLeft, 36f, whiteTitlePaint)
        canvas.drawText(
            "${activeCompany.companyName}  •  Complete Access & Policy Reference",
            titleLeft,
            53f,
            whiteSubPaint
        )
        val genBy = generatedByName.ifBlank { generatedByEmail.ifBlank { "Admin" } }
        canvas.drawText(
            "Generated on: $generatedAtStr  |  By: $genBy ($generatedByEmail)",
            titleLeft,
            69f,
            whiteSubPaint
        )
        y = 106f

        // --- QUICK SUMMARY KPI STRIP ---
        val cleanStaff = staffList
            .distinctBy { it.email.trim().lowercase(Locale.ROOT) }
            .sortedWith(compareBy<StaffMember>({
                when (it.resolvedRole()) {
                    StaffRole.ADMIN -> 0
                    StaffRole.EMPLOYEE -> 1
                    StaffRole.DELIVERY_BOY -> 2
                }
            }, { it.name.lowercase(Locale.ROOT) }))

        val adminMembers = cleanStaff.filter { it.resolvedRole() == StaffRole.ADMIN }
        val employeeMembers = cleanStaff.filter { it.resolvedRole() == StaffRole.EMPLOYEE }
        val deliveryBoys = cleanStaff.filter { it.resolvedRole() == StaffRole.DELIVERY_BOY }
        val activeCount = cleanStaff.count { it.active }

        val kpiGap = 8f
        val kpiW = (contentWidth - kpiGap * 3f) / 4f
        val kpis = listOf(
            Triple("Total Team", "${cleanStaff.size} ($activeCount Active)", bgTintBlue to indigo),
            Triple("Admins", "${adminMembers.size} + Built-in", bgTintGreen to green),
            Triple("Employees", "${employeeMembers.size} Staff", bgSoft to slateDark),
            Triple("Delivery Boys", "${deliveryBoys.size} Boys", bgTintAmber to amber)
        )
        kpis.forEachIndexed { idx, (label, value, colors) ->
            val x = left + idx * (kpiW + kpiGap)
            pillFillPaint.color = colors.first
            canvas.drawRoundRect(RectF(x, y, x + kpiW, y + 40f), 8f, 8f, pillFillPaint)
            canvas.drawRoundRect(RectF(x, y, x + kpiW, y + 40f), 8f, 8f, cardBorderPaint)
            canvas.drawText(label, x + 9f, y + 15f, mutedPaint)
            val valPaint = Paint(boldPaint).apply { color = colors.second; textSize = 10.5f }
            canvas.drawText(value, x + 9f, y + 31f, valPaint)
        }
        y += 52f

        // --- SECTION 1: ROLE HIERARCHY & BUILT-IN ACCOUNTS ---
        drawSectionBanner("1.", "ROLES & BUILT-IN ADMIN ACCOUNTS", "System Access Levels")

        val builtInSecondList = BUILT_IN_SECOND_ADMIN_EMAILS.sorted().joinToString(", ")
        val roleRules = listOf(
            Triple(
                "MAIN ADMIN (Supreme Owner) — $BOOTSTRAP_ADMIN_EMAIL",
                indigo,
                listOf(
                    "Full control across all 3 firms (BD Enterprises, Sharda Sales Corp., Shree Narayan Group).",
                    "Can create, edit & delete any Order, Estimate, PI, Party, Item, Price List entry, or Payment (even after Final Delivery lock).",
                    "Only Main Admin sees & manages Cloud Sync (Firebase/Supabase/MySQL), All Delete Entry Audit Vault (with Permanent Delete), Firm Logos, and full Team Permissions."
                )
            ),
            Triple(
                "BUILT-IN SECOND ADMIN — $builtInSecondList",
                teal,
                listOf(
                    "Full Admin operational access: view all orders, parties, items, price list, assign/change Delivery Boys, edit Final Delivery entries, and add/manage team members.",
                    "Main-Admin-only protected features (All Delete Entry permanent purge, Cloud Sync screen, Bootstrap Owner removal) remain restricted to Main Admin."
                )
            ),
            Triple(
                "ADDED ADMIN (Team -> Second Admin)",
                Color.parseColor("#4338CA"),
                listOf(
                    "Can view all orders/parties/items, assign or reassign Delivery Boys anytime (until final lock), edit final delivery entries, and manage employees per enabled switches.",
                    "Delete capability depends on the 'Can Delete' permission switch granted by Main Admin."
                )
            ),
            Triple(
                "EMPLOYEE / STAFF (Controlled Access)",
                slateDark,
                listOf(
                    "Only sees and performs actions explicitly turned ON in their permission toggles (Order, Estimate, PI, Deliver, Add Item, Price List, Delete).",
                    "Restricted strictly to enabled Order Location folders (Local Indore, Out of Indore, Shop Order, Counter / Outside).",
                    "Items added by Employees go automatically into the 'New Item' folder. Cloud Sync option is hidden from Employee accounts."
                )
            ),
            Triple(
                "DELIVERY BOY (Strictly Isolated Workspace)",
                amber,
                listOf(
                    "Sees ONLY orders currently assigned to their Gmail in a clean numbered Party Name list (1. RAFIQ, 2. VINOD...).",
                    "STRICT PRICE PRIVACY: Zero prices, rates, discounts, GST, or grand totals are ever shown anywhere on the Delivery Boy screen.",
                    "Tapping a Party Name opens delivery details: items Delivered/Return toggle, voice-to-text, Outside Bilty/Bus details, mandatory GPS location & Final Delivery submit.",
                    "After Final Delivery is submitted, the order locks to View-Only. If Staff/Admin deletes an order or reassigns it to another Delivery Boy, it disappears automatically from their screen."
                )
            )
        )

        roleRules.forEach { (roleHeading, accent, bullets) ->
            val wrappedBullets = bullets.map { wrapLines("• $it", bodyPaint, contentWidth - 22f) }
            val boxHeight = 24f + wrappedBullets.sumOf { it.size } * 12f + 8f
            ensureSpace(boxHeight + 8f)
            val cardRect = RectF(left, y, right, y + boxHeight)
            canvas.drawRoundRect(cardRect, 7f, 7f, cardFillPaint)
            canvas.drawRoundRect(cardRect, 7f, 7f, cardBorderPaint)
            val stripe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
            canvas.drawRoundRect(RectF(left, y, left + 4f, y + boxHeight), 2f, 2f, stripe)

            val headPaint = Paint(boldPaint).apply { color = accent; textSize = 9.4f }
            canvas.drawText(roleHeading, left + 12f, y + 15f, headPaint)
            var cy = y + 29f
            wrappedBullets.forEach { lines ->
                lines.forEach { line ->
                    canvas.drawText(line, left + 12f, cy, bodyPaint)
                    cy += 12f
                }
            }
            y += boxHeight + 7f
        }

        // --- SECTION 2: LIVE TEAM PERMISSIONS (KIS-KIS KO KYA PERMISSION DI HAI) ---
        drawSectionBanner(
            "2.",
            "TEAM MEMBERS & ASSIGNED PERMISSIONS (LIVE)",
            "${cleanStaff.size} Total Members"
        )

        if (cleanStaff.isEmpty()) {
            ensureSpace(30f)
            canvas.drawText(
                "No additional team members added yet. Add Admins, Employees, or Delivery Boys from Team & Login Access.",
                left + 6f,
                y + 12f,
                bodyPaint
            )
            y += 28f
        } else {
            cleanStaff.forEachIndexed { index, member ->
                val role = member.resolvedRole()
                val roleColor = when (role) {
                    StaffRole.ADMIN -> indigo
                    StaffRole.EMPLOYEE -> teal
                    StaffRole.DELIVERY_BOY -> amber
                }

                val allowedPerms = mutableListOf<String>()
                val deniedPerms = mutableListOf<String>()
                if (role == StaffRole.DELIVERY_BOY) {
                    allowedPerms += listOf(
                        "Assigned Deliveries Only",
                        "Item Delivered/Return + Voice",
                        "Outside Bilty/Bus Details",
                        "Live GPS + Final Delivery"
                    )
                    deniedPerms += listOf(
                        "Zero Prices/Rates",
                        "No Order Create/Edit/Delete",
                        "No Cloud Sync"
                    )
                } else {
                    fun check(flag: Boolean, name: String) {
                        if (flag) allowedPerms += name else deniedPerms += name
                    }
                    check(member.effectiveCanCreateOrder(), "Create Order")
                    check(member.effectiveCanCreateEstimate(), "Sale Estimate")
                    check(member.effectiveCanCreatePurchaseOrder(), "PI / Purchase Order")
                    check(member.effectiveCanDeliverOrder(), "Deliver / Dispatch")
                    check(member.effectiveCanCreateItem(), "Add Item")
                    check(member.effectiveCanViewPriceList(), "View Price List")
                    check(member.effectiveCanDelete(), "Delete Entries")
                }

                val allowedLocations = if (role == StaffRole.DELIVERY_BOY) {
                    "Assigned Party Orders Only"
                } else {
                    val locs = mutableListOf<String>()
                    if (member.effectiveCanAccessLocalIndore()) locs += "Local Indore"
                    if (member.effectiveCanAccessOutOfIndore()) locs += "Out of Indore"
                    if (member.effectiveCanAccessShopOrder()) locs += "Shop Order"
                    if (member.effectiveCanAccessCounterOutside()) locs += "Counter / Outside"
                    if (locs.isEmpty()) "None Selected" else locs.joinToString(", ")
                }

                val onText = "ALLOWED (ON): " + if (allowedPerms.isEmpty()) "None" else allowedPerms.joinToString("  •  ")
                val offText = "RESTRICTED (OFF): " + if (deniedPerms.isEmpty()) "None (All Enabled)" else deniedPerms.joinToString("  •  ")
                val locText = "LOCATIONS: $allowedLocations"

                val onLines = wrapLines(onText, bodyPaint, contentWidth - 22f)
                val offLines = wrapLines(offText, mutedPaint, contentWidth - 22f)
                val locLines = wrapLines(locText, bodyPaint, contentWidth - 22f)

                val cardH = 34f + (onLines.size + offLines.size + locLines.size) * 11.5f + 10f
                ensureSpace(cardH + 8f)

                val cardRect = RectF(left, y, right, y + cardH)
                canvas.drawRoundRect(cardRect, 7f, 7f, cardFillPaint)
                canvas.drawRoundRect(cardRect, 7f, 7f, cardBorderPaint)

                // Top header strip inside member card
                val memberName = member.name.ifBlank { member.email.substringBefore("@") }
                canvas.drawText("${index + 1}. $memberName", left + 10f, y + 15f, boldPaint)
                canvas.drawText(member.email, left + 10f, y + 26.5f, mutedPaint)

                // Role & Status pills on right
                val statusLabel = if (member.active) "ACTIVE" else "DISABLED"
                val statusBg = if (member.active) green else red
                val statusW = badgeTextPaint.measureText(statusLabel) + 12f
                val roleLabel = role.label.uppercase(Locale.ENGLISH)
                val roleW = badgeTextPaint.measureText(roleLabel) + 12f
                drawPill(right - statusW - 8f, y + 6f, statusLabel, statusBg)
                drawPill(right - statusW - roleW - 14f, y + 6f, roleLabel, roleColor)

                canvas.drawLine(left + 10f, y + 32f, right - 10f, y + 32f, dividerPaint)

                var cy = y + 44f
                val greenBody = Paint(bodyPaint).apply { color = green }
                onLines.forEach { line ->
                    canvas.drawText(line, left + 10f, cy, greenBody)
                    cy += 11.5f
                }
                val redMuted = Paint(mutedPaint).apply { color = if (deniedPerms.isEmpty()) slateMuted else red }
                offLines.forEach { line ->
                    canvas.drawText(line, left + 10f, cy, redMuted)
                    cy += 11.5f
                }
                locLines.forEach { line ->
                    canvas.drawText(line, left + 10f, cy, bodyPaint)
                    cy += 11.5f
                }

                y += cardH + 7f
            }
        }

        // --- SECTION 3: ACTIVE BUSINESS TERMS & CONDITIONS IN APP ---
        drawSectionBanner("3.", "APP TERMS, CONDITIONS & SECURITY RULES", "Enforced Automatically")

        val businessTerms = listOf(
            "1. Three Separate Business Firms" to
                "B D Enterprises (BD), Sharda Sales Corporation (SSC), and Shree Narayan Group (SNG) operate with independent logos, order prefixes, letterheads, and filterable dashboards.",
            "2. Order Edit & Final Delivery Lock" to
                "Once a Delivery Boy submits Final Delivery, the order locks to View-Only for Delivery Boys and Employees. Regular Admins can edit delivery proof/return details; only Main Admin can override full order edits.",
            "3. Live Delivery Boy Assignment & Instant Transfer" to
                "When Admin or Main Admin changes the assigned Delivery Boy on an order (e.g., Sanjay -> Deepak), the party disappears automatically from the previous Delivery Boy and appears immediately in the new Delivery Boy's numbered party list.",
            "4. Deletion Sync & Main Admin Delete Vault" to
                "When any authorized Staff (with Delete permission) or Admin deletes an order, it is removed from Firebase, Supabase, and the Delivery Boy's device immediately, and a full audit copy is archived in Main Admin's 'All Delete Entry' vault.",
            "5. Permanent Photo Protection Policy" to
                "Order photos, Item catalog photos, Price List photos, and Item Group cover photos cannot be deleted once saved and are preserved across all cloud syncs.",
            "6. Employee New Item Review Folder" to
                "Any item added by an Employee is automatically placed into the 'New Item' folder so Admin can review rates and categorize it cleanly.",
            "7. Delivery Boy Zero-Price & GPS Proof Policy" to
                "Delivery Boys never see rates, GST, or totals. Mandatory live GPS / location capture is required before Final Delivery. Outside orders require manual Bilty (Bilty No + Location) or Bus (Bus No + Driver Phone + Location) details.",
            "8. Dual-Cloud Real-Time Sync & Privacy" to
                "Data syncs live across Firebase Firestore and Supabase. Cloud sync configuration cards are strictly restricted to the Main Admin ID and hidden from Employees and Delivery Boys."
        )

        businessTerms.forEach { (termTitle, termBody) ->
            val bodyLines = wrapLines(termBody, bodyPaint, contentWidth - 18f)
            val blockH = 15f + bodyLines.size * 11.5f + 8f
            ensureSpace(blockH + 4f)
            canvas.drawText(termTitle, left + 6f, y + 11f, boldPaint)
            var cy = y + 23f
            bodyLines.forEach { line ->
                canvas.drawText(line, left + 12f, cy, bodyPaint)
                cy += 11.5f
            }
            y += blockH
            canvas.drawLine(left + 6f, y - 3f, right - 6f, y - 3f, dividerPaint)
        }

        // --- SECTION 4: ALL 3 FIRMS & INVOICE DETAILS ---
        y += 6f
        drawSectionBanner("4.", "CONFIGURED FIRMS & INVOICE / BANK PROFILES", "${allFirms.size} Firms")

        allFirms.forEachIndexed { idx, firm ->
            val detailsLines = mutableListOf<String>()
            detailsLines += "Office: ${firm.officeAddress.ifBlank { "Not set" }}"
            if (firm.godownAddress.isNotBlank()) detailsLines += "Godown: ${firm.godownAddress}"
            val contactLine = listOfNotNull(
                firm.contactNumber.takeIf { it.isNotBlank() }?.let { "Phone: $it" },
                firm.email.takeIf { it.isNotBlank() }?.let { "Email: $it" },
                firm.gstNumber.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" },
                firm.msmeNumber.takeIf { it.isNotBlank() }?.let { "MSME: $it" }
            ).joinToString("  |  ").ifBlank { "Contact / GSTIN: Not set yet" }
            detailsLines += contactLine
            val bankLine = if (firm.hasBankDetails()) {
                listOfNotNull(
                    firm.bankName.takeIf { it.isNotBlank() },
                    firm.bankAccountNumber.takeIf { it.isNotBlank() }?.let { "A/C: $it" },
                    firm.bankIfsc.takeIf { it.isNotBlank() }?.let { "IFSC: $it" },
                    firm.bankBranch.takeIf { it.isNotBlank() }
                ).joinToString("  •  ")
            } else {
                "Bank Details: Not set yet"
            }
            detailsLines += "Bank: $bankLine"

            val wrapped = detailsLines.flatMap { wrapLines(it, bodyPaint, contentWidth - 22f) }
            val boxH = 22f + wrapped.size * 11.5f + 8f
            ensureSpace(boxH + 8f)

            val rect = RectF(left, y, right, y + boxH)
            canvas.drawRoundRect(rect, 7f, 7f, cardFillPaint)
            canvas.drawRoundRect(rect, 7f, 7f, cardBorderPaint)

            val firmCode = firm.resolvedFirm().shortCode
            canvas.drawText("${idx + 1}. ${firm.companyName} ($firmCode)", left + 10f, y + 15f, boldPaint)
            var cy = y + 28f
            wrapped.forEach { line ->
                canvas.drawText(line, left + 10f, cy, bodyPaint)
                cy += 11.5f
            }
            y += boxH + 7f
        }

        drawFooter(canvas, pageNum)
        pdf.finishPage(currentPage)
        return pdf
    }
}
