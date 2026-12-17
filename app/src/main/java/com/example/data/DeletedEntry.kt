package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import org.json.JSONObject

/**
 * Silent Main-Admin-only archive record capturing any entry deleted anywhere in the app
 * (Order, Estimate, PI, Party, Item, Price List Item, Payment, Staff).
 *
 * - Written silently on delete (zero notifications/toasts/hints to anyone).
 * - Visible and permanently deletable ONLY by Main Admin inside the Team screen's
 *   bottom "All Delete Entry" section.
 */
@Keep
@IgnoreExtraProperties
data class DeletedEntry(
    @DocumentId
    val id: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val title: String = "",
    val subtitle: String = "",
    val details: String = "",
    val amount: Double = 0.0,
    val deletedByUid: String = "",
    val deletedByName: String = "",
    val deletedByEmail: String = "",
    val deletedAtMillis: Long = 0L,
    val createdAt: Timestamp? = null
) {
    fun effectiveDeletedMillis(): Long =
        deletedAtMillis.takeIf { it > 0L }
            ?: createdAt?.toDate()?.time
            ?: 0L

    fun toFirestoreCreateMap(): Map<String, Any> = mapOf(
        "entityType" to entityType.trim().uppercase().take(30).ifBlank { "ENTRY" },
        "entityId" to entityId.trim().take(128).ifBlank { "unknown" },
        "title" to title.trim().take(160).ifBlank { "Deleted Entry" },
        "subtitle" to subtitle.trim().take(200),
        "details" to details.trim().take(1200),
        "amount" to amount.coerceIn(-1_000_000_000.0, 1_000_000_000.0),
        "deletedByUid" to deletedByUid.trim().take(128),
        "deletedByName" to deletedByName.trim().take(120),
        "deletedByEmail" to deletedByEmail.trim().lowercase().take(128),
        "deletedAtMillis" to maxOf(1L, deletedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()),
        "createdAt" to FieldValue.serverTimestamp()
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("entityType", entityType)
        put("entityId", entityId)
        put("title", title)
        put("subtitle", subtitle)
        put("details", details)
        put("amount", amount)
        put("deletedByUid", deletedByUid)
        put("deletedByName", deletedByName)
        put("deletedByEmail", deletedByEmail)
        put("deletedAtMillis", deletedAtMillis)
        put("createdAtMs", createdAt?.toDate()?.time ?: deletedAtMillis)
    }

    companion object {
        const val TYPE_ORDER = "ORDER"
        const val TYPE_ESTIMATE = "ESTIMATE"
        const val TYPE_PI = "PI"
        const val TYPE_PARTY = "PARTY"
        const val TYPE_ITEM = "ITEM"
        const val TYPE_PRICE_LIST = "PRICE_LIST"
        const val TYPE_PAYMENT = "PAYMENT"
        const val TYPE_STAFF = "STAFF"

        fun fromJson(obj: JSONObject): DeletedEntry? {
            val id = obj.optString("id", "").trim()
            if (id.isBlank()) return null
            val createdMs = obj.optLong("createdAtMs", 0L)
            return DeletedEntry(
                id = id,
                entityType = obj.optString("entityType", ""),
                entityId = obj.optString("entityId", ""),
                title = obj.optString("title", ""),
                subtitle = obj.optString("subtitle", ""),
                details = obj.optString("details", ""),
                amount = obj.optDouble("amount", 0.0),
                deletedByUid = obj.optString("deletedByUid", ""),
                deletedByName = obj.optString("deletedByName", ""),
                deletedByEmail = obj.optString("deletedByEmail", ""),
                deletedAtMillis = obj.optLong("deletedAtMillis", createdMs),
                createdAt = if (createdMs > 0L) Timestamp(java.util.Date(createdMs)) else null
            )
        }
    }
}
