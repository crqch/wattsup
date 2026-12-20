package com.wattsup.app.domain

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM tests for the face-scale rep state machine. Most samples are simulated at 20 fps
 * (50 ms) with faceScale values around a 0.20 baseline, mirroring the normalized ML Kit
 * bounding-box metric used on-device; additional tests cover 8 fps, 10 fps and 60 fps streams.
 */
class RepCounterTest {

    private class Driver(
        val preset: Sensitivity = Sensitivity.BALANCED,
        diagnostics: Boolean = false,
    ) {
        val counter = RepCounter(preset).also { it.setDiagnosticsEnabled(diagnostics) }
        var timeMs = 0L
        val phase: TrackingPhase get() = counter.state.value.phase
        val state: TrackingState get() = counter.state.value

        fun sample(scale: Float, frames: Int = 1, stepMs: Long = 50L): Int {
            var total = 0
            repeat(frames) {
                timeMs += stepMs
                val result = counter.onSample(isFaceFound = true, faceScale = scale, timestampMs = timeMs)
                assertTrue("at most one rep per sample, got $result", result == 0 || result == 1)
                total += result
            }
            return total
        }

        fun absent(frames: Int = 1, stepMs: Long = 50L): Int {
            var total = 0
            repeat(frames) {
                timeMs += stepMs
                val result = counter.onSample(isFaceFound = false, faceScale = 0f, timestampMs = timeMs)
                assertTrue("at most one rep per sample, got $result", result == 0 || result == 1)
                total += result
            }
            return total
        }

        fun detailedSample(scale: Float, stepMs: Long = 50L): CounterSample {
            timeMs += stepMs
            return counter.onSampleDetailed(isFaceFound = true, faceScale = scale, timestampMs = timeMs)
        }

        fun ramp(from: Float, to: Float, frames: Int, stepMs: Long = 50L): Int {
            var total = 0
            for (index in 1..frames) {
                val value = from + (to - from) * index / frames
                total += sample(value, frames = 1, stepMs = stepMs)
            }
            return total
        }

        /** Reset, feed enough stable frames for the calibration window and require a calibrated UP state. */
        fun calibrate(baseline: Float = 0.20f, stepMs: Long = 50L) {
            counter.reset()
            val windowMs = RepCounter.CALIBRATION_MS + stepMs * 2
            val frames = maxOf(
                RepCounter.MIN_CALIBRATION_SAMPLES + 2,
                (windowMs / stepMs).toInt() + 2,
            )
            assertEquals(0, sample(baseline, frames = frames, stepMs = stepMs))
            assertEquals(TrackingPhase.UP, phase)
            assertTrue(state.faceFound)
        }

        /** Realistic rep: ramp down over 8 frames, hold 4, ramp up over 10, settle on baseline. */
        fun repCycle(
            baseline: Float = 0.20f,
            peak: Float = 0.32f,
            holdDownFrames: Int = 8,
            settleFrames: Int = 10,
            stepMs: Long = 50L,
        ): Int {
            var reps = 0
            reps += ramp(baseline, peak, frames = 8, stepMs = stepMs)
            reps += sample(peak, frames = holdDownFrames, stepMs = stepMs)
            reps += ramp(peak, baseline, frames = 10, stepMs = stepMs)
            reps += sample(baseline, frames = settleFrames, stepMs = stepMs)
            return reps
        }
    }

    @Test
    fun calibrationUsesMedianAndIgnoresOutlier() {
        val driver = Driver()
        driver.counter.reset()
        assertEquals(TrackingPhase.CALIBRATING, driver.phase)
        // 4 normal frames, one high outlier, then 5 normal frames: the 10th sample crosses
        // 450 ms and the median of all 10 samples stays at 0.20 rather than being pulled by 0.60.
        assertEquals(0, driver.sample(0.20f, frames = 4))
        assertEquals(0, driver.sample(0.60f, frames = 1))
        assertEquals(0, driver.sample(0.20f, frames = 5))
        assertEquals(TrackingPhase.UP, driver.phase)
        assertTrue(driver.state.faceFound)
        assertTrue(abs(driver.state.baseline - 0.20f) < 0.0005f)
        assertEquals(1f, driver.state.calibratingProgress, 0.0001f)
    }

