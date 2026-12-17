package com.example.data

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

enum class AppLanguage(
    val code: String,
    val displayName: String,
    val shortLabel: String
) {
    ENGLISH("en", "English", "EN"),
    HINDI("hi", "हिन्दी", "हिं");

    companion object {
        fun fromCode(code: String?): AppLanguage {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
        }
    }
}

object AppLanguageStore {
    private const val PREFS_NAME = "bd_ent_prefs"
    private const val KEY_APP_LANGUAGE = "app_language"

    fun load(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_APP_LANGUAGE, null)
        if (!saved.isNullOrBlank()) {
            return AppLanguage.fromCode(saved)
        }
        return if (Locale.getDefault().language.equals("hi", ignoreCase = true)) {
            AppLanguage.HINDI
        } else {
            AppLanguage.ENGLISH
        }
    }

    fun save(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_APP_LANGUAGE, language.code)
            .apply()
    }

    fun wrapContext(base: Context): Context {
        val language = load(base)
        val locale = Locale.Builder().setLanguage(language.code).build()
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }
val LocalOnLanguageSelected = staticCompositionLocalOf<(AppLanguage) -> Unit> { {} }

@Composable
fun bi(en: String, hi: String): String {
    return if (LocalAppLanguage.current == AppLanguage.HINDI) hi else en
}

fun biText(language: AppLanguage, en: String, hi: String): String {
    return if (language == AppLanguage.HINDI) hi else en
}

fun OrderStatus.localizedLabel(language: AppLanguage): String = when (this) {
    OrderStatus.PENDING -> biText(language, "Pending", "पेंडिंग")
    OrderStatus.DISPATCHED -> biText(language, "Dispatched", "डिस्पैच")
    OrderStatus.DELIVERED -> biText(language, "Delivered", "डिलीवर")
    OrderStatus.NOT_STOCK -> biText(language, "Not Stock", "स्टॉक नहीं")
    OrderStatus.CANCELLED -> biText(language, "Cancelled", "कैंसल")
}

fun OrderDocumentType.localizedLabel(language: AppLanguage): String = when (this) {
    OrderDocumentType.ORDER -> biText(language, "Sale Order", "सेल ऑर्डर")
    OrderDocumentType.ESTIMATE -> biText(language, "Sale Estimate", "सेल एस्टीमेट")
    OrderDocumentType.PURCHASE_ORDER -> biText(language, "PI", "PI")
    OrderDocumentType.DELIVERY_NOTE -> biText(language, "Delivery Note", "डिलीवरी नोट")
}

fun OrderLocationGroup.localizedLabel(language: AppLanguage): String = when (this) {
    OrderLocationGroup.LOCAL_INDORE -> biText(language, "Warehouse Local Order", "वेयरहाउस लोकल ऑर्डर")
    OrderLocationGroup.OUT_OF_INDORE -> biText(language, "Warehouse Outstation Order", "वेयरहाउस आउटस्टेशन ऑर्डर")
    OrderLocationGroup.SHOP_ORDER -> biText(language, "Counter Local Order", "काउंटर लोकल ऑर्डर")
    OrderLocationGroup.COUNTER_OUTSIDE -> biText(language, "Counter Outside Order", "काउंटर आउटसाइड ऑर्डर")
}

fun StaffRole.localizedLabel(language: AppLanguage): String = when (this) {
    StaffRole.ADMIN -> biText(language, "Admin", "एडमिन")
    StaffRole.EMPLOYEE -> biText(language, "Employee", "कर्मचारी")
    StaffRole.DELIVERY_BOY -> biText(language, "Delivery Boy", "डिलीवरी बॉय")
}

fun PartyType.localizedLabel(language: AppLanguage): String = when (this) {
    PartyType.CUSTOMER -> biText(language, "Customer", "ग्राहक")
    PartyType.SUPPLIER -> biText(language, "Supplier", "सप्लायर")
    PartyType.BOTH -> biText(language, "Both", "दोनों")
}

fun PaymentMode.localizedLabel(language: AppLanguage): String = when (this) {
    PaymentMode.CASH -> biText(language, "Cash", "कैश")
    PaymentMode.UPI -> biText(language, "UPI", "यूपीआई")
    PaymentMode.BANK -> biText(language, "Bank Transfer", "बैंक ट्रांसफर")
    PaymentMode.CHEQUE -> biText(language, "Cheque", "चेक")
}

fun StockMovementType.localizedLabel(language: AppLanguage): String = when (this) {
    StockMovementType.INITIAL_STOCK -> biText(language, "Initial Stock", "शुरुआती स्टॉक")
    StockMovementType.RESTOCK -> biText(language, "Stock In", "स्टॉक इन")
    StockMovementType.DEDUCT -> biText(language, "Stock Out", "स्टॉक आउट")
    StockMovementType.ORDER_SALE -> biText(language, "Order Sale", "ऑर्डर सेल")
    StockMovementType.AUDIT_ADJUST -> biText(language, "Stock Audit", "स्टॉक ऑडिट")
}

