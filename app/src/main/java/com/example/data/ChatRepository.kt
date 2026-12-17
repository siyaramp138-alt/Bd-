package com.example.data

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.util.Locale
import java.util.UUID

/**
 * Primary repository for Team Chat & Order Chat messages powered by [PrimaryDataStore]
 * (Supabase PostgreSQL + atomic local persistence — ZERO Firebase Firestore limits).
 */
class ChatRepository(
    @Suppress("UNUSED_PARAMETER") private val db: FirebaseFirestore? = null,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = null,
        auth = Firebase.auth
    ) {
        PrimaryDataStore.ensureInitialized(context)
    }

    private fun requireSignedInUser(): Triple<String, String, String> {
        val user = auth.currentUser
            ?: throw IllegalStateException("User must be signed in with Google before using Team Chat.")
        val email = user.email?.trim()?.lowercase(Locale.ROOT).orEmpty()
        require(email.length >= 5) { "Verified email is required to send messages." }
        val fallbackName = user.displayName?.trim()?.take(120).orEmpty()
            .ifBlank { email.substringBefore("@").take(120) }
            .ifBlank { "Staff" }
        return Triple(user.uid, email, fallbackName)
    }

    fun observeMessages(): Flow<List<ChatMessage>> = flow {
        requireSignedInUser()
        emitAll(
            PrimaryDataStore.chatMessages.map { list ->
                list.sortedWith(
                    compareBy<ChatMessage> { it.createdMillis() }.thenBy { it.id }
                ).takeLast(150)
            }
        )
    }

    fun observeOrderMessages(orderId: String): Flow<List<ChatMessage>> = flow {
        requireSignedInUser()
        val cleanOrderId = orderId.trim().take(128)
        if (cleanOrderId.isEmpty()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            PrimaryDataStore.chatMessages.map { list ->
                list.filter { it.orderId == cleanOrderId }
                    .sortedWith(compareBy<ChatMessage> { it.createdMillis() }.thenBy { it.id })
            }
        )
    }

    suspend fun sendMessage(
        senderDisplayName: String,
        senderRole: StaffRole,
        text: String,
        photoBase64: String = "",
        audioBase64: String = "",
        audioDurationSec: Int = 0,
        replyTo: ChatMessage? = null,
        orderId: String = "",
        orderNumber: String = "",
        orderPartyName: String = ""
    ): Result<String> {
        val messageId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        return try {
            val (uid, email, fallbackName) = requireSignedInUser()
            val cleanText = text.trim().take(1000)
            val cleanPhoto = photoBase64.trim()
            val cleanAudio = audioBase64.trim()
            val cleanDuration = audioDurationSec.coerceIn(0, 120)
            require(cleanText.isNotEmpty() || cleanPhoto.isNotEmpty() || cleanAudio.isNotEmpty()) {
                "Message cannot be empty."
            }
            require(cleanPhoto.length <= 400_000) {
                "Attached photo is too large to send."
            }
            require(cleanAudio.length <= 450_000) {
                "Voice message is too large to send."
            }
            val cleanName = senderDisplayName.trim().ifBlank { fallbackName }.take(120)
            val cleanReplyId = replyTo?.id?.trim()?.take(128).orEmpty()
            val cleanReplySender = replyTo?.senderName?.trim()?.take(120).orEmpty()
            val cleanReplyText = replyTo?.let { target ->
                val snippet = target.text.trim().ifBlank {
                    when {
                        target.hasAudio() -> "[Voice message ${ChatVoiceHelper.formatDuration(target.audioDurationSec)}]"
                        target.hasPhoto() -> "[Photo]"
                        else -> ""
                    }
                }
                snippet.take(200)
            }.orEmpty()

            val msg = ChatMessage(
                id = messageId,
                senderUid = uid,
                senderEmail = email,
                senderName = cleanName,
                senderRole = senderRole.name,
                text = cleanText,
                photoBase64 = cleanPhoto,
                audioBase64 = cleanAudio,
                audioDurationSec = cleanDuration,
                replyToId = cleanReplyId,
                replyToSenderName = cleanReplySender,
                replyToText = cleanReplyText,
                orderId = orderId.trim().take(128),
                orderNumber = orderNumber.trim().take(40),
                orderPartyName = orderPartyName.trim().take(120),
                createdAt = Timestamp.now()
            )
            PrimaryDataStore.upsertChatMessages(listOf(msg))
            Result.success(messageId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setMessageSeen(
        message: ChatMessage,
        viewerDisplayName: String,
        seen: Boolean
    ): Result<Unit> = try {
        val (uid, _, fallbackName) = requireSignedInUser()
        require(message.id.isNotBlank()) { "Message ID is required." }
        val cleanName = viewerDisplayName.trim().ifBlank { fallbackName }.take(120)
        val entries = linkedMapOf<String, String>()
        message.seenByUids.forEachIndexed { idx, existingUid ->
            val trimmedUid = existingUid.trim()
            if (trimmedUid.isNotEmpty()) {
                entries[trimmedUid] = message.seenByNames.getOrNull(idx)?.trim().orEmpty().ifBlank { "Staff" }
            }
        }
        if (seen) {
            entries[uid] = cleanName
        } else {
            entries.remove(uid)
        }
        val bounded = entries.entries.toList().takeLast(50)
        val updated = message.copy(
            seenByUids = bounded.map { it.key },
            seenByNames = bounded.map { it.value.take(120) }
        )
        PrimaryDataStore.upsertChatMessages(listOf(updated), isSeenUpdate = true)
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun setOrderMessagesSeen(
        messages: List<ChatMessage>,
        viewerDisplayName: String,
        seen: Boolean
    ): Result<Int> = try {
        val (uid, _, fallbackName) = requireSignedInUser()
        val cleanName = viewerDisplayName.trim().ifBlank { fallbackName }.take(120)
        val targets = messages.filter { msg ->
            msg.id.isNotBlank() &&
                msg.senderUid != uid &&
                (if (seen) !msg.isSeenBy(uid) else msg.isSeenBy(uid))
        }
        if (targets.isEmpty()) {
            Result.success(0)
        } else {
            val updatedList = targets.map { msg ->
                val entries = linkedMapOf<String, String>()
                msg.seenByUids.forEachIndexed { idx, existingUid ->
                    val trimmedUid = existingUid.trim()
                    if (trimmedUid.isNotEmpty()) {
                        entries[trimmedUid] = msg.seenByNames.getOrNull(idx)?.trim().orEmpty().ifBlank { "Staff" }
                    }
                }
                if (seen) {
                    entries[uid] = cleanName
                } else {
                    entries.remove(uid)
                }
                val bounded = entries.entries.toList().takeLast(50)
                msg.copy(
                    seenByUids = bounded.map { it.key },
                    seenByNames = bounded.map { it.value.take(120) }
                )
            }
            PrimaryDataStore.upsertChatMessages(updatedList, isSeenUpdate = true)
            Result.success(updatedList.size)
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteMessage(messageId: String): Result<Unit> = try {
        requireSignedInUser()
        require(messageId.isNotBlank()) { "Message ID is required." }
        PrimaryDataStore.deleteChatMessage(messageId)
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }
}