    @Test
    fun calibrationRequiresBothSamplesAndElapsedTime() {
        val driver = Driver()
        driver.counter.reset()
        // Four samples satisfy the sample count, but only 150 ms has elapsed.
        assertEquals(0, driver.sample(0.20f, frames = 4, stepMs = 50L))
        assertEquals(TrackingPhase.CALIBRATING, driver.phase)
        // Progress is the smaller of sample progress (4/4) and time progress (150 ms / 450 ms).
        assertEquals(0.3333f, driver.state.calibratingProgress, 0.0001f)
        assertTrue(driver.state.faceFound)
        // One more sample after a long gap pushes elapsed time past 450 ms and calibrates.
        assertEquals(0, driver.sample(0.20f, frames = 1, stepMs = 600L))
        assertEquals(TrackingPhase.UP, driver.phase)
        assertTrue(abs(driver.state.baseline - 0.20f) < 0.0005f)
    }

    @Test
    fun calibrationRequiresMinimumSamplesEvenWhenTimeElapsed() {
        val driver = Driver()
        driver.counter.reset()
        // Three samples already span 600 ms, but the minimum sample count is four.
        assertEquals(0, driver.sample(0.20f, frames = 3, stepMs = 300L))
        assertEquals(TrackingPhase.CALIBRATING, driver.phase)
        assertEquals(0, driver.sample(0.20f, frames = 1, stepMs = 10L))
        assertEquals(TrackingPhase.UP, driver.phase)
        assertTrue(abs(driver.state.baseline - 0.20f) < 0.0005f)
    }

    @Test
    fun calibrationAdaptsToSampleRate() {
        // 60 fps: 4 samples arrive within 48 ms, so calibration waits for ~450 ms of wall time.
        val fast = Driver()
        fast.counter.reset()
        assertEquals(0, fast.sample(0.20f, frames = 4, stepMs = 16L))
        assertEquals(TrackingPhase.CALIBRATING, fast.phase)
        var frames = 4
        while (fast.phase == TrackingPhase.CALIBRATING && frames < 100) {
            assertEquals(0, fast.sample(0.20f, frames = 1, stepMs = 16L))
            frames += 1
        }
        assertEquals(TrackingPhase.UP, fast.phase)
        assertEquals(30, frames)

        // 10 fps: four samples only span 300 ms, so calibration waits for the time window too.
        val slow = Driver()
        slow.counter.reset()
        assertEquals(0, slow.sample(0.20f, frames = 4, stepMs = 100L))
        assertEquals(TrackingPhase.CALIBRATING, slow.phase)
        assertEquals(0, slow.sample(0.20f, frames = 1, stepMs = 100L))
        assertEquals(TrackingPhase.CALIBRATING, slow.phase)
        assertEquals(0, slow.sample(0.20f, frames = 1, stepMs = 100L))
        assertEquals(TrackingPhase.UP, slow.phase)
    }

    @Test
    fun countsFiveCleanRepsAndNeverMoreThanOnePerRep() {
        val driver = Driver()
        driver.calibrate(0.20f)
        var total = 0
        repeat(5) { rep ->
            total += driver.repCycle(0.20f, 0.32f)
            assertEquals("after rep ${rep + 1}", rep + 1, total)
            assertEquals(TrackingPhase.UP, driver.phase)
        }
        assertEquals(5, total)
    }

    @Test
    fun highFrameRateRejectsBriefGlitchesAndCountsCleanReps() {
        val driver = Driver(Sensitivity.BALANCED)
        driver.calibrate(0.20f, stepMs = 16L)

        // Four frames (~64 ms) of a large spike clears confirmFrames=2 but not the 80 ms
        // time-confirmation window, so it must not enter DOWN or count.
        assertEquals(0, driver.sample(0.60f, frames = 4, stepMs = 16L))
        assertEquals(TrackingPhase.UP, driver.phase)
        assertEquals(0, driver.sample(0.20f, frames = 40, stepMs = 16L))
        assertEquals(TrackingPhase.UP, driver.phase)

        // A brief down-up oscillation (~80 ms each way) is likewise rejected.
        assertEquals(0, driver.sample(0.34f, frames = 5, stepMs = 16L))
        assertEquals(0, driver.sample(0.20f, frames = 12, stepMs = 16L))
        assertEquals(TrackingPhase.UP, driver.phase)

        // Clean 60 fps push-up: ~320 ms down, hold, ~400 ms up.
        assertEquals(0, driver.ramp(0.20f, 0.34f, frames = 20, stepMs = 16L))
        assertEquals(0, driver.sample(0.34f, frames = 10, stepMs = 16L))
        assertEquals(TrackingPhase.DOWN, driver.phase)
        val reps = driver.ramp(0.34f, 0.20f, frames = 25, stepMs = 16L) +
            driver.sample(0.20f, frames = 15, stepMs = 16L)
        assertEquals(1, reps)
        assertEquals(TrackingPhase.UP, driver.phase)
        // No duplicate rep while resting at the top.
        assertEquals(0, driver.sample(0.20f, frames = 30, stepMs = 16L))
    }

