package com.wattsup.app.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure JVM tests for detector-review telemetry capture, encoding and counter diagnostics. */
class DetectorTelemetryTest {

    private class Driver(val preset: Sensitivity = Sensitivity.BALANCED, val diagnostics: Boolean = false) {
        val counter = RepCounter(preset).also {
            it.setDiagnosticsEnabled(diagnostics)
            it.reset()
        }
        var timeMs = 0L
        val state: TrackingState get() = counter.state.value

        fun detailed(scale: Float, frames: Int = 1, stepMs: Long = 50L): List<CounterSample> {
            val out = ArrayList<CounterSample>(frames)
            repeat(frames) {
                timeMs += stepMs
                out += counter.onSampleDetailed(true, scale, timeMs)
            }
            return out
        }

        fun absent(frames: Int = 1, stepMs: Long = 50L): List<CounterSample> {
            val out = ArrayList<CounterSample>(frames)
            repeat(frames) {
                timeMs += stepMs
                out += counter.onSampleDetailed(false, 0f, timeMs)
            }
            return out
        }

        fun calibrate(baseline: Float = 0.20f, stepMs: Long = 50L) {
            val windowMs = RepCounter.CALIBRATION_MS + stepMs * 2
            val frames = maxOf(
                RepCounter.MIN_CALIBRATION_SAMPLES + 2,
                (windowMs / stepMs).toInt() + 2,
            )
            detailed(baseline, frames = frames, stepMs = stepMs)
            assertEquals(TrackingPhase.UP, state.phase)
        }

        fun ramp(from: Float, to: Float, frames: Int, stepMs: Long = 50L): List<CounterSample> {
            val out = ArrayList<CounterSample>(frames)
            for (index in 1..frames) {
                val value = from + (to - from) * index / frames
                out += detailed(value, frames = 1, stepMs = stepMs)
            }
            return out
        }
    }

    private fun meta(sessionId: String = "session-12345678") = TelemetrySessionMeta(
        sessionId = sessionId,
        startedAtWallMs = 1_000_000L,
        startedAtElapsedMs = 0L,
        appVersion = "0.4.16 (27)",
        deviceManufacturer = "TestMaker",
        deviceModel = "TestPhone",
        androidSdk = 35,
        sensitivity = "balanced",
        downRatio = 1.54f,
        upRatio = 1.12f,
        confirmFrames = 2,
        confirmMinMs = 80L,
        cooldownMs = 520L,
        analysisWidth = 320,
        analysisHeight = 240,
        probeSamplesPerSecond = 24.5f,
    )

    @Test
    fun detailedSampleReportsCalibrationThresholdsAndConfirmCounters() {
        val driver = Driver()
        val calibration = driver.detailed(0.20f, frames = 10)
        val lastCalibration = calibration.last()
        assertEquals(TrackingPhase.UP, lastCalibration.phase)
        assertTrue(lastCalibration.faceFound)
        assertFalse(lastCalibration.repCounted)
        assertTrue(kotlin.math.abs(lastCalibration.baseline - 0.20f) < 0.0005f)
        assertEquals(1f, lastCalibration.smoothedRatio, 0.0001f)
        assertEquals(Sensitivity.BALANCED.downRatio, lastCalibration.downRatio, 0.0001f)
        assertEquals(Sensitivity.BALANCED.upRatio, lastCalibration.upRatio, 0.0001f)
        assertEquals(Sensitivity.BALANCED.confirmFrames, lastCalibration.confirmFrames)
        assertEquals(10, lastCalibration.calibrationSamples)
        assertEquals(1f, lastCalibration.calibrationProgress, 0.0001f)
        assertEquals(0.20f * Sensitivity.BALANCED.downRatio, lastCalibration.downThreshold, 0.001f)
        assertEquals(0.20f * Sensitivity.BALANCED.upRatio, lastCalibration.upThreshold, 0.001f)

        val downSamples = driver.ramp(0.20f, 0.34f, frames = 8) + driver.detailed(0.34f, frames = 4)
        val enteringDown = downSamples.first { it.phase == TrackingPhase.DOWN }
        assertEquals(0, enteringDown.downConfirm)
        assertEquals(1f, enteringDown.depth, 0.0001f)

        val upSamples = driver.ramp(0.34f, 0.20f, frames = 10) + driver.detailed(0.20f, frames = 10)
        val counted = upSamples.single { it.repCounted }
        assertEquals(TrackingPhase.UP, counted.phase)
        assertEquals(0, counted.upConfirm)
        assertEquals(0L, counted.elapsedSinceLastRepMs)
        assertTrue(counted.smoothedRatio < counted.upRatio)
        assertTrue(counted.rawRatio < counted.upRatio)
    }

