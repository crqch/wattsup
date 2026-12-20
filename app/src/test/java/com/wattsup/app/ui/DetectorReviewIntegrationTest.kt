package com.wattsup.app.ui

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.AppContainer
import com.wattsup.app.MainViewModel
import com.wattsup.app.data.TelemetryStore
import com.wattsup.app.domain.DetectorTelemetryCodec
import com.wattsup.app.domain.FaceFrameInfo
import com.wattsup.app.domain.TelemetryUiState
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** End-to-end wiring check for the temporary detector review recorder and export path. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class DetectorReviewIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun waitForTelemetryState(
        viewModel: MainViewModel,
        timeoutMs: Long = 10_000L,
        predicate: (TelemetryUiState) -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(50L)
            if (predicate(viewModel.telemetryState.value)) return
            Thread.sleep(40L)
        }
        throw AssertionError("telemetry state not reached: ${viewModel.telemetryState.value}")
    }

    @Test
    fun reviewWorkoutRecordsSamplesAndExportsSession() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TelemetryStore.deleteAll(context)
        val container = AppContainer(context, "http://127.0.0.1:1")
        val viewModel = MainViewModel(container)
        composeRule.setContent {
            Box(modifier = Modifier.fillMaxSize())
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            viewModel.startReviewWorkout()
            viewModel.skipPrepare()
        }
        assertTrue(viewModel.reviewOverlayEnabled.value)
        assertNotNull(viewModel.activeWorkout.value)
        assertTrue(viewModel.telemetryState.value.recording)

        val base = SystemClock.elapsedRealtime() + 1_000L
        var t = base
        fun feed(scale: Float, index: Int) {
            t += 50L
            val ts = t
            composeRule.runOnIdle {
                viewModel.onFaceFrame(
                    FaceFrameInfo(
                        timestampMs = ts,
                        faceFound = true,
                        faceScale = scale,
                        frameWidth = 320,
                        frameHeight = 240,
                        rotationDegrees = 90,
                        faceCount = 1,
                        boxLeft = 0.25f,
                        boxTop = 0.20f,
                        boxRight = 0.75f,
                        boxBottom = 0.80f,
                        detectLatencyMs = 9L,
                    ),
                )
                viewModel.onFaceSample(true, scale, ts)
            }
            composeRule.waitForIdle()
        }

        // Calibrate at the top (0.20) for ~500 ms, descend deeply enough to pass the raised
        // balanced threshold (0.34 = 1.7x), then come fully up.
        repeat(10) { index -> feed(0.20f, index) }
        for (index in 1..8) feed(0.20f + 0.14f * index / 8f, 10 + index)
        repeat(4) { index -> feed(0.34f, 18 + index) }
        for (index in 1..8) feed(0.34f - 0.14f * index / 8f, 22 + index)
        repeat(12) { index -> feed(0.20f, 30 + index) }

        val active = viewModel.activeWorkout.value
        assertNotNull(active)
        assertEquals(1, active!!.currentReps)

        composeRule.runOnIdle { viewModel.finishWorkout() }
        waitForTelemetryState(viewModel) { !it.recording && it.sessions.isNotEmpty() }
        val sessions = viewModel.telemetryState.value.sessions
        assertFalse(sessions.isEmpty())
        val fileName = sessions.first().fileName
        val savedText = TelemetryStore.readSession(context, fileName)
        assertNotNull(savedText)
        val root = Json.parseToJsonElement(savedText!!) as JsonObject
        assertEquals(DetectorTelemetryCodec.FORMAT, root["format"]!!.jsonPrimitive.content)
        val samples = root["samples"]!!.jsonArray
        assertTrue(samples.size >= 40)
        val first = samples.first().jsonObject
        assertEquals(320, first["frameWidth"]!!.jsonPrimitive.int)
        assertEquals("balanced", root["meta"]!!.jsonObject["sensitivity"]!!.jsonPrimitive.content)
        assertTrue(root["events"]!!.jsonArray.any {
            it.jsonObject["type"]!!.jsonPrimitive.content == "rep_counted"
        })

        val exportFile = File(context.cacheDir, "telemetry-export-test.json")
        if (exportFile.exists()) exportFile.delete()
        composeRule.runOnIdle { viewModel.exportTelemetry(fileName, Uri.fromFile(exportFile)) }
        val deadline = System.currentTimeMillis() + 10_000L
        while (viewModel.telemetryMessage.value == null && System.currentTimeMillis() < deadline) {
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(50L)
            Thread.sleep(40L)
        }
        assertTrue("unexpected export message: ${viewModel.telemetryMessage.value}", exportFile.exists())
        val exported = Json.parseToJsonElement(exportFile.readText()) as JsonObject
        assertEquals(DetectorTelemetryCodec.FORMAT, exported["format"]!!.jsonPrimitive.content)

        composeRule.runOnIdle { viewModel.deleteTelemetrySessions() }
        waitForTelemetryState(viewModel) { it.sessions.isEmpty() }
    }
}