    @Test
    fun lowFrameRateCountsACleanRep() {
        val driver = Driver(Sensitivity.BALANCED)
        driver.calibrate(0.20f, stepMs = 125L)
        assertEquals(0, driver.ramp(0.20f, 0.34f, frames = 4, stepMs = 125L))
        assertEquals(0, driver.sample(0.34f, frames = 1, stepMs = 125L))
        assertEquals(TrackingPhase.DOWN, driver.phase)
        assertEquals(0, driver.sample(0.34f, frames = 1, stepMs = 125L))
        val reps = driver.ramp(0.34f, 0.20f, frames = 5, stepMs = 125L) +
            driver.sample(0.20f, frames = 4, stepMs = 125L)
        assertEquals(1, reps)
        assertEquals(TrackingPhase.UP, driver.phase)
    }

    @Test
    fun holdingDownOrUpDoesNotAddExtraReps() {
        val driver = Driver()
        driver.calibrate(0.20f)
        // Hold the down position for 2 seconds without coming back up.
        assertEquals(0, driver.ramp(0.20f, 0.34f, frames = 8))
        assertEquals(0, driver.sample(0.34f, frames = 40))
        assertEquals(TrackingPhase.DOWN, driver.phase)
        // Return up and hold for another 2 seconds: exactly one rep, then nothing while resting up.
        assertEquals(1, driver.ramp(0.34f, 0.20f, frames = 10) + driver.sample(0.20f, frames = 30))
        assertEquals(TrackingPhase.UP, driver.phase)
        assertEquals(0, driver.sample(0.20f, frames = 40))
    }

    @Test
    fun singleAndTwoFrameSpikesAreRejected() {
        val driver = Driver(Sensitivity.BALANCED)
        driver.calibrate(0.20f)
        // One-frame glitch.
        assertEquals(0, driver.sample(0.60f, frames = 1))
        assertEquals(0, driver.sample(0.20f, frames = 20))
        assertEquals(TrackingPhase.UP, driver.phase)
        // Two-frame glitch.
        assertEquals(0, driver.sample(0.60f, frames = 2))
        assertEquals(0, driver.sample(0.20f, frames = 25))
        assertEquals(TrackingPhase.UP, driver.phase)
        // A clean rep still works afterwards.
        assertEquals(1, driver.repCycle())
    }

    @Test
    fun relaxedCountsASmallerDipWhileBalancedAndStrictDoNot() {
        val smallDip: (Driver) -> Int = { driver ->
            driver.ramp(0.20f, 0.30f, frames = 6) +
                driver.sample(0.30f, frames = 6) +
                driver.ramp(0.30f, 0.20f, frames = 8) +
                driver.sample(0.20f, frames = 12)
        }
        val relaxed = Driver(Sensitivity.RELAXED).apply { calibrate(0.20f) }
        val balanced = Driver(Sensitivity.BALANCED).apply { calibrate(0.20f) }
        assertEquals(1, smallDip(relaxed))
        assertEquals(0, smallDip(balanced))

        // Strict ignores a 1.18x raw peak but counts a full dip.
        val strict = Driver(Sensitivity.STRICT).apply { calibrate(0.20f) }
        val shallowStrict = strict.ramp(0.20f, 0.236f, frames = 6) +
            strict.sample(0.236f, frames = 6) +
            strict.ramp(0.236f, 0.20f, frames = 8) +
            strict.sample(0.20f, frames = 12)
        assertEquals(0, shallowStrict)
        assertEquals(1, strict.repCycle(0.20f, 0.36f, holdDownFrames = 6))
    }

