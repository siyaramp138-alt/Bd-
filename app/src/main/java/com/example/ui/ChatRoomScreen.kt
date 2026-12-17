package com.example.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppLanguage
import com.example.data.BdEntFormatter
import com.example.data.ChatMessage
import com.example.data.ChatVoiceHelper
import com.example.data.ChatVoicePlayer
import com.example.data.ChatVoiceRecorder
import com.example.data.LocalAppLanguage
import com.example.data.Order
import com.example.data.OrderPhotoHelper
import com.example.data.StaffRole
import com.example.data.bi
import com.example.data.biText
import com.example.data.localizedLabel
import com.example.ui.theme.LocalBdEntColors
import com.example.viewmodel.ChatUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val AvatarPalette = listOf(
    Color(0xFF1D4ED8),
    Color(0xFF047857),
    Color(0xFFB45309),
    Color(0xFF6D28D9),
    Color(0xFFBE123C),
    Color(0xFF0E7490)
)

private val WaveformBarHeights = listOf(8, 14, 10, 20, 16, 12, 22, 18, 11, 16, 22, 15, 10, 19, 14, 9, 15, 10)

private fun senderAvatarColor(key: String): Color {
    val idx = (key.hashCode() and 0x7FFFFFFF) % AvatarPalette.size
    return AvatarPalette[idx]
}

private fun formatChatTime(millis: Long): String {
    if (millis <= 0L) return ""
    return SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date(millis))
}

private fun chatDayBucketKey(millis: Long): String {
    if (millis <= 0L) return ""
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
}

private fun formatChatDayHeader(millis: Long, lang: AppLanguage): String {
    if (millis <= 0L) return biText(lang, "Today", "आज")
    val msgCal = Calendar.getInstance().apply { timeInMillis = millis }
    val today = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        msgCal.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            msgCal.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) ->
            biText(lang, "Today", "आज")
        msgCal.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
            msgCal.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR) ->
            biText(lang, "Yesterday", "कल")
        else -> SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(millis))
    }
}

private enum class OrderChatSeenFilter {
    ALL,
    UNSEEN,
    SEEN
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    uiState: ChatUiState,
    currentUid: String,
    isAdmin: Boolean,
    isSending: Boolean,
    snackbarHostState: SnackbarHostState,
    focusedOrder: Order? = null,
    onMarkRead: (Long) -> Unit,
    onSetMessageSeen: (ChatMessage, Boolean) -> Unit = { _, _ -> },
    onSetAllMessagesSeen: (List<ChatMessage>, Boolean) -> Unit = { _, _ -> },
    onSendMessage: (
        text: String,
        photoBase64: String,
        audioBase64: String,
        audioDurationSec: Int,
        replyTo: ChatMessage?,
        onSent: () -> Unit
    ) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onSnackbarMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val semantic = LocalBdEntColors.current
    val lang = LocalAppLanguage.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val voiceRecorder = remember(context) { ChatVoiceRecorder(context.applicationContext) }
    val voicePlayer = remember { ChatVoicePlayer() }

