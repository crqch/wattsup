package com.wattsup.app.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Focused contract for the vibration wrapper: toggling it off is a safe no-op and every platform
 * call degrades gracefully in environments where no vibrator service is available.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AppHapticsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun disabledFeedbackIsNoOpAndNeverThrows() {
        val haptics = AppHaptics(context)
        haptics.repTick(enabled = false)
        haptics.controlTick(enabled = false)
        haptics.holdPulse(intensity = 0.25f, enabled = false)
        haptics.preview(enabled = false)
        haptics.holdComplete(enabled = false)
        haptics.cancel()
    }

    @Test
    fun enabledFeedbackAndCancelAreWrappedSafely() {
        val haptics = AppHaptics(context)
        haptics.repTick()
        haptics.controlTick()
        haptics.holdPulse(intensity = 0f)
        haptics.holdPulse(intensity = 0.5f)
        haptics.holdPulse(intensity = 1f)
        haptics.holdPulse(intensity = 4f)
        haptics.preview()
        haptics.preview(enabled = true)
        haptics.holdComplete()
        haptics.cancel()
    }
}