    @Test
    fun strictAndBalancedBothRejectTwoFrameSpikesAndCountSustainedDips() {
        val balanced = Driver(Sensitivity.BALANCED).apply { calibrate(0.20f) }
        assertEquals(0, balanced.sample(0.60f, frames = 2))
        assertEquals(0, balanced.sample(0.20f, frames = 25))
        val strict = Driver(Sensitivity.STRICT).apply { calibrate(0.20f) }
        assertEquals(0, strict.sample(0.60f, frames = 2))
        assertEquals(0, strict.sample(0.20f, frames = 25))
        assertEquals(1, strict.repCycle(0.20f, 0.36f, holdDownFrames = 6))
    }

    @Test
    fun headTwistScaleBumpIsRejectedByEveryPresetAndRealRepStillCounts() {
        // Telemetry from a Pixel 10 showed twisting the head toward the chest bumps the ML Kit
        // face box by only ~1.31-1.36x (sustained for about a second) while a real push-up
        // reaches ~1.8-2.2x. Every preset must ignore that shallow bump.
        for (preset in Sensitivity.entries) {
            val tilt = Driver(preset).apply { calibrate(0.20f) }
            val peak = 0.20f * 1.36f
            var reps = 0
            reps += tilt.ramp(0.20f, peak, frames = 8)
            reps += tilt.sample(peak, frames = 12)
            reps += tilt.ramp(peak, 0.20f, frames = 10)
            reps += tilt.sample(0.20f, frames = 12)
            assertEquals("head tilt counted for $preset", 0, reps)
            assertEquals(TrackingPhase.UP, tilt.phase)

            val real = Driver(preset).apply { calibrate(0.20f) }
            assertEquals(
                "real rep missed for $preset",
                1,
                real.repCycle(0.20f, 0.20f * 1.85f, holdDownFrames = 8),
            )
        }
    }

    @Test
    fun quickHeadDipAndReturnIsRejectedButSustainedPushupCounts() {
        val driver = Driver(Sensitivity.BALANCED)
        driver.calibrate(0.20f)
        // Quick chin/head dip and immediate return: well under the 480 ms DOWN dwell window.
        var reps = 0
        reps += driver.ramp(0.20f, 0.34f, frames = 5)
        reps += driver.sample(0.34f, frames = 1)
        reps += driver.ramp(0.34f, 0.20f, frames = 4)
        reps += driver.sample(0.20f, frames = 12)
        assertEquals(0, reps)
        assertEquals(TrackingPhase.UP, driver.phase)
        // A sustained push-up still counts once.
        assertEquals(1, driver.repCycle(0.20f, 0.34f, holdDownFrames = 10))
    }

    @Test
    fun cooldownSuppressesRapidBounceAfterARep() {
        val driver = Driver(Sensitivity.BALANCED)
        driver.calibrate(0.20f)

        // One clean rep: enter DOWN, hold briefly, return up and hold. With this shorter ramp
        // the rep is emitted on the third baseline frame, 150 ms before the sequence ends.
        assertEquals(0, driver.ramp(0.20f, 0.34f, frames = 8) + driver.sample(0.34f, frames = 2))
        assertEquals(TrackingPhase.DOWN, driver.phase)
        val firstRep = driver.ramp(0.34f, 0.20f, frames = 8) + driver.sample(0.20f, frames = 6)
        assertEquals(1, firstRep)
        assertEquals(TrackingPhase.UP, driver.phase)

        // Immediately bounce down for 3 frames (150 ms) and back. The bounce starts 150 ms after
        // the rep was emitted, so its confirming third frame lands 300 ms after it (inside the
        // 450 ms cooldown) and must not enter DOWN or count.
        val bounce = driver.sample(0.34f, frames = 3) + driver.sample(0.20f, frames = 12)
        assertEquals(0, bounce)
        assertEquals(TrackingPhase.UP, driver.phase)

        // The 12 settling frames added 600 ms, so the cooldown has expired and a full rep counts.
        assertEquals(1, driver.repCycle(0.20f, 0.32f))
    }

