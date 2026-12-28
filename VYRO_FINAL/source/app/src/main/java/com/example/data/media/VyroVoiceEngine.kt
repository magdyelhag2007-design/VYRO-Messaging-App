package com.example.data.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import com.example.core.VyroMediaConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class VoiceRecordingState(
    val isRecording: Boolean = false,
    val elapsedSec: Long = 0L,
    val amplitudes: List<Float> = emptyList(),
    val completedFile: File? = null,
    val completedDurationSec: Long = 0L,
    val error: String? = null
)

data class VoicePlaybackState(
    val activeKey: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0
)

/**
 * Real Android MediaRecorder (AAC .m4a) engine with live amplitude sampling,
 * cancel/delete cleanup, max duration guard, and safe release.
 */
class VyroVoiceRecorder(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startTimeMs: Long = 0L
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(VoiceRecordingState())
    val state: StateFlow<VoiceRecordingState> = _state.asStateFlow()

    fun startRecording() {
        stopInternal(deleteFile = true)
        if (VyroMediaEngine.availableDiskBytes(context) < VyroMediaConfig.MIN_FREE_DISK_BYTES) {
            _state.value = VoiceRecordingState(error = "Low storage space")
            return
        }
        val outFile = File(
            VyroMediaEngine.voiceCacheDir(context),
            "voice_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.m4a"
        )
        try {
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(24000)
                setAudioEncodingBitRate(48000)
                setMaxDuration((VyroMediaConfig.MAX_VOICE_DURATION_SEC * 1000L).toInt())
                setOutputFile(outFile.absolutePath)
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                        stopRecording()
                    }
                }
                prepare()
                start()
            }
            recorder = rec
            currentFile = outFile
            startTimeMs = System.currentTimeMillis()
            _state.value = VoiceRecordingState(isRecording = true, elapsedSec = 0L, amplitudes = emptyList())

            tickerJob?.cancel()
            tickerJob = scope.launch {
                while (isActive && recorder != null) {
                    delay(180L)
                    val elapsed = ((System.currentTimeMillis() - startTimeMs) / 1000L)
                        .coerceAtMost(VyroMediaConfig.MAX_VOICE_DURATION_SEC)
                    val ampRaw = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    val normalized = (ampRaw / 18000f).coerceIn(0.08f, 1f)
                    val nextBars = (_state.value.amplitudes + normalized).takeLast(28)
                    _state.value = _state.value.copy(elapsedSec = elapsed, amplitudes = nextBars)
                }
            }
        } catch (e: Exception) {
            VyroMediaEngine.deleteTempFile(outFile)
            releaseRecorderOnly()
            _state.value = VoiceRecordingState(error = e.localizedMessage ?: "Unable to start microphone")
        }
    }

    fun stopRecording() {
        tickerJob?.cancel()
        val file = currentFile
        val elapsed = ((System.currentTimeMillis() - startTimeMs) / 1000L).coerceAtLeast(1L)
        val stoppedOk = try {
            recorder?.stop()
            true
        } catch (_: Exception) {
            false
        }
        releaseRecorderOnly()
        if (stoppedOk && file != null && file.exists() && file.length() > 0L) {
            _state.value = _state.value.copy(
                isRecording = false,
                completedFile = file,
                completedDurationSec = elapsed,
                error = null
            )
        } else {
            VyroMediaEngine.deleteTempFile(file)
            currentFile = null
            _state.value = VoiceRecordingState(error = "Recording was too short or failed")
        }
    }

    fun cancelAndDiscard() {
        stopInternal(deleteFile = true)
        _state.value = VoiceRecordingState()
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    private fun stopInternal(deleteFile: Boolean) {
        tickerJob?.cancel()
        runCatching { recorder?.stop() }
        releaseRecorderOnly()
        if (deleteFile) {
            VyroMediaEngine.deleteTempFile(currentFile)
            VyroMediaEngine.deleteTempFile(_state.value.completedFile)
            currentFile = null
        }
    }

    private fun releaseRecorderOnly() {
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
    }

    fun release() {
        stopInternal(deleteFile = false)
    }
}

/**
 * Single-active MediaPlayer controller ensuring starting one voice message stops any previous one,
 * with live seekbar progress updates and strict resource cleanup.
 */
object VyroVoicePlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(VoicePlaybackState())
    val state: StateFlow<VoicePlaybackState> = _state.asStateFlow()

    fun togglePlay(key: String, file: File) {
        val current = _state.value
        if (current.activeKey == key && mediaPlayer != null) {
            if (current.isPlaying) {
                runCatching { mediaPlayer?.pause() }
                progressJob?.cancel()
                _state.value = current.copy(isPlaying = false)
            } else {
                runCatching { mediaPlayer?.start() }
                _state.value = current.copy(isPlaying = true)
                startProgressLoop()
            }
            return
        }

        stop()
        if (!file.exists() || file.length() <= 0L) return
        try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    progressJob?.cancel()
                    _state.value = _state.value.copy(isPlaying = false, positionMs = 0)
                    runCatching { seekTo(0) }
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    true
                }
                start()
            }
            mediaPlayer = mp
            _state.value = VoicePlaybackState(
                activeKey = key,
                isPlaying = true,
                positionMs = 0,
                durationMs = mp.duration.coerceAtLeast(1)
            )
            startProgressLoop()
        } catch (_: Exception) {
            stop()
        }
    }

    fun seekTo(key: String, positionMs: Int) {
        if (_state.value.activeKey != key) return
        val mp = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0, mp.duration.coerceAtLeast(0))
        runCatching { mp.seekTo(clamped) }
        _state.value = _state.value.copy(positionMs = clamped)
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive && mediaPlayer != null && _state.value.isPlaying) {
                val mp = mediaPlayer ?: break
                val pos = runCatching { mp.currentPosition }.getOrDefault(0)
                val dur = runCatching { mp.duration }.getOrDefault(_state.value.durationMs)
                _state.value = _state.value.copy(positionMs = pos, durationMs = dur.coerceAtLeast(1))
                delay(120L)
            }
        }
    }

    fun stop() {
        progressJob?.cancel()
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.reset() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        _state.value = VoicePlaybackState()
    }
}
