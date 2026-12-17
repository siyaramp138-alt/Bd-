package com.example.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Result of stopping a voice message recording.
 */
data class RecordedVoiceClip(
    val base64: String,
    val durationSec: Int
)

/**
 * Helper for real Android microphone voice recording (AAC/M4A) and playback in Team Chat Room.
 * Uses compact 24 kbps mono AAC so a 60-second voice note stays around ~240 KB Base64
 * (safely inside Firestore's 450,000-char voice field limit).
 */
object ChatVoiceHelper {
    const val MAX_VOICE_DURATION_SEC = 60
    const val MAX_AUDIO_BASE64_CHARS = 440_000

    fun hasRecordAudioPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun formatDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return "%d:%02d".format(mins, secs)
    }

    suspend fun writeBase64ToPlayableFile(
        context: Context,
        messageId: String,
        audioBase64: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "voice_playback").apply { mkdirs() }
            val safeId = messageId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { UUID.randomUUID().toString() }
            val file = File(dir, "$safeId.m4a")
            if (!file.exists() || file.length() == 0L) {
                val bytes = Base64.decode(audioBase64, Base64.DEFAULT)
                require(bytes.isNotEmpty()) { "Voice message audio is empty." }
                file.writeBytes(bytes)
            }
            file
        }
    }
}

/**
 * Lightweight MediaRecorder wrapper owned by ChatRoomScreen's lifecycle.
 */
class ChatVoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    fun start(): Result<Unit> {
        cancel()
        return runCatching {
            val dir = File(context.cacheDir, "voice_notes").apply { mkdirs() }
            val file = File(dir, "voice_${UUID.randomUUID()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioChannels(1)
            mr.setAudioSamplingRate(16_000)
            mr.setAudioEncodingBitRate(24_000)
            mr.setMaxDuration(ChatVoiceHelper.MAX_VOICE_DURATION_SEC * 1000)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            outputFile = file
            startedAtMs = System.currentTimeMillis()
        }.onFailure {
            cancel()
        }
    }

    suspend fun stopAndEncode(): Result<RecordedVoiceClip> {
        val mr = recorder
        val file = outputFile
        val elapsedSec = (((System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L) + 500L) / 1000L)
            .toInt()
            .coerceIn(1, ChatVoiceHelper.MAX_VOICE_DURATION_SEC)
        recorder = null
        outputFile = null
        startedAtMs = 0L

        return withContext(Dispatchers.IO) {
            try {
                runCatching {
                    require(mr != null && file != null) { "No active recording." }
                    try {
                        mr.stop()
                    } catch (e: RuntimeException) {
                        throw IllegalStateException("Recording was too short. Hold or record for at least 1 second.", e)
                    } finally {
                        runCatching { mr.reset() }
                        runCatching { mr.release() }
                    }
                    require(file.exists() && file.length() > 0L) {
                        "Recorded voice note is empty."
                    }
                    val encoded = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                    require(encoded.isNotBlank() && encoded.length <= ChatVoiceHelper.MAX_AUDIO_BASE64_CHARS) {
                        "Voice message is too large to send. Please keep it under 60 seconds."
                    }
                    RecordedVoiceClip(base64 = encoded, durationSec = elapsedSec)
                }
            } finally {
                runCatching { file?.delete() }
            }
        }
    }

    fun cancel() {
        val mr = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        startedAtMs = 0L
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.reset() }
            runCatching { mr.release() }
        }
        runCatching { file?.delete() }
    }
}

/**
 * Lightweight MediaPlayer wrapper for playing voice messages inside ChatRoomScreen.
 */
class ChatVoicePlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var activeMessageId: String? = null

    fun currentPlayingId(): String? = activeMessageId

    fun isPlaying(): Boolean = runCatching { mediaPlayer?.isPlaying == true }.getOrDefault(false)

    fun currentPositionMs(): Int = runCatching { mediaPlayer?.currentPosition ?: 0 }.getOrDefault(0)

    fun durationMs(): Int = runCatching { mediaPlayer?.duration ?: 0 }.getOrDefault(0)

    fun play(
        file: File,
        messageId: String,
        onPrepared: (durationMs: Int) -> Unit,
        onCompleted: () -> Unit,
        onError: (String) -> Unit
    ) {
        stop()
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnPreparedListener { player ->
                    player.start()
                    onPrepared(player.duration.coerceAtLeast(0))
                }
                setOnCompletionListener {
                    stop()
                    onCompleted()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onError("Unable to play this voice message.")
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
            activeMessageId = messageId
        } catch (e: Exception) {
            stop()
            onError(e.message ?: "Unable to play this voice message.")
        }
    }

    fun stop() {
        val mp = mediaPlayer
        mediaPlayer = null
        activeMessageId = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }
}
