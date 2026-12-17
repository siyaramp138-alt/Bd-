package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.R
import com.google.firebase.firestore.FieldValue
import java.io.ByteArrayOutputStream

/**
 * The 3 sister business firms supported across Dashboard, Orders, Sale Estimates,
 * PIs, Invoices, Price Lists, Catalogs, and PDFs.
 */
enum class BusinessFirm(
    val id: String,
    val defaultName: String,
    val shortLabel: String,
    val shortCode: String,
    val defaultBankAccountName: String
) {
    BD_ENTERPRISES(
        id = "bd_enterprises",
        defaultName = "B D ENTERPRISES",
        shortLabel = "BD Enterprises",
        shortCode = "BD",
        defaultBankAccountName = "B D ENTERPRISES"
    ),
    SHARDA_SALES_CORPORATION(
        id = "sharda_sales_corporation",
        defaultName = "SHARDA SALES CORPORATION",
        shortLabel = "Sharda Sales Corp.",
        shortCode = "SSC",
        defaultBankAccountName = "SHARDA SALES CORPORATION"
    ),
    SHREE_NARAYAN_GROUP(
        id = "shree_narayan_group",
        defaultName = "SHREE NARAYAN GROUP",
        shortLabel = "Shree Narayan Group",
        shortCode = "SNG",
        defaultBankAccountName = "SHREE NARAYAN GROUP"
    );

    companion object {
        fun fromId(raw: String?): BusinessFirm {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.id.equals(clean, ignoreCase = true) ||
                    it.name.equals(clean, ignoreCase = true) ||
                    it.shortCode.equals(clean, ignoreCase = true) ||
                    it.defaultName.equals(clean, ignoreCase = true)
            } ?: BD_ENTERPRISES
        }

        fun fromOrderNumberPrefix(orderNumber: String?): BusinessFirm? {
            val upper = orderNumber?.trim()?.uppercase().orEmpty()
            return when {
                upper.startsWith("SSC-") || upper.startsWith("EST-SSC-") || upper.startsWith("PI-SSC-") || upper.startsWith("DN-SSC-") ->
                    SHARDA_SALES_CORPORATION
                upper.startsWith("SNG-") || upper.startsWith("EST-SNG-") || upper.startsWith("PI-SNG-") || upper.startsWith("DN-SNG-") ->
                    SHREE_NARAYAN_GROUP
                upper.startsWith("BD-") || upper.startsWith("EST-BD-") || upper.startsWith("PI-BD-") || upper.startsWith("DN-BD-") ->
                    BD_ENTERPRISES
                else -> null
            }
        }
    }
}

/**
 * Business letterhead details printed on invoices, sale estimates, PIs,
 * PDFs, and print slips. Supports 3 independent firm profiles
 * (B D ENTERPRISES, SHARDA SALES CORPORATION, SHREE NARAYAN GROUP),
 * each editable by Admin from the Team / Settings screen.
 */