    @Test
    fun diagnosticTrackingStateOnlyExposesLiveFieldsWhenEnabled() {
        val disabled = Driver(diagnostics = false)
        disabled.calibrate()
        disabled.ramp(0.20f, 0.34f, frames = 8) + disabled.detailed(0.34f, frames = 4)
        assertEquals(TrackingPhase.DOWN, disabled.state.phase)
        assertEquals(0f, disabled.state.rawScale, 0.0001f)
        assertEquals(0f, disabled.state.smoothedScale, 0.0001f)
        assertEquals(0f, disabled.state.smoothedRatio, 0.0001f)
        assertEquals(0, disabled.state.upConfirm)
        assertEquals(0L, disabled.state.lastSampleAtMs)

        val enabled = Driver(diagnostics = true)
        enabled.calibrate()
        enabled.ramp(0.20f, 0.34f, frames = 8) + enabled.detailed(0.34f, frames = 4)
        assertEquals(TrackingPhase.DOWN, enabled.state.phase)
        assertTrue(enabled.state.rawScale > 0.33f)
        assertTrue(enabled.state.smoothedScale > 0.33f)
        assertTrue(enabled.state.smoothedRatio > 1.12f)
        assertTrue(enabled.state.rawRatio > 1.12f)
        assertTrue(enabled.state.lastSampleAtMs > 0L)
        assertEquals(Sensitivity.BALANCED.upRatio, enabled.state.upRatio, 0.0001f)
    }

    @Test
    fun missedUpAboveUpRatioStaysDownAndRecordsWhy() {
        val driver = Driver(diagnostics = true)
        driver.calibrate(0.20f)
        driver.ramp(0.20f, 0.34f, frames = 8) + driver.detailed(0.34f, frames = 4)
        assertEquals(TrackingPhase.DOWN, driver.state.phase)

        // Returning only to 0.226 keeps both ratios around 1.13x, above the 1.12x up line.
        val plateau = driver.ramp(0.34f, 0.226f, frames = 6) + driver.detailed(0.226f, frames = 16)
        assertEquals(0, plateau.count { it.repCounted })
        assertEquals(TrackingPhase.DOWN, driver.state.phase)
        val last = plateau.last()
        assertEquals(0, last.upConfirm)
        assertTrue(last.smoothedRatio > last.upRatio)
        assertTrue(last.rawRatio > last.upRatio)
        assertTrue(kotlin.math.abs(last.baseline - 0.20f) < 0.005f)
        assertFalse(last.baselineDrifted)
        assertEquals(TrackingPhase.DOWN, driver.state.phase)
        assertTrue(driver.state.smoothedRatio > driver.state.upRatio)

        // Reaching the real top (0.20) closes the rep.
        val returnTop = driver.ramp(0.226f, 0.20f, frames = 4) + driver.detailed(0.20f, frames = 12)
        assertEquals(1, returnTop.count { it.repCounted })
        assertEquals(TrackingPhase.UP, driver.state.phase)
    }

