package com.wattsup.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.domain.ActiveWorkout
import com.wattsup.app.domain.TrackingState
import com.wattsup.app.ui.screens.HOLD_TO_FINISH_MS
import com.wattsup.app.ui.screens.WorkoutScreen
import com.wattsup.app.ui.theme.WattsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Verifies the navigation-back contract for an active workout: system Back opens the finish
 * confirmation modal instead of ending the session, and only the 3 second hold action in that
 * modal finishes it.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class WorkoutBackTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun systemBackOpensFinishModalInsteadOfEndingTheSession() {
        var finished = 0
        composeRule.setContent {
            WattsTheme(darkTheme = false) {
                Box(modifier = Modifier.fillMaxSize()) {
                    WorkoutScreen(
                        active = ActiveWorkout(
                            id = "session",
                            startedAt = 0L,
                            setNumber = 2,
                            currentReps = 12,
                            completedSets = listOf(10),
                            elapsedMs = 58_000L,
                            repPulse = 12,
                        ),
                        tracking = TrackingState(enabled = false),
                        cameraActive = false,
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
                        onFinishWorkout = { finished += 1 },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Pressing system Back while the workout is active must not finish immediately.
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("finish this session?").assertExists()
        assertEquals(0, finished)

        // A quick tap on the finish action does not complete the hold.
        composeRule.onNodeWithText("finish").performClick()
        composeRule.waitForIdle()
        assertEquals(0, finished)

        // Holding for the full hold duration completes once and dismisses the modal.
        composeRule.onNodeWithText("finish").performTouchInput {
            down(center)
            advanceEventTime(HOLD_TO_FINISH_MS + 400L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(1, finished)
        composeRule.onNodeWithText("finish this session?").assertDoesNotExist()
    }
}