    var draftText by remember { mutableStateOf("") }
    var draftPhotoBase64 by remember { mutableStateOf("") }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var isEncodingVoice by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var playbackPositionMs by remember { mutableIntStateOf(0) }
    var playbackDurationMs by remember { mutableIntStateOf(0) }
    var replyingTo by remember { mutableStateOf<ChatMessage?>(null) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var seenFilter by remember(focusedOrder?.id) { mutableStateOf(OrderChatSeenFilter.ALL) }
    var manualUnseenOverride by remember(focusedOrder?.id) { mutableStateOf(false) }
    var pendingDeleteMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var fullscreenPhotoBase64 by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.cancel()
            voicePlayer.stop()
        }
    }

    fun startVoiceRecording() {
        voicePlayer.stop()
        playingMessageId = null
        voiceRecorder.start()
            .onSuccess {
                recordingSeconds = 0
                isRecordingVoice = true
            }
            .onFailure { err ->
                isRecordingVoice = false
                onSnackbarMessage(
                    err.message ?: biText(
                        lang,
                        "Unable to start microphone recording.",
                        "माइक्रोफोन रिकॉर्डिंग शुरू नहीं हो सकी।"
                    )
                )
            }
    }

    fun cancelVoiceRecording() {
        voiceRecorder.cancel()
        isRecordingVoice = false
        recordingSeconds = 0
    }

    fun stopAndSendVoiceRecording() {
        if (!isRecordingVoice || isEncodingVoice) return
        isRecordingVoice = false
        isEncodingVoice = true
        val targetReply = replyingTo
        coroutineScope.launch {
            voiceRecorder.stopAndEncode()
                .onSuccess { clip ->
                    onSendMessage(
                        "",
                        "",
                        clip.base64,
                        clip.durationSec,
                        targetReply
                    ) {
                        replyingTo = null
                    }
                }
                .onFailure { err ->
                    onSnackbarMessage(
                        err.message ?: biText(
                            lang,
                            "Voice recording was too short. Please try again.",
                            "वॉइस रिकॉर्डिंग बहुत छोटी थी, कृपया फिर से रिकॉर्ड करें।"
                        )
                    )
                }
            recordingSeconds = 0
            isEncodingVoice = false
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecording()
        } else {
            onSnackbarMessage(
                biText(
                    lang,
                    "Microphone permission is required to record voice messages.",
                    "वॉइस मैसेज रिकॉर्ड करने के लिए माइक्रोफोन अनुमति आवश्यक है।"
                )
            )
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isProcessingPhoto = true
                OrderPhotoHelper.encodeUriToCompressedBase64(context, uri)
                    .onSuccess { encoded ->
                        draftPhotoBase64 = encoded
                    }
                    .onFailure { err ->
                        onSnackbarMessage(
                            err.message ?: biText(lang, "Unable to attach selected photo.", "चुनी गई फ़ोटो अटैच नहीं हो सकी।")
                        )
                    }
                isProcessingPhoto = false
            }
        }
    }

    // Recording timer ticker (auto-sends at MAX_VOICE_DURATION_SEC = 60s)
    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            while (isRecordingVoice && recordingSeconds < ChatVoiceHelper.MAX_VOICE_DURATION_SEC) {
                delay(1_000L)
                if (isRecordingVoice) {
                    recordingSeconds += 1
                    if (recordingSeconds >= ChatVoiceHelper.MAX_VOICE_DURATION_SEC) {
                        stopAndSendVoiceRecording()
                    }
                }
            }
        }
    }

    // Playback progress ticker
    LaunchedEffect(playingMessageId) {
        while (playingMessageId != null) {
            if (voicePlayer.isPlaying()) {
                playbackPositionMs = voicePlayer.currentPositionMs()
                val dur = voicePlayer.durationMs()
                if (dur > 0) playbackDurationMs = dur
            }
            delay(150L)
        }
    }

    fun toggleVoicePlayback(message: ChatMessage) {
        if (playingMessageId == message.id) {
            voicePlayer.stop()
            playingMessageId = null
            playbackPositionMs = 0
            playbackDurationMs = 0
            return
        }
        if (isRecordingVoice) cancelVoiceRecording()
        coroutineScope.launch {
            ChatVoiceHelper.writeBase64ToPlayableFile(context, message.id, message.audioBase64)
                .onSuccess { file ->
                    playingMessageId = message.id
                    playbackPositionMs = 0
                    playbackDurationMs = message.audioDurationSec * 1000
                    voicePlayer.play(
                        file = file,
                        messageId = message.id,
                        onPrepared = { dur ->
                            if (dur > 0) playbackDurationMs = dur
                        },
                        onCompleted = {
                            playingMessageId = null
                            playbackPositionMs = 0
                            playbackDurationMs = 0
                        },
                        onError = { msg ->
                            playingMessageId = null
                            playbackPositionMs = 0
                            playbackDurationMs = 0
                            onSnackbarMessage(msg)
                        }
                    )
                }
                .onFailure { err ->
                    onSnackbarMessage(
                        err.message ?: biText(lang, "Unable to play voice message.", "वॉइस मैसेज प्ले नहीं हो सका।")
                    )
                }
        }
    }

    val rawReadyMessages = (uiState as? ChatUiState.Ready)?.messages.orEmpty()
    val allMessages = remember(rawReadyMessages, focusedOrder?.id) {
        if (focusedOrder != null) {
            rawReadyMessages
        } else {
            rawReadyMessages.filter { !it.isOrderChatMessage() }
        }
    }
    val unseenMessagesCount = remember(allMessages, currentUid) {
        allMessages.count { msg ->
            if (msg.senderUid == currentUid) !msg.isSeenByOthers() else !msg.isSeenBy(currentUid)
        }
    }
    val seenMessagesCount = remember(allMessages, unseenMessagesCount) {
        (allMessages.size - unseenMessagesCount).coerceAtLeast(0)
    }
    val incomingUnseenCount = remember(allMessages, currentUid) {
        allMessages.count { it.isUnseenFor(currentUid) }
    }
    val incomingSeenCount = remember(allMessages, currentUid) {
        allMessages.count { it.senderUid != currentUid && it.isSeenBy(currentUid) }
    }
    val visibleMessages = remember(allMessages, searchQuery, seenFilter, focusedOrder?.id, currentUid) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        allMessages.filter { msg ->
            val matchesSearch = q.isEmpty() ||
                msg.text.lowercase(Locale.ROOT).contains(q) ||
                msg.senderName.lowercase(Locale.ROOT).contains(q)
            val isMsgSeen = if (msg.senderUid == currentUid) msg.isSeenByOthers() else msg.isSeenBy(currentUid)
            val matchesSeen = if (focusedOrder == null) {
                true
            } else {
                when (seenFilter) {
                    OrderChatSeenFilter.ALL -> true
                    OrderChatSeenFilter.UNSEEN -> !isMsgSeen
                    OrderChatSeenFilter.SEEN -> isMsgSeen
                }
            }
            matchesSearch && matchesSeen
        }
    }
    val participantCount = remember(allMessages) {
        allMessages.map { it.senderUid }.distinct().size
    }

    // Mark messages as read & auto-scroll to newest message when list updates
    LaunchedEffect(allMessages.size, focusedOrder?.id) {
        val latestTs = allMessages.lastOrNull()?.createdMillis() ?: System.currentTimeMillis()
        onMarkRead(latestTs)
        if (focusedOrder != null && !manualUnseenOverride) {
            val pendingToMarkSeen = allMessages.filter { it.isUnseenFor(currentUid) }
            if (pendingToMarkSeen.isNotEmpty()) {
                onSetAllMessagesSeen(pendingToMarkSeen, true)
            }
        }
        if (visibleMessages.isNotEmpty() && searchQuery.isBlank() && seenFilter == OrderChatSeenFilter.ALL) {
            listState.animateScrollToItem(visibleMessages.lastIndex)
        }
    }

    // Full-screen Photo Preview Dialog
    fullscreenPhotoBase64?.let { photoB64 ->
        val bmp = remember(photoB64) { OrderPhotoHelper.decodeBase64ToBitmap(photoB64) }
        if (bmp != null) {
            Dialog(
                onDismissRequest = { fullscreenPhotoBase64 = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.92f))
                        .clickable { fullscreenPhotoBase64 = null },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = bi("Chat photo preview", "चैट फ़ोटो प्रीव्यू"),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    )
                    IconButton(
                        onClick = { fullscreenPhotoBase64 = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(20.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = bi("Close photo", "फ़ोटो बंद करें"),
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }

    // Delete Confirmation Dialog
    pendingDeleteMsg?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMsg = null },
            title = { Text(bi("Delete message?", "मैसेज हटाएँ?")) },
            text = {
                Text(
                    bi(
                        "This message will be permanently removed for everyone in the Team Chat Room.",
                        "यह मैसेज टीम चैट रूम में सभी के लिए स्थायी रूप से हट जाएगा।"
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (playingMessageId == target.id) {
                            voicePlayer.stop()
                            playingMessageId = null
                        }
                        onDeleteMessage(target.id)
                        pendingDeleteMsg = null
                    },
                    modifier = Modifier.testTag("chat_confirm_delete_button")
                ) {
                    Text(
                        text = bi("Delete", "हटाएँ"),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMsg = null }) {
                    Text(bi("Cancel", "रद्द करें"))
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                semantic.heroStart,
                                semantic.heroEnd,
                                if (semantic.isDark) Color(0xFF1A7AD9) else IosPalette.SystemTeal
                            )
                        )
                    )
            ) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White,
                        actionIconContentColor = Color.White
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = bi("Back", "वापस")
                            )
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Forum,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = if (focusedOrder != null) {
                                        "${bi("Order Chat", "ऑर्डर चैट")} • ${focusedOrder.orderNumber}"
                                    } else {
                                        bi("Team Chat Room", "टीम चैट रूम")
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF4ADE80))
                                    )
                                    Text(
                                        text = if (focusedOrder != null) {
                                            "${focusedOrder.partyName} • ${BdEntFormatter.formatInr(focusedOrder.grandTotal, showDecimals = false)}"
                                        } else if (participantCount > 0) {
                                            bi(
                                                "BD Enterprises • Live ($participantCount active)",
                                                "BD Enterprises • लाइव ($participantCount सक्रिय)"
                                            )
                                        } else {
                                            bi("BD Enterprises • All App Users", "BD Enterprises • सभी ऐप यूज़र्स")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                searchExpanded = !searchExpanded
                                if (!searchExpanded) searchQuery = ""
                            },
                            modifier = Modifier.testTag("chat_search_toggle")
                        ) {
                            Icon(
                                imageVector = if (searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = bi("Search messages", "मैसेज खोजें")
                            )
                        }
                    }
                )

                if (focusedOrder != null) {
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 10.dp)
                            .testTag("order_chat_context_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${focusedOrder.partyName} (${focusedOrder.items.size} ${bi("items", "आइटम")})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subMeta = buildString {
                                    if (focusedOrder.orderLocation.isNotBlank()) append(focusedOrder.orderLocation)
                                    if (focusedOrder.transportName.isNotBlank()) {
                                        if (isNotEmpty()) append(" • ")
                                        append(focusedOrder.transportName)
                                    }
                                    if (isEmpty()) {
                                        append(BdEntFormatter.formatDate(focusedOrder.orderDateMillis))
                                    }
                                }
                                Text(
                                    text = subMeta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.82f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = focusedOrder.resolvedStatus().label.uppercase(Locale.ROOT),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Order Chat Seen / Unseen Filter & Quick Toggle Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val chipItems = listOf(
                            Triple(OrderChatSeenFilter.ALL, bi("All (${allMessages.size})", "सभी (${allMessages.size})"), "order_chat_filter_all"),
                            Triple(OrderChatSeenFilter.UNSEEN, bi("Unseen ($unseenMessagesCount)", "अनसीन ($unseenMessagesCount)"), "order_chat_filter_unseen"),
                            Triple(OrderChatSeenFilter.SEEN, bi("Seen ($seenMessagesCount)", "सीन ($seenMessagesCount)"), "order_chat_filter_seen")
                        )
                        chipItems.forEach { (filter, label, tag) ->
                            val selected = seenFilter == filter
                            Surface(
                                onClick = { seenFilter = filter },
                                shape = RoundedCornerShape(20.dp),
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.testTag(tag)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) semantic.heroStart else Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    maxLines = 1
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (incomingUnseenCount > 0 || incomingSeenCount > 0) {
                            val markAsSeenNext = incomingUnseenCount > 0
                            Surface(
                                onClick = {
                                    manualUnseenOverride = !markAsSeenNext
                                    onSetAllMessagesSeen(allMessages, markAsSeenNext)
                                },
                                shape = RoundedCornerShape(20.dp),
                                color = if (markAsSeenNext) Color(0xFF22C55E) else Color.White.copy(alpha = 0.22f),
                                modifier = Modifier.testTag("order_chat_toggle_all_seen_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (markAsSeenNext) Icons.Filled.DoneAll else Icons.Filled.VisibilityOff,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (markAsSeenNext) {
                                            bi("Mark Seen", "सीन करें")
                                        } else {
                                            bi("Mark Unseen", "अनसीन करें")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = searchExpanded) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = bi("Search messages or staff name...", "मैसेज या स्टाफ नाम खोजें..."),
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Color.White,
                            focusedBorderColor = Color.White.copy(alpha = 0.7f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                            focusedContainerColor = Color.White.copy(alpha = 0.12f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.08f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                            .testTag("chat_search_input")
                    )
                }
            }
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (focusedOrder != null) {
                    val quickOrderReplies = remember(lang) {
                        listOf(
                            biText(lang, "Packing Done", "पैकिंग हो गई"),
                            biText(lang, "Ready to Dispatch", "डिस्पैच के लिए तैयार"),
                            biText(lang, "Transport Sent", "ट्रांसपोर्ट भेज दिया"),
                            biText(lang, "Rate Confirmed", "रेट कन्फर्म हो गया"),
                            biText(lang, "Payment Received", "पेमेंट आ गया"),
                            biText(lang, "Urgent Dispatch", "अर्जेंट डिस्पैच")
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(quickOrderReplies) { replyChip ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        draftText = if (draftText.isBlank()) replyChip else "$draftText $replyChip".take(1000)
                                    },
                                    label = {
                                        Text(
                                            text = replyChip,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
                ChatComposerBar(
                    draftText = draftText,
                    onDraftTextChange = { if (it.length <= 1000) draftText = it },
                    draftPhotoBase64 = draftPhotoBase64,
                    isProcessingPhoto = isProcessingPhoto,
                    isRecordingVoice = isRecordingVoice,
                    isEncodingVoice = isEncodingVoice,
                    recordingSeconds = recordingSeconds,
                    isSending = isSending,
                    replyingTo = replyingTo,
                    onClearReply = { replyingTo = null },
                    onClearPhoto = { draftPhotoBase64 = "" },
                    onPickPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onStartVoiceRecord = {
                        if (ChatVoiceHelper.hasRecordAudioPermission(context)) {
                            startVoiceRecording()
                        } else {
                            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onCancelVoiceRecord = { cancelVoiceRecording() },
                    onSendVoiceRecord = { stopAndSendVoiceRecording() },
                    onSend = {
                        val textToSend = draftText.trim()
                        val photoToSend = draftPhotoBase64
                        if (textToSend.isEmpty() && photoToSend.isEmpty()) return@ChatComposerBar
                        val targetReply = replyingTo
                        onSendMessage(textToSend, photoToSend, "", 0, targetReply) {
                            draftText = ""
                            draftPhotoBase64 = ""
                            replyingTo = null
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            when (uiState) {
                ChatUiState.Loading -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(34.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = bi("Connecting to Team Chat...", "टीम चैट से कनेक्ट हो रहा है..."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is ChatUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = bi("Could not load Team Chat", "टीम चैट लोड नहीं हो सकी"),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = uiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                is ChatUiState.Ready -> {
                    if (visibleMessages.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateCard(
                                icon = Icons.Filled.Forum,
                                title = if (searchQuery.isNotBlank()) {
                                    bi("No matching messages", "कोई मिलते-जुलते मैसेज नहीं")
                                } else if (focusedOrder != null) {
                                    bi("Order Chat • ${focusedOrder.orderNumber}", "ऑर्डर चैट • ${focusedOrder.orderNumber}")
                                } else {
                                    bi("Welcome to Team Chat Room", "टीम चैट रूम में स्वागत है")
                                },
                                subtitle = if (searchQuery.isNotBlank()) {
                                    bi("Try another keyword or clear search.", "कोई अन्य शब्द खोजें या सर्च साफ़ करें।")
                                } else if (focusedOrder != null) {
                                    bi(
                                        "Send text, voice notes, or photos about ${focusedOrder.partyName}'s order. All staff updates stay saved right on this order.",
                                        "${focusedOrder.partyName} के इस ऑर्डर की पैकिंग, डिस्पैच, रेट या फ़ोटो की बात यहाँ करें। सभी अपडेट इसी ऑर्डर पर सेव रहेंगे।"
                                    )
                                } else {
                                    bi(
                                        "Send text, voice messages, or photos here. All authorized BD Enterprises Admins and Employees can chat together in real time.",
                                        "यहाँ टेक्स्ट, वॉइस मैसेज या फ़ोटो भेजें। सभी अधिकृत BD Enterprises एडमिन और कर्मचारी रियल-टाइम में आपस में बात कर सकते हैं।"
                                    )
                                }
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("chat_messages_list"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = visibleMessages,
                                key = { _, msg -> msg.id }
                            ) { index, msg ->
                                val prevMsg = visibleMessages.getOrNull(index - 1)
                                val showDayHeader = prevMsg == null ||
                                    chatDayBucketKey(prevMsg.createdMillis()) != chatDayBucketKey(msg.createdMillis())

                                if (showDayHeader) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ) {
                                            Text(
                                                text = formatChatDayHeader(msg.createdMillis(), lang),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                val isMine = msg.senderUid == currentUid
                                val canDelete = isAdmin || isMine
                                val isPlayingThis = playingMessageId == msg.id
                                val isSeenForDisplay = if (isMine) msg.isSeenByOthers() else msg.isSeenBy(currentUid)
                                ChatMessageBubbleRow(
                                    message = msg,
                                    isMine = isMine,
                                    isOrderChat = (focusedOrder != null),
                                    isSeen = isSeenForDisplay,
                                    seenByNames = msg.seenViewerNames(),
                                    canDelete = canDelete,
                                    isPlayingAudio = isPlayingThis,
                                    playbackPositionMs = if (isPlayingThis) playbackPositionMs else 0,
                                    playbackDurationMs = if (isPlayingThis) playbackDurationMs else (msg.audioDurationSec * 1000),
                                    onToggleAudio = { toggleVoicePlayback(msg) },
                                    onToggleSeen = { nextSeen ->
                                        if (!nextSeen) manualUnseenOverride = true
                                        onSetMessageSeen(msg, nextSeen)
                                    },
                                    onReply = { replyingTo = msg },
                                    onDelete = { pendingDeleteMsg = msg },
                                    onOpenPhoto = { fullscreenPhotoBase64 = msg.photoBase64 }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubbleRow(
    message: ChatMessage,
    isMine: Boolean,
    isOrderChat: Boolean = false,
    isSeen: Boolean = false,
    seenByNames: List<String> = emptyList(),
    canDelete: Boolean,
    isPlayingAudio: Boolean,
    playbackPositionMs: Int,
    playbackDurationMs: Int,
    onToggleAudio: () -> Unit,
    onToggleSeen: (Boolean) -> Unit = {},
    onReply: () -> Unit,
    onDelete: () -> Unit,
    onOpenPhoto: () -> Unit
) {
    val lang = LocalAppLanguage.current
    var menuExpanded by remember { mutableStateOf(false) }
    val photoBitmap = remember(message.photoBase64) {
        if (message.hasPhoto()) OrderPhotoHelper.decodeBase64ToBitmap(message.photoBase64) else null
    }
    val semantic = LocalBdEntColors.current
    val bubbleShape = if (isMine) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp)
    }
    val bubbleBg = if (isMine) {
        IosPalette.SystemBlue
    } else {
        semantic.glassFillStrong
    }
    val primaryTextColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (isMine) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
    val avatarColor = senderAvatarColor(message.senderEmail.ifBlank { message.senderName })

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isMine) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(avatarColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = message.senderName.trim().take(1).uppercase(Locale.ROOT).ifBlank { "S" },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = avatarColor
                )
            }
            Spacer(Modifier.width(8.dp))
        }

        Box(modifier = Modifier.widthIn(min = 120.dp, max = 300.dp)) {
            Surface(
                shape = bubbleShape,
                color = bubbleBg,
                border = if (isMine) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = if (isMine) 1.dp else 0.5.dp,
                modifier = Modifier
                    .clickable { menuExpanded = true }
                    .testTag("chat_bubble_${message.id}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!isMine) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = message.senderName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = avatarColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            val role = message.resolvedRole()
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (role == StaffRole.ADMIN) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            ) {
                                Text(
                                    text = role.localizedLabel(lang),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (role == StaffRole.ADMIN) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }

                    if (message.hasReply()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isMine) {
                                Color.White.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isMine) Color.White.copy(alpha = 0.3f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                if (message.replyToSenderName.isNotBlank()) {
                                    Text(
                                        text = message.replyToSenderName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (message.replyToText.isNotBlank()) {
                                    Text(
                                        text = message.replyToText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = secondaryTextColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (photoBitmap != null) {
                        Image(
                            bitmap = photoBitmap.asImageBitmap(),
                            contentDescription = bi("Attached chat photo", "अटैच की गई चैट फ़ोटो"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenPhoto)
                        )
                    }

                    if (message.hasAudio()) {
                        VoiceMessagePlayerRow(
                            messageId = message.id,
                            durationSec = message.audioDurationSec,
                            isMine = isMine,
                            isPlaying = isPlayingAudio,
                            positionMs = playbackPositionMs,
                            totalDurationMs = playbackDurationMs,
                            onTogglePlay = onToggleAudio
                        )
                    }

                    if (message.text.isNotBlank()) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = primaryTextColor
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isOrderChat) {
                            if (isMine) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSeen) Icons.Filled.DoneAll else Icons.Filled.Check,
                                        contentDescription = if (isSeen) bi("Seen", "सीन") else bi("Unseen", "अनसीन"),
                                        tint = if (isSeen) Color(0xFF7DD3FC) else secondaryTextColor.copy(alpha = 0.8f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    val seenLabel = if (isSeen) {
                                        val firstViewer = seenByNames.firstOrNull().orEmpty()
                                        if (firstViewer.isNotBlank()) {
                                            bi("Seen • $firstViewer", "सीन • $firstViewer")
                                        } else {
                                            bi("Seen", "सीन")
                                        }
                                    } else {
                                        bi("Unseen", "अनसीन")
                                    }
                                    Text(
                                        text = seenLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSeen) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSeen) Color(0xFFBAE6FD) else secondaryTextColor.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Surface(
                                    onClick = { onToggleSeen(!isSeen) },
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isSeen) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    } else {
                                        Color(0xFFFFF3E0)
                                    },
                                    modifier = Modifier.testTag("chat_seen_toggle_${message.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSeen) Icons.Filled.DoneAll else Icons.Filled.VisibilityOff,
                                            contentDescription = null,
                                            tint = if (isSeen) MaterialTheme.colorScheme.primary else Color(0xFFD97706),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = if (isSeen) bi("Seen", "सीन") else bi("Unseen", "अनसीन"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isSeen) MaterialTheme.colorScheme.primary else Color(0xFFB45309)
                                        )
                                    }
                                }
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatChatTime(message.createdMillis()),
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryTextColor
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = bi("Message options", "मैसेज विकल्प"),
                                tint = secondaryTextColor.copy(alpha = 0.7f),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text(bi("Reply", "जवाब दें")) },
                    leadingIcon = {
                        Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null)
                    },
                    onClick = {
                        menuExpanded = false
                        onReply()
                    }
                )
                if (isOrderChat && !isMine) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isSeen) {
                                    bi("Mark as Unseen", "अनसीन करें")
                                } else {
                                    bi("Mark as Seen", "सीन करें")
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isSeen) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleSeen(!isSeen)
                        }
                    )
                }
                if (canDelete) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = bi("Delete", "हटाएँ"),
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceMessagePlayerRow(
    messageId: String,
    durationSec: Int,
    isMine: Boolean,
    isPlaying: Boolean,
    positionMs: Int,
    totalDurationMs: Int,
    onTogglePlay: () -> Unit
) {
    val safeTotalMs = maxOf(totalDurationMs, durationSec * 1000, 1000)
    val progress = if (isPlaying) {
        (positionMs.toFloat() / safeTotalMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val playBtnBg = if (isMine) Color.White else MaterialTheme.colorScheme.primary
    val playIconTint = if (isMine) MaterialTheme.colorScheme.primary else Color.White
    val activeBarColor = if (isMine) Color.White else MaterialTheme.colorScheme.primary
    val inactiveBarColor = if (isMine) Color.White.copy(alpha = 0.38f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    val subTextColor = if (isMine) Color.White.copy(alpha = 0.88f) else MaterialTheme.colorScheme.onSurfaceVariant

    val displayDuration = if (isPlaying) {
        "${ChatVoiceHelper.formatDuration(positionMs / 1000)} / ${ChatVoiceHelper.formatDuration(safeTotalMs / 1000)}"
    } else {
        ChatVoiceHelper.formatDuration(maxOf(durationSec, safeTotalMs / 1000))
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isMine) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTogglePlay)
            .testTag("chat_voice_player_$messageId")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = onTogglePlay,
                shape = CircleShape,
                color = playBtnBg,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) {
                            bi("Stop voice message", "वॉइस मैसेज रोकें")
                        } else {
                            bi("Play voice message", "वॉइस मैसेज चलाएँ")
                        },
                        tint = playIconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WaveformBarHeights.forEachIndexed { idx, heightDp ->
                        val barProgress = (idx + 1).toFloat() / WaveformBarHeights.size.toFloat()
                        val filled = isPlaying && barProgress <= progress + 0.04f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(heightDp.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (filled) activeBarColor else inactiveBarColor)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = null,
                            tint = subTextColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = bi("Voice note", "वॉइस मैसेज"),
                            style = MaterialTheme.typography.labelSmall,
                            color = subTextColor
                        )
                    }
                    Text(
                        text = displayDuration,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = subTextColor
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatComposerBar(
    draftText: String,
    onDraftTextChange: (String) -> Unit,
    draftPhotoBase64: String,
    isProcessingPhoto: Boolean,
    isRecordingVoice: Boolean,
    isEncodingVoice: Boolean,
    recordingSeconds: Int,
    isSending: Boolean,
    replyingTo: ChatMessage?,
    onClearReply: () -> Unit,
    onClearPhoto: () -> Unit,
    onPickPhoto: () -> Unit,
    onStartVoiceRecord: () -> Unit,
    onCancelVoiceRecord: () -> Unit,
    onSendVoiceRecord: () -> Unit,
    onSend: () -> Unit
) {
    val semantic = LocalBdEntColors.current
    val draftBitmap = remember(draftPhotoBase64) {
        if (draftPhotoBase64.isNotBlank()) OrderPhotoHelper.decodeBase64ToBitmap(draftPhotoBase64) else null
    }
    val hasTextOrPhoto = draftText.trim().isNotEmpty() || draftPhotoBase64.isNotBlank()
    val canSend = !isSending && !isProcessingPhoto && !isEncodingVoice && hasTextOrPhoto

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (replyingTo != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bi("Replying to ${replyingTo.senderName}", "${replyingTo.senderName} को जवाब"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = replyingTo.text.ifBlank {
                                    when {
                                        replyingTo.hasAudio() -> bi(
                                            "Voice message (${ChatVoiceHelper.formatDuration(replyingTo.audioDurationSec)})",
                                            "वॉइस मैसेज (${ChatVoiceHelper.formatDuration(replyingTo.audioDurationSec)})"
                                        )
                                        else -> bi("[Photo]", "[फ़ोटो]")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onClearReply, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = bi("Cancel reply", "जवाब रद्द करें"),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (draftBitmap != null || isProcessingPhoto) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    if (isProcessingPhoto) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text(
                            text = bi("Preparing photo...", "फ़ोटो तैयार हो रही है..."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (draftBitmap != null) {
                        Image(
                            bitmap = draftBitmap.asImageBitmap(),
                            contentDescription = bi("Selected photo preview", "चुनी गई फ़ोटो"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = bi("Photo attached", "फ़ोटो अटैच है"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onClearPhoto, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = bi("Remove photo", "फ़ोटो हटाएँ"),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (isRecordingVoice || isEncodingVoice) {
                val pulseTransition = rememberInfiniteTransition(label = "voice_pulse")
                val dotAlpha by pulseTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 0.25f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 550),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "dot_alpha"
                )
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = semantic.dangerContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_voice_recording_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(
                            onClick = onCancelVoiceRecord,
                            enabled = !isEncodingVoice,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("chat_voice_cancel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = bi("Cancel voice recording", "वॉइस रिकॉर्डिंग रद्द करें"),
                                tint = semantic.danger
                            )
                        }

                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .alpha(if (isEncodingVoice) 1f else dotAlpha)
                                    .clip(CircleShape)
                                    .background(semantic.danger)
                            )
                            Column {
                                Text(
                                    text = if (isEncodingVoice) {
                                        bi("Sending voice note...", "वॉइस मैसेज भेजा जा रहा है...")
                                    } else {
                                        bi("Recording voice...", "वॉइस रिकॉर्ड हो रही है...")
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.danger
                                )
                                Text(
                                    text = "${ChatVoiceHelper.formatDuration(recordingSeconds)} / ${ChatVoiceHelper.formatDuration(ChatVoiceHelper.MAX_VOICE_DURATION_SEC)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            onClick = onSendVoiceRecord,
                            enabled = !isEncodingVoice && !isSending,
                            shape = CircleShape,
                            color = semantic.success,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_voice_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isEncodingVoice || isSending) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = bi("Send voice message", "वॉइस मैसेज भेजें"),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onPickPhoto,
                        enabled = !isSending && !isProcessingPhoto,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_attach_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Image,
                            contentDescription = bi("Attach photo", "फ़ोटो जोड़ें"),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedTextField(
                        value = draftText,
                        onValueChange = onDraftTextChange,
                        placeholder = {
                            Text(
                                text = bi("Type a message...", "मैसेज लिखें..."),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )

                    if (hasTextOrPhoto) {
                        Surface(
                            onClick = onSend,
                            enabled = canSend,
                            shape = CircleShape,
                            color = if (canSend) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSending) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = bi("Send message", "मैसेज भेजें"),
                                        tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            onClick = onStartVoiceRecord,
                            enabled = !isSending && !isProcessingPhoto,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_mic_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = bi("Record voice message", "वॉइस मैसेज रिकॉर्ड करें"),
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