    @Test
    fun baselineDriftsTowardTheTrueTopWhenStartingCloserToTheFloor() {
        val driver = Driver(Sensitivity.BALANCED)
        // User starts 40 % closer than their eventual plank position.
        driver.calibrate(0.28f)
        // They move back to the real top position (0.20) and stay there.
        assertEquals(0, driver.sample(0.20f, frames = 70))
        val adapted = driver.state.baseline
        assertTrue("baseline should follow the lower reading, was $adapted", adapted < 0.21f)
        assertTrue("baseline should not undershoot, was $adapted", adapted > 0.195f)
        // A normal rep at the true top is counted from the adapted baseline.
        assertEquals(1, driver.repCycle(0.20f, 0.32f, settleFrames = 20))
    }

    @Test
    fun losingTheFaceMidDownCancelsWithoutCountingAndReacquiresCleanly() {
        val driver = Driver(Sensitivity.BALANCED)
        driver.calibrate(0.20f)
        assertEquals(0, driver.ramp(0.20f, 0.34f, frames = 8) + driver.sample(0.34f, frames = 4))
        assertEquals(TrackingPhase.DOWN, driver.phase)

        // 500 ms without a face: still DOWN (below the 1.5 s reset threshold).
        assertEquals(0, driver.absent(frames = 10))
        assertFalse(driver.state.faceFound)
        assertEquals(TrackingPhase.DOWN, driver.phase)

        // At 1.5 s without a face: the partial DOWN state is dropped, no rep is emitted.
        assertEquals(0, driver.absent(frames = 20))
        assertEquals(TrackingPhase.UP, driver.phase)
        assertFalse(driver.state.faceFound)
        assertEquals(0f, driver.state.depth, 0.001f)

        // Face returns at the top; smoothing settles; the next full rep counts once.
        assertEquals(0, driver.sample(0.20f, frames = 12))
        assertTrue(driver.state.faceFound)
        assertEquals(1, driver.repCycle(0.20f, 0.32f))
    }

    @Test
    fun absentDuringCalibrationPausesProgressUntilFaceReturns() {
        val driver = Driver()
        driver.counter.reset()
        assertEquals(0, driver.sample(0.20f, frames = 4, stepMs = 50L))
        assertEquals(0, driver.absent(frames = 5, stepMs = 200L))
        assertFalse(driver.state.faceFound)
        assertEquals(TrackingPhase.CALIBRATING, driver.phase)
        // Back with enough samples + elapsed time since the first calibration sample, so the
        // returning sample completes calibration.
        assertEquals(0, driver.sample(0.20f, frames = 3, stepMs = 50L))
        assertEquals(TrackingPhase.UP, driver.phase)
        assertTrue(driver.state.faceFound)
    }

    @Test
    fun disabledCounterIgnoresSamplesUntilReset() {
        val driver = Driver()
        driver.calibrate(0.20f)
        driver.counter.disable()
        assertFalse(driver.state.enabled)
        assertEquals(0, driver.sample(0.60f, frames = 10))
        assertFalse(driver.state.enabled)
        // Reset re-enables and recalibrates from scratch.
        driver.calibrate(0.20f)
        assertTrue(driver.state.enabled)
        assertEquals(1, driver.repCycle())
    }

    @Test
    fun tenFpsQuickRepsWithFaceLossAtBottomAllCount() {
        val driver = Driver(Sensitivity.BALANCED)
        driver.calibrate(0.35f, stepMs = 95L)
        var total = 0
        repeat(4) {
            // Two-frame descent enters DOWN despite the slow ~10 fps stream.
            assertEquals(0, driver.sample(0.56f, stepMs = 95L))
            assertEquals(0, driver.sample(0.62f, stepMs = 95L))
            assertEquals(TrackingPhase.DOWN, driver.phase)
            // ML Kit loses the close face at the bottom for ~0.6 s.
            assertEquals(0, driver.absent(frames = 6, stepMs = 95L))
            assertEquals(TrackingPhase.DOWN, driver.phase)
            // A single valid top frame is enough to close the rep.
            val reps = driver.sample(0.32f, stepMs = 95L) + driver.sample(0.34f, stepMs = 95L)
            assertEquals("rep ${it + 1}", 1, reps)
            assertEquals(TrackingPhase.UP, driver.phase)
            total += reps
            // Brief top plateau before the next quick rep (also clears the 520 ms cooldown).
            assertEquals(0, driver.sample(0.35f, frames = 6, stepMs = 95L))
        }
        assertEquals(4, total)
    }

