package com.wattsup.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.domain.ActiveWorkout
import com.wattsup.app.domain.TrackingState
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.theme.WattsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Focused checks for the refreshed workout UI: minimal plain-text status, rolled numeric values
 * with final-value semantics, and hold-to-confirm working with haptics disabled.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class WorkoutPolishTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(content: @Composable () -> Unit) {
        composeRule.setContent {
            WattsTheme(darkTheme = false) {
                Box(modifier = Modifier.fillMaxSize()) { content() }
            }
        }
    }

    private fun activeWorkout() = ActiveWorkout(
        id = "session",
        startedAt = 0L,
        setNumber = 2,
        currentReps = 14,
        completedSets = listOf(10),
        elapsedMs = 92_000L,
        repPulse = 14,
    )

    @Test
    fun statusIsPlainTextWithoutLiveIndicatorAndNumbersUseRollingSemantics() {
        setContent {
            WorkoutScreen(
                active = activeWorkout(),
                tracking = TrackingState(enabled = false),
                cameraActive = false,
                showCameraNudge = true,
                nudgeText = "camera off · counting manually",
                nudgeActionLabel = "allow camera",
                onNudgeAction = {},
                onToggleCamera = {},
                onTogglePause = {},
                onAddRep = {},
                onFinishSet = {},
                onAddRest = {},
                onSkipRest = {},
                onFinishWorkout = {},
                hapticsEnabled = false,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("LIVE").assertDoesNotExist()
        composeRule.onNodeWithText("PAUSED").assertDoesNotExist()
        composeRule.onNodeWithText("camera off").assertExists()
        composeRule.onNodeWithText("camera off · counting manually").assertExists()
        composeRule.onNodeWithContentDescription("SET 02").assertExists()
        composeRule.onNodeWithContentDescription("01:32").assertExists()
        composeRule.onNodeWithContentDescription("14").assertExists()
    }

    @Test
    fun restSheetAndStatsUseRolledFinalValues() {
        setContent {
            WorkoutScreen(
                active = activeWorkout().copy(
                    currentReps = 0,
                    resting = true,
                    restRemainingMs = 28_400L,
                    restMs = 1_600L,
                ),
                tracking = TrackingState(enabled = true),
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
                hapticsEnabled = false,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("set 1 logged.").assertExists()
        composeRule.onNodeWithContentDescription("10 reps").assertExists()
        composeRule.onNodeWithContentDescription("0:29").assertExists()
        composeRule.onNodeWithContentDescription("rest 00:01").assertExists()
    }

    @Test
    fun statsCardExposesFinalFormattedValues() {
        val workout = Workout(
            id = "w",
            startedAt = 0L,
            completedAt = 1L,
            localDate = "2026-12-18",
            reps = 28,
            sets = listOf(10, 8, 10),
            durationMs = 92_000L,
            restMs = 0L,
        )
        setContent {
            WorkoutStatsCard(workout = workout)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("1:32").assertExists()
        composeRule.onNodeWithContentDescription("3.29s").assertExists()
        composeRule.onNodeWithContentDescription("3").assertExists()
        // Best set "10" plus the two "10" set chips.
        composeRule.onAllNodesWithContentDescription("10").assertCountEquals(3)
        composeRule.onNodeWithContentDescription("8").assertExists()
    }

    @Test
    fun holdToFinishWorksWithHapticsDisabled() {
        var completed = 0
        setContent {
            Box(modifier = Modifier.fillMaxSize()) {
                HoldPillButton(
                    text = "finish set",
                    onComplete = { completed += 1 },
                    holdMillis = HOLD_TO_FINISH_MS,
                    hapticsEnabled = false,
                )
            }
        }
        composeRule.waitForIdle()
        // A quick tap never completes the hold.
        composeRule.onNodeWithText("finish set").performClick()
        composeRule.waitForIdle()
        assertEquals(0, completed)
        // A continuous hold past the threshold completes once.
        composeRule.onNodeWithText("finish set").performTouchInput {
            down(center)
            advanceEventTime(HOLD_TO_FINISH_MS + 400L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(1, completed)
    }
}