data class CompanyDetails(
    val firmId: String = BusinessFirm.BD_ENTERPRISES.id,
    val companyName: String = DEFAULT_COMPANY_NAME,
    val officeAddress: String = DEFAULT_OFFICE_ADDRESS,
    val msmeNumber: String = DEFAULT_MSME_NUMBER,
    val godownAddress: String = DEFAULT_GODOWN_ADDRESS,
    val contactNumber: String = DEFAULT_CONTACT_NUMBER,
    val email: String = DEFAULT_EMAIL,
    val gstNumber: String = "",
    val bankAccountName: String = DEFAULT_BANK_ACCOUNT_NAME,
    val bankName: String = DEFAULT_BANK_NAME,
    val bankAccountNumber: String = DEFAULT_BANK_ACCOUNT_NUMBER,
    val bankIfsc: String = DEFAULT_BANK_IFSC,
    val bankBranch: String = DEFAULT_BANK_BRANCH,
    val logoBase64: String = ""
) {
    fun resolvedFirm(): BusinessFirm = BusinessFirm.fromId(firmId)

    fun hasCustomLogo(): Boolean = logoBase64.isNotBlank()

    fun hasBankDetails(): Boolean =
        bankAccountName.isNotBlank() ||
            bankName.isNotBlank() ||
            bankAccountNumber.isNotBlank() ||
            bankIfsc.isNotBlank() ||
            bankBranch.isNotBlank()

    fun toFirestoreMap(updatedByUid: String): Map<String, Any> = mapOf(
        "firmId" to resolvedFirm().id,
        "companyName" to companyName.trim().take(120),
        "officeAddress" to officeAddress.trim().take(300),
        "msmeNumber" to msmeNumber.trim().take(80),
        "godownAddress" to godownAddress.trim().take(300),
        "contactNumber" to contactNumber.trim().take(60),
        "email" to email.trim().take(120),
        "gstNumber" to gstNumber.trim().take(40),
        "bankAccountName" to bankAccountName.trim().take(120),
        "bankName" to bankName.trim().take(120),
        "bankAccountNumber" to bankAccountNumber.trim().take(60),
        "bankIfsc" to bankIfsc.trim().uppercase().take(30),
        "bankBranch" to bankBranch.trim().take(120),
        "logoBase64" to logoBase64.trim().take(350000),
        "updatedByUid" to updatedByUid.trim().take(128),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        const val DEFAULT_COMPANY_NAME = "BD ENTERPRISES"
        const val DEFAULT_OFFICE_ADDRESS = "130, Devi Ahilaya Marg, Nayapura Corner, Indore (M.P.) - 452001"
        const val DEFAULT_MSME_NUMBER = "Udyam-MP-23-0082210"
        const val DEFAULT_GODOWN_ADDRESS = "363/1/1/1/3/2, First Floor, Badiya Keema, Nemawar Road, Indore (M.P.) - 452016"
        const val DEFAULT_CONTACT_NUMBER = "+91 98266-98000"
        const val DEFAULT_EMAIL = "bdenterprises43@gmail.com"
        const val DEFAULT_GST_NUMBER = "23AICPK4093M2Z3"
        const val DEFAULT_BANK_ACCOUNT_NAME = "BD ENTERPRISES"
        const val DEFAULT_BANK_NAME = "ICICI Bank - 172"
        const val DEFAULT_BANK_ACCOUNT_NUMBER = "388005000172"
        const val DEFAULT_BANK_IFSC = "ICIC0003880"
        const val DEFAULT_BANK_BRANCH = "New Siyaganj, Indore"

        const val SSC_DEFAULT_OFFICE_ADDRESS = "86, Triveni Colony, Manik Bagh Road, Indore (M.P.) - 452009"
        const val SSC_DEFAULT_MSME_NUMBER = "UDYAM-MP-23-0042977"
        const val SSC_DEFAULT_GODOWN_ADDRESS = "Survey No. 363/1/1/1/2/1, Gram Badiya Keema, Nemawar Road, Indore (M.P.) - 452016"
        const val SSC_DEFAULT_CONTACT_NUMBER = "+91 98265-98000"
        const val SSC_DEFAULT_EMAIL = "shardasalescorporation1947@gmail.com"
        const val SSC_DEFAULT_BANK_NAME = "ICICI BANK 362"
        const val SSC_DEFAULT_BANK_ACCOUNT_NUMBER = "091605500362"
        const val SSC_DEFAULT_BANK_IFSC = "ICIC0000916"
        const val SSC_DEFAULT_BANK_BRANCH = "Ratlam Kothi, Indore"

        fun defaultsFor(firm: BusinessFirm): CompanyDetails = when (firm) {
            BusinessFirm.BD_ENTERPRISES -> CompanyDetails(
                firmId = firm.id,
                companyName = DEFAULT_COMPANY_NAME,
                officeAddress = DEFAULT_OFFICE_ADDRESS,
                msmeNumber = DEFAULT_MSME_NUMBER,
                godownAddress = DEFAULT_GODOWN_ADDRESS,
                contactNumber = DEFAULT_CONTACT_NUMBER,
                email = DEFAULT_EMAIL,
                gstNumber = DEFAULT_GST_NUMBER,
                bankAccountName = DEFAULT_BANK_ACCOUNT_NAME,
                bankName = DEFAULT_BANK_NAME,
                bankAccountNumber = DEFAULT_BANK_ACCOUNT_NUMBER,
                bankIfsc = DEFAULT_BANK_IFSC,
                bankBranch = DEFAULT_BANK_BRANCH
            )
            BusinessFirm.SHARDA_SALES_CORPORATION -> CompanyDetails(
                firmId = firm.id,
                companyName = firm.defaultName,
                officeAddress = SSC_DEFAULT_OFFICE_ADDRESS,
                msmeNumber = SSC_DEFAULT_MSME_NUMBER,
                godownAddress = SSC_DEFAULT_GODOWN_ADDRESS,
                contactNumber = SSC_DEFAULT_CONTACT_NUMBER,
                email = SSC_DEFAULT_EMAIL,
                gstNumber = "",
                bankAccountName = firm.defaultBankAccountName,
                bankName = SSC_DEFAULT_BANK_NAME,
                bankAccountNumber = SSC_DEFAULT_BANK_ACCOUNT_NUMBER,
                bankIfsc = SSC_DEFAULT_BANK_IFSC,
                bankBranch = SSC_DEFAULT_BANK_BRANCH
            )
            BusinessFirm.SHREE_NARAYAN_GROUP -> CompanyDetails(
                firmId = firm.id,
                companyName = firm.defaultName,
                officeAddress = DEFAULT_OFFICE_ADDRESS,
                msmeNumber = "",
                godownAddress = DEFAULT_GODOWN_ADDRESS,
                contactNumber = DEFAULT_CONTACT_NUMBER,
                email = "",
                gstNumber = "",
                bankAccountName = firm.defaultBankAccountName,
                bankName = "",
                bankAccountNumber = "",
                bankIfsc = "",
                bankBranch = ""
            )
        }
    }
}

