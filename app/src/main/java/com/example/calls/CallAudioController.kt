package com.example.calls

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Manages call audio routing (earpiece vs speakerphone), audio focus, and incoming ringtone/vibration.
 * Restores previous device state safely when a call ends.
 */
class CallAudioController(private val context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var previousMode: Int = AudioManager.MODE_NORMAL
    private var previousSpeakerOn: Boolean = false
    private var audioFocusRequest: AudioFocusRequest? = null
    private var ringtone: Ringtone? = null
    private var isAcquired: Boolean = false

    @Suppress("DEPRECATION")
    fun acquireCallAudio(defaultSpeakerOn: Boolean) {
        val am = audioManager ?: return
        if (!isAcquired) {
            previousMode = am.mode
            previousSpeakerOn = am.isSpeakerphoneOn
            isAcquired = true
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener {}
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                am.requestAudioFocus(null, AudioManager.STREAM_VOICE_CALL, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            }
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            setSpeakerphoneEnabled(defaultSpeakerOn)
        } catch (_: Exception) {
            // Best-effort audio routing; avoid crashing on restricted vendor devices.
        }
    }

    @Suppress("DEPRECATION")
    fun setSpeakerphoneEnabled(enabled: Boolean) {
        val am = audioManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = am.availableCommunicationDevices
                val targetType = if (enabled) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                } else {
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val match = devices.firstOrNull { it.type == targetType }
                if (match != null) {
                    am.setCommunicationDevice(match)
                } else {
                    am.isSpeakerphoneOn = enabled
                }
            } else {
                am.isSpeakerphoneOn = enabled
            }
        } catch (_: Exception) {
            // Ignore audio routing errors on emulators without telephony hardware.
        }
    }

    fun startRinging() {
        stopRinging()
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ringtone = RingtoneManager.getRingtone(context, uri)?.apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    isLooping = true
                }
                play()
            }
            vibratePulse()
        } catch (_: Exception) {
            // Safe no-op on silent/headless devices.
        }
    }

    fun stopRinging() {
        try {
            ringtone?.stop()
        } catch (_: Exception) {
        } finally {
            ringtone = null
        }
        try {
            getVibrator()?.cancel()
        } catch (_: Exception) {
        }
    }

    @Suppress("DEPRECATION")
    fun release() {
        stopRinging()
        val am = audioManager ?: return
        if (!isAcquired) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            }
            am.isSpeakerphoneOn = previousSpeakerOn
            am.mode = previousMode
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                am.abandonAudioFocus(null)
            }
        } catch (_: Exception) {
        } finally {
            isAcquired = false
        }
    }

    private fun vibratePulse() {
        val vibrator = getVibrator() ?: return
        if (!vibrator.hasVibrator()) return
        try {
            val pattern = longArrayOf(0, 600, 900)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, 0)
            }
        } catch (_: Exception) {
        }
    }

    @Suppress("DEPRECATION")
    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
