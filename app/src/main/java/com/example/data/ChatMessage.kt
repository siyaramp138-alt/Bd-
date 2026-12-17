package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Real-time Team Chat Room message persisted in `/chat_messages/{messageId}`.
 * Accessible to all authorized BD Enterprises Admins and active Employees.
 */
@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId
    val id: String = "",
    val senderUid: String = "",
    val senderEmail: String = "",
    val senderName: String = "",
    val senderRole: String = StaffRole.EMPLOYEE.name,
    val text: String = "",
    val photoBase64: String = "",
    val audioBase64: String = "",
    val audioDurationSec: Int = 0,
    val replyToId: String = "",
    val replyToSenderName: String = "",
    val replyToText: String = "",
    val orderId: String = "",
    val orderNumber: String = "",
    val orderPartyName: String = "",
    val seenByUids: List<String> = emptyList(),
    val seenByNames: List<String> = emptyList(),
    @ServerTimestamp
    val createdAt: Timestamp? = null
) {
    fun resolvedRole(): StaffRole = StaffRole.fromRaw(senderRole)

    fun hasPhoto(): Boolean = photoBase64.isNotBlank()

    fun hasAudio(): Boolean = audioBase64.isNotBlank()

    fun hasReply(): Boolean = replyToId.isNotBlank() && (replyToText.isNotBlank() || replyToSenderName.isNotBlank())

    fun isOrderChatMessage(): Boolean = orderId.isNotBlank()

    fun isSeenBy(uid: String): Boolean = uid.isNotBlank() && seenByUids.contains(uid)

    fun isSeenByOthers(): Boolean = seenByUids.any { it.isNotBlank() && it != senderUid }

    fun isUnseenFor(currentUid: String): Boolean =
        currentUid.isNotBlank() && senderUid != currentUid && !isSeenBy(currentUid)

    fun seenViewerNames(): List<String> {
        val paired = seenByUids.mapIndexedNotNull { idx, uid ->
            if (uid.isBlank() || uid == senderUid) return@mapIndexedNotNull null
            seenByNames.getOrNull(idx)?.trim()?.takeIf { it.isNotEmpty() }
        }
        return paired.ifEmpty {
            seenByNames.map { it.trim() }.filter { it.isNotEmpty() && !it.equals(senderName.trim(), ignoreCase = true) }
        }.distinct()
    }

    fun createdMillis(): Long = createdAt?.toDate()?.time ?: 0L

    fun toFirestoreCreateMap(): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "senderUid" to senderUid,
            "senderEmail" to senderEmail,
            "senderName" to senderName,
            "senderRole" to senderRole,
            "text" to text,
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (photoBase64.isNotBlank()) {
            map["photoBase64"] = photoBase64
        }
        if (audioBase64.isNotBlank()) {
            map["audioBase64"] = audioBase64
            map["audioDurationSec"] = audioDurationSec.coerceIn(0, 120)
        }
        if (replyToId.isNotBlank()) {
            map["replyToId"] = replyToId
        }
        if (replyToSenderName.isNotBlank()) {
            map["replyToSenderName"] = replyToSenderName
        }
        if (replyToText.isNotBlank()) {
            map["replyToText"] = replyToText
        }
        if (orderId.isNotBlank()) {
            map["orderId"] = orderId.trim().take(128)
        }
        if (orderNumber.isNotBlank()) {
            map["orderNumber"] = orderNumber.trim().take(40)
        }
        if (orderPartyName.isNotBlank()) {
            map["orderPartyName"] = orderPartyName.trim().take(120)
        }
        return map
    }
}