    @Test
    fun shortFaceLossKeepsPartialDownConfirmation() {
        val driver = Driver(Sensitivity.BALANCED, diagnostics = true)
        driver.calibrate(0.20f)
        assertEquals(0, driver.sample(0.34f))
        assertEquals(1, driver.state.downConfirm)
        assertEquals(0, driver.absent(frames = 4, stepMs = 50L))
        // Preserved partial evidence resumes across the short gap and enters DOWN.
        assertEquals(0, driver.sample(0.34f))
        assertEquals(TrackingPhase.DOWN, driver.phase)
        // Keep the bottom position briefly, then return: one clean rep is counted.
        assertEquals(0, driver.sample(0.34f, frames = 4))
        assertEquals(1, driver.ramp(0.34f, 0.20f, frames = 10) + driver.sample(0.20f, frames = 4))
    }

    @Test
    fun postGapLowOutlierDoesNotCollapseBaseline() {
        val driver = Driver(Sensitivity.BALANCED)
        driver.calibrate(0.20f)
        val before = driver.state.baseline
        driver.absent(frames = 7, stepMs = 100L)
        val outlier = driver.detailedSample(0.14f, stepMs = 100L)
        assertEquals(before, outlier.baseline, 0.0001f)
        val next = driver.detailedSample(0.20f, stepMs = 100L)
        assertTrue("baseline should stay near the top, was ${next.baseline}", next.baseline > before * 0.97f)
    }

    @Test
    fun baselineDriftsUpwardAtCalmTop() {
        val driver = Driver(Sensitivity.BALANCED)
        driver.calibrate(0.20f)
        // Top moves ~9 % closer, still below the upward-drift ceiling (1.12x + 0.10 margin).
        assertEquals(0, driver.sample(0.218f, frames = 140))
        assertEquals(TrackingPhase.UP, driver.phase)
        assertTrue("baseline should follow upward, was ${driver.state.baseline}", driver.state.baseline > 0.214f)
    }

    @Test
    fun deepReturnAboveUpRatioCountsViaPeakFallback() {
        val driver = Driver(Sensitivity.BALANCED)
        driver.calibrate(0.20f)
        assertEquals(0, driver.ramp(0.20f, 0.45f, frames = 6) + driver.sample(0.45f, frames = 4))
        assertEquals(TrackingPhase.DOWN, driver.phase)
        // Return only to 1.15x baseline (above the 1.12x up line), but far below the 0.45 peak.
        var reps = 0
        for (value in listOf(0.40f, 0.32f, 0.25f, 0.23f)) {
            reps += driver.sample(value, frames = 1)
        }
        reps += driver.sample(0.23f, frames = 8)
        assertEquals(1, reps)
        assertEquals(TrackingPhase.UP, driver.phase)
        assertTrue("peak fallback should re-anchor the baseline, was ${driver.state.baseline}", driver.state.baseline > 0.205f)
    }

    @Test
    fun singleLowGlitchDuringDownDoesNotFinishRep() {
        val driver = Driver(Sensitivity.BALANCED)
        driver.calibrate(0.20f)
        assertEquals(0, driver.ramp(0.20f, 0.34f, frames = 6) + driver.sample(0.34f, frames = 4))
        assertEquals(TrackingPhase.DOWN, driver.phase)
        assertEquals(0, driver.sample(0.14f, frames = 1))
        assertEquals(TrackingPhase.DOWN, driver.phase)
        assertEquals(0, driver.sample(0.34f, frames = 4))
        assertEquals(1, driver.ramp(0.34f, 0.20f, frames = 6) + driver.sample(0.20f, frames = 4))
    }

    @Test
    fun invalidSamplesAreTreatedAsMissingFace() {
        val driver = Driver()
        driver.calibrate(0.20f)
        val before = driver.timeMs
        driver.timeMs += 50L
        assertEquals(0, driver.counter.onSample(true, Float.NaN, driver.timeMs))
        assertFalse(driver.state.faceFound)
        driver.timeMs += 50L
        assertEquals(0, driver.counter.onSample(true, -0.3f, driver.timeMs))
        driver.timeMs += 50L
        assertEquals(0, driver.counter.onSample(true, 0f, driver.timeMs))
        assertTrue(driver.timeMs > before)
        // A valid cycle after the invalid frames still counts.
        assertEquals(1, driver.sample(0.20f, frames = 5) + driver.repCycle())
    }
}
