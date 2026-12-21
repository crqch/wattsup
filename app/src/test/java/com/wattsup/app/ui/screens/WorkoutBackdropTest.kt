package com.wattsup.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.domain.ActiveWorkout
import com.wattsup.app.domain.TrackingState
import com.wattsup.app.ui.theme.WattsTheme
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Guards the finish-session drawer's backdrop recede while the workout is actively recording:
 * frequent tracking/sample recompositions must keep the app zoomed out behind the drawer instead
 * of letting it flash and spring back.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class WorkoutBackdropTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun finishDrawerKeepsAppZoomedWhileRecordingUpdatesRecompose() {
        var sampleCount by mutableIntStateOf(0)
        composeRule.setContent {
            WattsTheme(darkTheme = false) {
                Box(Modifier.fillMaxSize()) {
                    WorkoutScreen(
                        active = ActiveWorkout(id = "s", startedAt = 0L, setNumber = 1, currentReps = 5),
                        tracking = TrackingState(enabled = true, faceFound = true),
                        cameraActive = true,
                        showCameraNudge = false,
                        nudgeText = "",
                        nudgeActionLabel = null,
                        onNudgeAction = {},
                        onToggleCamera = {},
                        onTogglePause = {},
                        onAddRep = {},
                        onFinishSet = {},
                        onAddRest = {},
                        onSkipRest = {},
                        onFinishWorkout = {},
                        reviewOverlay = true,
                        reviewRecording = true,
                        reviewSampleCount = sampleCount,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val stopBefore = composeRule.onNodeWithText("stop").fetchSemanticsNode().boundsInRoot

        composeRule.onNodeWithContentDescription("end workout").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("finish this session?").assertIsDisplayed()
        val stopOpen = composeRule.onNodeWithText("stop").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "workout content should zoom out behind the finish drawer, was ${stopOpen.width} vs ${stopBefore.width}",
            stopOpen.width < stopBefore.width * 0.95f,
        )

        // Simulate telemetry recording samples triggering recompositions while the drawer is open.
        repeat(20) { index ->
            composeRule.runOnIdle { sampleCount = index + 1 }
            composeRule.mainClock.advanceTimeBy(50L)
            composeRule.waitForIdle()
        }
        val stopAfterSamples = composeRule.onNodeWithText("stop").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "recording recompositions must not revert the zoom, was ${stopAfterSamples.width}",
            abs(stopAfterSamples.width - stopOpen.width) < 1f,
        )

        composeRule.onNodeWithText("keep going").performClick()
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        val stopClosed = composeRule.onNodeWithText("stop").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "closing the drawer should restore full size, was ${stopClosed.width} vs ${stopBefore.width}",
            abs(stopClosed.width - stopBefore.width) < 1f,
        )
    }
}