    @Test
    fun recorderCapturesSamplesEventsAndEncodesReviewJson() {
        val recorder = DetectorTelemetryRecorder()
        assertFalse(recorder.isRecording)
        assertNull(recorder.stop(1000L, 2000L))
        assertTrue(recorder.start(meta()))
        assertFalse(recorder.start(meta("other")))
        assertTrue(recorder.isRecording)

        val driver = Driver()
        val calibration = driver.detailed(0.20f, frames = 10)
        val now = driver.timeMs
        assertTrue(recorder.recordEvent("workout_started", 0L, "sensitivity=balanced"))
        calibration.forEachIndexed { index, sample ->
            val frame = if (index == calibration.lastIndex) {
                FaceFrameInfo(
                    timestampMs = sample.timestampMs,
                    faceFound = true,
                    faceScale = sample.rawScale,
                    frameWidth = 320,
                    frameHeight = 240,
                    rotationDegrees = 90,
                    faceCount = 1,
                    boxLeft = 0.25f,
                    boxTop = 0.20f,
                    boxRight = 0.75f,
                    boxBottom = 0.80f,
                    detectLatencyMs = 12L,
                )
            } else {
                null
            }
            assertTrue(recorder.recordSample(sample, frame, setNumber = 1, currentReps = 0))
        }
        assertTrue(recorder.recordEvent("rep_counted", now + 50L, "set=1;currentReps=1"))
        assertEquals(10, recorder.sampleCount)

        val session = recorder.stop(now + 100L, 1_100_000L)
        assertNotNull(session)
        assertFalse(recorder.isRecording)
        assertEquals(10, session!!.samples.size)
        assertEquals(2, session.events.size)
        assertEquals(600L, session.durationMs)
        assertEquals("workout_started", session.events.first().type)
        assertEquals("rep_counted", session.events.last().type)

        val encoded = DetectorTelemetryCodec.encode(session)
        val root = Json.parseToJsonElement(encoded) as JsonObject
        assertEquals(DetectorTelemetryCodec.FORMAT, root["format"]!!.jsonPrimitive.content)
        assertEquals(DetectorTelemetryCodec.SCHEMA_VERSION, root["schemaVersion"]!!.jsonPrimitive.int)
        assertEquals("session-12345678", root["sessionId"]!!.jsonPrimitive.content)
        val metaJson = root["meta"]!!.jsonObject
        assertEquals("balanced", metaJson["sensitivity"]!!.jsonPrimitive.content)
        assertEquals(1.54, metaJson["downRatio"]!!.jsonPrimitive.double, 0.0001)
        assertEquals(1.12, metaJson["upRatio"]!!.jsonPrimitive.double, 0.0001)
        assertEquals(2, metaJson["confirmFrames"]!!.jsonPrimitive.int)
        assertEquals(80L, metaJson["confirmMinMs"]!!.jsonPrimitive.content.toLong())
        val events = root["events"]!!.jsonArray
        assertEquals(2, events.size)
        assertEquals("rep_counted", events[1].jsonObject["type"]!!.jsonPrimitive.content)
        val samples = root["samples"]!!.jsonArray
        assertEquals(10, samples.size)
        val last = samples.last().jsonObject
        assertTrue(last["faceFound"]!!.jsonPrimitive.boolean)
        assertEquals("UP", last["phase"]!!.jsonPrimitive.content)
        assertEquals(320, last["frameWidth"]!!.jsonPrimitive.int)
        assertEquals(240, last["frameHeight"]!!.jsonPrimitive.int)
        assertEquals(90, last["rotationDegrees"]!!.jsonPrimitive.int)
        assertEquals(0.25, last["boxLeft"]!!.jsonPrimitive.double, 0.0001)
        assertEquals(12L, last["detectLatencyMs"]!!.jsonPrimitive.content.toLong())
        assertTrue(last.containsKey("smoothedRatio"))
        assertTrue(last.containsKey("upThreshold"))
        // The schema only holds numeric/boolean telemetry; no pixels or image payloads.
        assertFalse(last.containsKey("image"))
        assertFalse(last.containsKey("bitmap"))
        assertFalse(last.containsKey("jpeg"))
    }
}
