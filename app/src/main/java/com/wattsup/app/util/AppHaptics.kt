package com.wattsup.app.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Direct platform [Vibrator] feedback for the workout surface.
 *
 * Compose's built-in haptic feedback types are intentionally weak and inconsistent across
 * devices, so the workout uses short one-shot effects with explicit amplitudes instead. Every
 * platform call is wrapped in [runCatching] so a device without a vibrator, a restricted service,
 * or a Robolectric test environment never crashes.
 */
class AppHaptics(context: Context) {
    private val appContext: Context = context.applicationContext ?: context

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            null
        }
    }.getOrNull() ?: runCatching {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }.getOrNull()

    /** Short, crisp tick for a counted rep. */
    fun repTick(enabled: Boolean = true) {
        if (!enabled) return
        vibrateOneShot(durationMs = 18L, amplitude = 200)
    }

    /** Soft tick for pause/resume or skip controls. */
    fun controlTick(enabled: Boolean = true) {
        if (!enabled) return
        vibrateOneShot(durationMs = 14L, amplitude = 120)
    }

    /**
     * One pulse in an increasing hold-to-confirm sequence. [intensity] is expected to rise from
     * 0 to 1 as the hold progresses; both duration and amplitude grow with it from light to firm.
     */
    fun holdPulse(intensity: Float, enabled: Boolean = true) {
        if (!enabled) return
        val clamped = intensity.coerceIn(0f, 1f)
        val amplitude = (45f + clamped * 210f).toInt().coerceIn(1, 255)
        val durationMs = (12f + clamped * 16f).toLong().coerceAtLeast(1L)
        vibrateOneShot(durationMs = durationMs, amplitude = amplitude)
    }

    /**
     * Happy rising three-pulse pattern played when haptic feedback is switched on in Settings.
     * A varied rhythm confirms the setting immediately instead of one flat buzz.
     */
    fun preview(enabled: Boolean = true) {
        if (!enabled) return
        runCatching {
            val activeVibrator = vibrator ?: return
            activeVibrator.cancel()
            val effect = VibrationEffect.createWaveform(
                longArrayOf(0L, 22L, 30L, 26L, 28L, 44L),
                intArrayOf(0, 90, 0, 170, 0, 255),
                -1,
            )
            activeVibrator.vibrate(effect)
        }
    }

    /** Firm double pulse confirming a completed hold action. */
    fun holdComplete(enabled: Boolean = true) {
        if (!enabled) return
        runCatching {
            val activeVibrator = vibrator ?: return
            activeVibrator.cancel()
            val effect = VibrationEffect.createWaveform(
                longArrayOf(0L, 34L, 45L, 52L),
                intArrayOf(0, 255, 0, 230),
                -1,
            )
            activeVibrator.vibrate(effect)
        }
    }

    /** Stop any active vibration immediately (hold released early or cancelled). */
    fun cancel() {
        runCatching { vibrator?.cancel() }
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int) {
        runCatching {
            val activeVibrator = vibrator ?: return
            activeVibrator.vibrate(
                VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)),
            )
        }
    }
}
