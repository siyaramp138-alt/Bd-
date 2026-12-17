package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessage
import com.example.data.ChatRepository
import com.example.data.StaffRole
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ChatUiState {
    data object Loading : ChatUiState
    data class Ready(
        val messages: List<ChatMessage>,
        val unreadCount: Int
    ) : ChatUiState
    data class Error(val message: String) : ChatUiState
}

/**
 * ViewModel powering the real-time BD Enterprises Team Chat Room across all authorized app users.
 */
class ChatViewModel(
    private val chatRepository: ChatRepository,
    private val currentUid: String,
    private val senderDisplayName: String,
    private val senderRole: StaffRole,
    appContext: Context
) : ViewModel() {

    private val prefs = appContext.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val seenKey = "last_seen_ms_$currentUid"

    private val _lastSeenMillis = MutableStateFlow(prefs.getLong(seenKey, 0L))
    private val _activeOrderId = MutableStateFlow<String?>(null)
    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val uiState: StateFlow<ChatUiState> = combine(
        chatRepository.observeMessages(),
        _lastSeenMillis
    ) { rawMessages, lastSeen ->
        val sorted = rawMessages.sortedWith(
            compareBy<ChatMessage> { it.createdAt ?: Timestamp.now() }
                .thenBy { it.id }
        )
        val unread = if (lastSeen <= 0L) {
            0
        } else {
            sorted.count { msg ->
                msg.senderUid != currentUid && msg.createdMillis() > lastSeen
            }
        }
        ChatUiState.Ready(
            messages = sorted,
            unreadCount = unread
        ) as ChatUiState
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing Team Chat messages", error)
            emit(
                ChatUiState.Error(
                    firestoreError?.message ?: error.message ?: "Unable to connect to Team Chat."
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ChatUiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val orderChatUiState: StateFlow<ChatUiState> = _activeOrderId
        .flatMapLatest { orderId ->
            if (orderId.isNullOrBlank()) {
                flowOf<ChatUiState>(ChatUiState.Ready(emptyList(), 0))
            } else {
                chatRepository.observeOrderMessages(orderId)
                    .map { raw ->
                        val sorted = raw.sortedWith(
                            compareBy<ChatMessage> { it.createdAt ?: Timestamp.now() }
                                .thenBy { it.id }
                        )
                        ChatUiState.Ready(messages = sorted, unreadCount = 0) as ChatUiState
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w(TAG, "Error observing Order Chat messages for $orderId", error)
                        emit(
                            ChatUiState.Error(
                                firestoreError?.message ?: error.message ?: "Unable to load Order Chat."
                            )
                        )
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ChatUiState.Loading
        )

    fun setActiveOrderChat(orderId: String?) {
        _activeOrderId.value = orderId?.takeIf { it.isNotBlank() }
    }

    init {
        // On very first install, seed lastSeenMillis to current time so historical messages don't all look unread.
        if (_lastSeenMillis.value <= 0L) {
            markAllRead()
        }
    }

    fun markAllRead(latestMessageMillis: Long = System.currentTimeMillis()) {
        val next = maxOf(System.currentTimeMillis(), latestMessageMillis)
        if (next > _lastSeenMillis.value) {
            _lastSeenMillis.value = next
            prefs.edit().putLong(seenKey, next).apply()
        }
    }

    fun sendMessage(
        text: String,
        photoBase64: String = "",
        audioBase64: String = "",
        audioDurationSec: Int = 0,
        replyTo: ChatMessage? = null,
        orderId: String = "",
        orderNumber: String = "",
        orderPartyName: String = "",
        onSent: () -> Unit = {}
    ) {
        if (_sending.value) return
        viewModelScope.launch {
            _sending.value = true
            val result = chatRepository.sendMessage(
                senderDisplayName = senderDisplayName,
                senderRole = senderRole,
                text = text,
                photoBase64 = photoBase64,
                audioBase64 = audioBase64,
                audioDurationSec = audioDurationSec,
                replyTo = replyTo,
                orderId = orderId,
                orderNumber = orderNumber,
                orderPartyName = orderPartyName
            )
            _sending.value = false
            result.onSuccess {
                markAllRead()
                onSent()
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Could not send message.")
            }
        }
    }

    fun setMessageSeen(message: ChatMessage, seen: Boolean) {
        viewModelScope.launch {
            val result = chatRepository.setMessageSeen(
                message = message,
                viewerDisplayName = senderDisplayName,
                seen = seen
            )
            result.onFailure { err ->
                _events.tryEmit(err.message ?: "Could not update seen status.")
            }
        }
    }

    fun setOrderMessagesSeen(
        messages: List<ChatMessage>,
        seen: Boolean,
        emitToast: Boolean = false
    ) {
        viewModelScope.launch {
            val result = chatRepository.setOrderMessagesSeen(
                messages = messages,
                viewerDisplayName = senderDisplayName,
                seen = seen
            )
            result.onSuccess { count ->
                if (emitToast && count > 0) {
                    _events.tryEmit(
                        if (seen) {
                            "Marked $count message${if (count == 1) "" else "s"} as Seen"
                        } else {
                            "Marked $count message${if (count == 1) "" else "s"} as Unseen"
                        }
                    )
                }
            }.onFailure { err ->
                if (emitToast) {
                    _events.tryEmit(err.message ?: "Could not update seen status.")
                }
            }
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            val result = chatRepository.deleteMessage(messageId)
            result.onFailure { err ->
                _events.tryEmit(err.message ?: "Could not delete message.")
            }
        }
    }

    companion object {
        private const val TAG = "ChatViewModel"
        private const val PREFS_NAME = "bd_ent_team_chat_prefs"
        private const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