object CompanyDetailsStore {

    private const val PREFS_NAME = "bd_ent_company_details"
    private const val KEY_ACTIVE_FIRM_ID = "active_firm_id"
    private const val KEY_ORDER_FIRM_PREFIX = "order_firm_"
    private const val KEY_NAME = "company_name"
    private const val KEY_OFFICE = "office_address"
    private const val KEY_MSME = "msme_number"
    private const val KEY_GODOWN = "godown_address"
    private const val KEY_CONTACT = "contact_number"
    private const val KEY_EMAIL = "email"
    private const val KEY_GST = "gst_number"
    private const val KEY_BANK_ACCOUNT_NAME = "bank_account_name"
    private const val KEY_BANK_NAME = "bank_name"
    private const val KEY_BANK_ACCOUNT_NUMBER = "bank_account_number"
    private const val KEY_BANK_IFSC = "bank_ifsc"
    private const val KEY_BANK_BRANCH = "bank_branch"
    private const val KEY_LOGO_BASE64 = "logo_base64"

    private fun keyFor(firm: BusinessFirm, baseKey: String): String =
        if (firm == BusinessFirm.BD_ENTERPRISES) baseKey else "${firm.id}_$baseKey"

    fun activeFirm(context: Context): BusinessFirm {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return BusinessFirm.fromId(prefs.getString(KEY_ACTIVE_FIRM_ID, BusinessFirm.BD_ENTERPRISES.id))
    }

