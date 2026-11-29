package com.onepercent.game.feedback

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.onepercent.game.model.FeedbackEvent

class FeedbackManager(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val toneGenerator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, 65)
    }.getOrNull()

    fun trigger(event: FeedbackEvent, soundEnabled: Boolean) {
        when (event) {
            FeedbackEvent.TAP_FIX -> {
                vibrateOneShot(18L, 90)
                if (soundEnabled) playTone(ToneGenerator.TONE_PROP_ACK, 55)
            }
            FeedbackEvent.SWIPE_DISMISS -> {
                vibrateOneShot(22L, 110)
                if (soundEnabled) playTone(ToneGenerator.TONE_PROP_BEEP, 45)
            }
            FeedbackEvent.BOOST_GRAB -> {
                vibrateWaveform(longArrayOf(0, 25, 35, 45), intArrayOf(0, 140, 0, 220))
                if (soundEnabled) playTone(ToneGenerator.TONE_PROP_BEEP2, 130)
            }
            FeedbackEvent.HAZARD_SPAWN -> {
                vibrateOneShot(14L, 60)
                if (soundEnabled) playTone(ToneGenerator.TONE_SUP_PIP, 35)
            }
            FeedbackEvent.CALL_RING -> {
                vibrateWaveform(longArrayOf(0, 120, 80, 120), intArrayOf(0, 180, 0, 180))
                if (soundEnabled) playTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 180)
            }
            FeedbackEvent.MISTAKE_PENALTY -> {
                vibrateWaveform(longArrayOf(0, 60, 40, 90), intArrayOf(0, 220, 0, 255))
                if (soundEnabled) playTone(ToneGenerator.TONE_PROP_NACK, 150)
            }
            FeedbackEvent.FEVER_START -> {
                vibrateWaveform(longArrayOf(0, 40, 30, 60, 30, 100), intArrayOf(0, 160, 0, 210, 0, 255))
                if (soundEnabled) playTone(ToneGenerator.TONE_CDMA_CONFIRM, 240)
            }
            FeedbackEvent.MISSION_COMPLETE -> {
                vibrateWaveform(longArrayOf(0, 35, 35, 70), intArrayOf(0, 180, 0, 240))
                if (soundEnabled) playTone(ToneGenerator.TONE_PROP_BEEP2, 200)
            }
            FeedbackEvent.PHONE_DIED -> {
                vibrateOneShot(260L, 255)
                if (soundEnabled) playTone(ToneGenerator.TONE_CDMA_SOFT_ERROR_LITE, 320)
            }
        }
    }

    private fun playTone(toneType: Int, durationMs: Int) {
        runCatching {
            toneGenerator?.startTone(toneType, durationMs)
        }
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int) {
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
        }
    }

    private fun vibrateWaveform(timings: LongArray, amplitudes: IntArray) {
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
    }
}
