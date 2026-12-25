package com.example.data.direct

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID

data class VoiceRecordingState(
    val recording: Boolean = false,
    val paused: Boolean = false,
    val durationMs: Long = 0L,
    val amplitudes: List<Float> = emptyList(),
    val outputFilePath: String? = null,
    val error: String? = null
)

data class VoicePlaybackState(
    val playingMessageId: String? = null,
    val playing: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val speed: Float = 1.0f
)

class DirectVoiceRecorder(private val appContext: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var activeFile: File? = null
    private var accumulatedMs: Long = 0L
    private var segmentStartMs: Long = 0L

    private val _recordingState = MutableStateFlow(VoiceRecordingState())
    val recordingState: StateFlow<VoiceRecordingState> = _recordingState.asStateFlow()

    private val _playbackState = MutableStateFlow(VoicePlaybackState())
    val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

    private val voiceDir: File
        get() = File(appContext.filesDir, "direct_voice").apply { mkdirs() }

    @Suppress("DEPRECATION")
    fun startRecording(): Result<Unit> {
        stopPlayback()
        releaseRecorder()
        return runCatching {
            val file = File(voiceDir, "voice_${UUID.randomUUID()}.m4a")
            activeFile = file
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(48_000)
                setAudioSamplingRate(22_050)
                setMaxDuration(90_000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            accumulatedMs = 0L
            segmentStartMs = System.currentTimeMillis()
            _recordingState.value = VoiceRecordingState(
                recording = true,
                paused = false,
                durationMs = 0L,
                amplitudes = emptyList(),
                outputFilePath = file.absolutePath
            )
        }.onFailure { err ->
            releaseRecorder()
            _recordingState.value = VoiceRecordingState(error = err.message ?: "Microphone unavailable.")
        }
    }

    fun sampleAmplitude() {
        val current = _recordingState.value
        if (!current.recording || current.paused) return
        val rec = recorder ?: return
        val amp = runCatching { (rec.maxAmplitude / 32767f).coerceIn(0.08f, 1.0f) }.getOrDefault(0.12f)
        val elapsed = accumulatedMs + (System.currentTimeMillis() - segmentStartMs)
        val updated = (current.amplitudes + amp).takeLast(36)
        _recordingState.value = current.copy(durationMs = elapsed, amplitudes = updated)
    }

    fun togglePauseResume() {
        val rec = recorder ?: return
        val current = _recordingState.value
        if (!current.recording) return
        runCatching {
            if (current.paused) {
                rec.resume()
                segmentStartMs = System.currentTimeMillis()
                _recordingState.value = current.copy(paused = false)
            } else {
                accumulatedMs += (System.currentTimeMillis() - segmentStartMs)
                rec.pause()
                _recordingState.value = current.copy(paused = true, durationMs = accumulatedMs)
            }
        }
    }

    fun finishRecordingForPreview(): File? {
        val current = _recordingState.value
        val total = if (current.paused) accumulatedMs else accumulatedMs + (System.currentTimeMillis() - segmentStartMs)
        runCatching { recorder?.stop() }
        releaseRecorder()
        val file = activeFile
        _recordingState.value = current.copy(
            recording = false,
            paused = false,
            durationMs = total.coerceAtLeast(300L),
            outputFilePath = file?.takeIf { it.exists() && it.length() > 0L }?.absolutePath
        )
        return file?.takeIf { it.exists() && it.length() > 0L }
    }

    fun cancelRecording() {
        runCatching { recorder?.stop() }
        releaseRecorder()
        activeFile?.delete()
        activeFile = null
        accumulatedMs = 0L
        _recordingState.value = VoiceRecordingState()
    }

    fun clearPreview() {
        activeFile?.delete()
        activeFile = null
        _recordingState.value = VoiceRecordingState()
    }

    fun encodeVoiceBase64(file: File, maxBytes: Int = 550_000): String? {
        if (!file.exists() || file.length() > maxBytes) return null
        return runCatching {
            Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        }.getOrNull()
    }

    fun materializeBase64ToCache(messageId: String, base64: String): File? {
        if (base64.isBlank()) return null
        return runCatching {
            val file = File(voiceDir, "cache_${messageId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.m4a")
            if (!file.exists()) {
                file.writeBytes(Base64.decode(base64, Base64.DEFAULT))
            }
            file
        }.getOrNull()
    }

    fun playFile(messageId: String, file: File) {
        val current = _playbackState.value
        if (current.playingMessageId == messageId && current.playing) {
            player?.pause()
            _playbackState.value = current.copy(playing = false)
            return
        }
        if (current.playingMessageId == messageId && !current.playing && player != null) {
            player?.start()
            _playbackState.value = current.copy(playing = true)
            return
        }
        stopPlayback()
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                playbackParams = playbackParams.setSpeed(current.speed)
                setOnCompletionListener {
                    _playbackState.value = _playbackState.value.copy(playing = false, positionMs = 0)
                }
                start()
            }
            player = mp
            _playbackState.value = VoicePlaybackState(
                playingMessageId = messageId,
                playing = true,
                positionMs = 0,
                durationMs = mp.duration.coerceAtLeast(1),
                speed = current.speed
            )
        }
    }

    fun seekTo(positionMs: Int) {
        runCatching {
            player?.seekTo(positionMs.coerceIn(0, _playbackState.value.durationMs))
            _playbackState.value = _playbackState.value.copy(positionMs = positionMs)
        }
    }

    fun cycleSpeed(): Float {
        val next = when (_playbackState.value.speed) {
            1.0f -> 1.25f
            1.25f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        runCatching {
            if (player?.isPlaying == true) {
                player?.playbackParams = player!!.playbackParams.setSpeed(next)
            }
        }
        _playbackState.value = _playbackState.value.copy(speed = next)
        return next
    }

    fun pollPlaybackPosition() {
        val mp = player ?: return
        val current = _playbackState.value
        if (current.playing) {
            runCatching {
                _playbackState.value = current.copy(
                    positionMs = mp.currentPosition,
                    durationMs = mp.duration.coerceAtLeast(1)
                )
            }
        }
    }

    fun stopPlayback() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        _playbackState.value = VoicePlaybackState(speed = _playbackState.value.speed)
    }

    fun releaseAll() {
        cancelRecording()
        stopPlayback()
    }

    private fun releaseRecorder() {
        runCatching { recorder?.release() }
        recorder = null
    }
}