    fun setActiveFirm(context: Context, firm: BusinessFirm): CompanyDetails {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_ACTIVE_FIRM_ID, firm.id).apply()
        return loadFirm(context, firm)
    }

    fun load(context: Context): CompanyDetails = loadFirm(context, activeFirm(context))

    fun loadFirm(context: Context, firm: BusinessFirm): CompanyDetails {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaults = CompanyDetails.defaultsFor(firm)
        val rawOffice = prefs.getString(keyFor(firm, KEY_OFFICE), defaults.officeAddress) ?: defaults.officeAddress
        val rawMsme = prefs.getString(keyFor(firm, KEY_MSME), defaults.msmeNumber) ?: defaults.msmeNumber
        val rawGodown = prefs.getString(keyFor(firm, KEY_GODOWN), defaults.godownAddress) ?: defaults.godownAddress
        val rawContact = prefs.getString(keyFor(firm, KEY_CONTACT), defaults.contactNumber) ?: defaults.contactNumber
        val rawEmail = prefs.getString(keyFor(firm, KEY_EMAIL), defaults.email) ?: defaults.email
        val rawGst = prefs.getString(keyFor(firm, KEY_GST), defaults.gstNumber) ?: defaults.gstNumber
        val rawBank = prefs.getString(keyFor(firm, KEY_BANK_NAME), defaults.bankName) ?: defaults.bankName
        val rawBankAc = prefs.getString(keyFor(firm, KEY_BANK_ACCOUNT_NUMBER), defaults.bankAccountNumber) ?: defaults.bankAccountNumber
        val rawBankIfsc = prefs.getString(keyFor(firm, KEY_BANK_IFSC), defaults.bankIfsc) ?: defaults.bankIfsc
        val rawBankBranch = prefs.getString(keyFor(firm, KEY_BANK_BRANCH), defaults.bankBranch) ?: defaults.bankBranch
        val isBd = firm == BusinessFirm.BD_ENTERPRISES
        val isSsc = firm == BusinessFirm.SHARDA_SALES_CORPORATION
        val oldBdOffice = "130, Devi Ahilaya Marg, Nayapura, Indore-(MP)-452001"
        val oldBdGodown = "363/1/1/1/3/2, First Floor, Keema, Nemawar Road, Indore (M.P.)"
        return CompanyDetails(
            firmId = firm.id,
            companyName = prefs.getString(keyFor(firm, KEY_NAME), defaults.companyName)
                ?.takeIf { it.isNotBlank() } ?: defaults.companyName,
            officeAddress = when {
                isBd && (rawOffice.isBlank() || rawOffice == oldBdOffice) -> defaults.officeAddress
                isSsc && (rawOffice.isBlank() || rawOffice == oldBdOffice || rawOffice == CompanyDetails.DEFAULT_OFFICE_ADDRESS) -> defaults.officeAddress
                else -> rawOffice
            },
            msmeNumber = when {
                isBd && (rawMsme.isBlank() || rawMsme.equals("Udyam-Mp-23", ignoreCase = true)) -> defaults.msmeNumber
                isSsc && rawMsme.isBlank() -> defaults.msmeNumber
                else -> rawMsme
            },
            godownAddress = when {
                isBd && (rawGodown.isBlank() || rawGodown == oldBdGodown) -> defaults.godownAddress
                isSsc && (rawGodown.isBlank() || rawGodown == oldBdGodown || rawGodown == CompanyDetails.DEFAULT_GODOWN_ADDRESS) -> defaults.godownAddress
                else -> rawGodown
            },
            contactNumber = if (isSsc && (rawContact.isBlank() || rawContact == CompanyDetails.DEFAULT_CONTACT_NUMBER)) {
                defaults.contactNumber
            } else {
                rawContact
            },
            email = if (isSsc && rawEmail.isBlank()) defaults.email else rawEmail,
            gstNumber = if (isBd && rawGst.isBlank()) defaults.gstNumber else rawGst,
            bankAccountName = prefs.getString(keyFor(firm, KEY_BANK_ACCOUNT_NAME), defaults.bankAccountName)
                ?: defaults.bankAccountName,
            bankName = when {
                isBd && (rawBank.isBlank() || rawBank.equals("ICICI BANK", ignoreCase = true)) -> defaults.bankName
                isSsc && rawBank.isBlank() -> defaults.bankName
                else -> rawBank
            },
            bankAccountNumber = if (isSsc && rawBankAc.isBlank()) defaults.bankAccountNumber else rawBankAc,
            bankIfsc = if (isSsc && rawBankIfsc.isBlank()) defaults.bankIfsc else rawBankIfsc,
            bankBranch = if (isSsc && rawBankBranch.isBlank()) defaults.bankBranch else rawBankBranch,
            logoBase64 = prefs.getString(keyFor(firm, KEY_LOGO_BASE64), "")
                ?: ""
        )
    }

    fun loadAllFirms(context: Context): List<CompanyDetails> =
        BusinessFirm.entries.map { loadFirm(context, it) }

    fun save(context: Context, details: CompanyDetails): CompanyDetails =
        saveFirmDetails(context, details, setAsActive = true)

    fun saveFirmDetails(
        context: Context,
        details: CompanyDetails,
        setAsActive: Boolean = false
    ): CompanyDetails {
        val firm = details.resolvedFirm()
        val defaults = CompanyDetails.defaultsFor(firm)
        val clean = CompanyDetails(
            firmId = firm.id,
            companyName = details.companyName.trim().ifBlank { defaults.companyName },
            officeAddress = details.officeAddress.trim(),
            msmeNumber = details.msmeNumber.trim(),
            godownAddress = details.godownAddress.trim(),
            contactNumber = details.contactNumber.trim(),
            email = details.email.trim(),
            gstNumber = details.gstNumber.trim(),
            bankAccountName = details.bankAccountName.trim(),
            bankName = details.bankName.trim(),
            bankAccountNumber = details.bankAccountNumber.trim(),
            bankIfsc = details.bankIfsc.trim().uppercase(),
            bankBranch = details.bankBranch.trim(),
            logoBase64 = details.logoBase64.trim().take(350000)
        )
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            if (setAsActive) {
                putString(KEY_ACTIVE_FIRM_ID, firm.id)
            }
            putString(keyFor(firm, KEY_NAME), clean.companyName)
            putString(keyFor(firm, KEY_OFFICE), clean.officeAddress)
            putString(keyFor(firm, KEY_MSME), clean.msmeNumber)
            putString(keyFor(firm, KEY_GODOWN), clean.godownAddress)
            putString(keyFor(firm, KEY_CONTACT), clean.contactNumber)
            putString(keyFor(firm, KEY_EMAIL), clean.email)
            putString(keyFor(firm, KEY_GST), clean.gstNumber)
            putString(keyFor(firm, KEY_BANK_ACCOUNT_NAME), clean.bankAccountName)
            putString(keyFor(firm, KEY_BANK_NAME), clean.bankName)
            putString(keyFor(firm, KEY_BANK_ACCOUNT_NUMBER), clean.bankAccountNumber)
            putString(keyFor(firm, KEY_BANK_IFSC), clean.bankIfsc)
            putString(keyFor(firm, KEY_BANK_BRANCH), clean.bankBranch)
            putString(keyFor(firm, KEY_LOGO_BASE64), clean.logoBase64)
        }.apply()
        return clean
    }

    fun fromFirestoreMap(docId: String, data: Map<String, Any?>): CompanyDetails {
        val firm = BusinessFirm.fromId((data["firmId"] as? String)?.ifBlank { docId } ?: docId)
        val defaults = CompanyDetails.defaultsFor(firm)
        fun str(key: String, fallback: String): String =
            (data[key] as? String) ?: fallback
        return CompanyDetails(
            firmId = firm.id,
            companyName = str("companyName", defaults.companyName).ifBlank { defaults.companyName },
            officeAddress = str("officeAddress", defaults.officeAddress),
            msmeNumber = str("msmeNumber", defaults.msmeNumber),
            godownAddress = str("godownAddress", defaults.godownAddress),
            contactNumber = str("contactNumber", defaults.contactNumber),
            email = str("email", defaults.email),
            gstNumber = str("gstNumber", defaults.gstNumber),
            bankAccountName = str("bankAccountName", defaults.bankAccountName),
            bankName = str("bankName", defaults.bankName),
            bankAccountNumber = str("bankAccountNumber", defaults.bankAccountNumber),
            bankIfsc = str("bankIfsc", defaults.bankIfsc),
            bankBranch = str("bankBranch", defaults.bankBranch),
            logoBase64 = str("logoBase64", "")
        )
    }

    fun saveOrderFirm(context: Context, orderId: String, firm: BusinessFirm) {
        val cleanId = orderId.trim()
        if (cleanId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString("$KEY_ORDER_FIRM_PREFIX$cleanId", firm.id).apply()
    }

    fun getSavedOrderFirmOrNull(context: Context, orderId: String?): BusinessFirm? {
        val cleanId = orderId?.trim().orEmpty()
        if (cleanId.isBlank()) return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString("$KEY_ORDER_FIRM_PREFIX$cleanId", null)
        return if (saved.isNullOrBlank()) null else BusinessFirm.fromId(saved)
    }

    fun getOrderFirm(context: Context, orderId: String?): BusinessFirm =
        getSavedOrderFirmOrNull(context, orderId) ?: BusinessFirm.BD_ENTERPRISES

    fun getOrderFirm(context: Context, order: Order): BusinessFirm =
        order.resolvedFirm(context)

    fun loadFirmForOrder(context: Context, orderId: String?): CompanyDetails =
        loadFirm(context, getOrderFirm(context, orderId))

    fun loadFirmForOrder(context: Context, order: Order): CompanyDetails =
        loadFirm(context, getOrderFirm(context, order))

    fun decodeLogoBase64(base64: String, targetSizePx: Int = 240): Bitmap? {
        val clean = base64.trim()
        if (clean.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            scaleBitmapPreservingAspect(raw, targetSizePx)
        }.getOrNull()
    }

    fun encodeLogoUriToBase64(context: Context, uri: Uri, maxSizePx: Int = 360): Result<String> = runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: throw IllegalArgumentException("Could not read selected image.")
        val scaled = scaleBitmapPreservingAspect(raw, maxSizePx)
        val pngOut = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 92, pngOut)
        val pngBytes = pngOut.toByteArray()
        val finalBytes = if (pngBytes.size <= 160_000) {
            pngBytes
        } else {
            val jpegOut = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 86, jpegOut)
            jpegOut.toByteArray()
        }
        Base64.encodeToString(finalBytes, Base64.NO_WRAP)
    }

    private fun scaleBitmapPreservingAspect(raw: Bitmap, targetSizePx: Int): Bitmap {
        if (raw.width <= targetSizePx && raw.height <= targetSizePx) return raw
        val scale = targetSizePx.toFloat() / maxOf(raw.width, raw.height).toFloat()
        val dstW = (raw.width * scale).toInt().coerceAtLeast(1)
        val dstH = (raw.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(raw, dstW, dstH, true)
    }

    fun defaultLogoDrawableRes(firm: BusinessFirm): Int = when (firm) {
        BusinessFirm.BD_ENTERPRISES -> R.drawable.logo_firm_bd
        BusinessFirm.SHARDA_SALES_CORPORATION -> R.drawable.logo_firm_ssc
        BusinessFirm.SHREE_NARAYAN_GROUP -> R.drawable.logo_firm_sng
    }

    fun loadLogoBitmap(
        context: Context,
        targetSizePx: Int = 180,
        firm: BusinessFirm = activeFirm(context)
    ): Bitmap? {
        val customBase64 = loadFirm(context, firm).logoBase64
        if (customBase64.isNotBlank()) {
            decodeLogoBase64(customBase64, targetSizePx)?.let { return it }
        }
        return runCatching {
            val raw = BitmapFactory.decodeResource(context.resources, defaultLogoDrawableRes(firm))
                ?: return null
            scaleBitmapPreservingAspect(raw, targetSizePx)
        }.getOrNull()
    }

    fun loadLogoBase64Png(
        context: Context,
        targetSizePx: Int = 160,
        firm: BusinessFirm = activeFirm(context)
    ): String {
        val bmp = loadLogoBitmap(context, targetSizePx, firm) ?: return ""
        return runCatching {
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 92, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }.getOrDefault("")
    }

    fun loadPaymentQrBitmap(context: Context, targetSizePx: Int = 240): Bitmap? {
        return runCatching {
            val raw = BitmapFactory.decodeResource(context.resources, R.drawable.bd_payment_qr)
                ?: return null
            if (raw.width <= targetSizePx && raw.height <= targetSizePx) {
                raw
            } else {
                val scale = targetSizePx.toFloat() / maxOf(raw.width, raw.height).toFloat()
                val dstW = (raw.width * scale).toInt().coerceAtLeast(1)
                val dstH = (raw.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(raw, dstW, dstH, true)
            }
        }.getOrNull()
    }

    fun loadPaymentQrBase64Jpeg(context: Context, targetSizePx: Int = 220): String {
        val bmp = loadPaymentQrBitmap(context, targetSizePx) ?: return ""
        return runCatching {
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }.getOrDefault("")
    }
}
