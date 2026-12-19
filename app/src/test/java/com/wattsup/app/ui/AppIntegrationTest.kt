package com.wattsup.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.AppContainer
import com.wattsup.app.MainViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * End-to-end Robolectric wiring test with the real AppContainer (DataStore, Room, repositories,
 * ViewModel) and the real [WattsApp] composable. Exercises onboarding → opt-out → manual workout
 * with a set and rest → Summary → Home dashboard → History → Settings opt-in toggle, using an
 * unreachable loopback server so no network is required and nothing can be uploaded.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class AppIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun settle() {
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(900L)
        composeRule.waitForIdle()
    }

    private fun waitForText(text: String, timeoutMs: Long = 15_000L) {
        composeRule.waitUntil(timeoutMillis = timeoutMs) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        // Let the 270 ms screen transition finish before the test taps anything on the new screen.
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.waitForIdle()
    }

    private fun waitForContentDescription(description: String, timeoutMs: Long = 15_000L) {
        composeRule.waitUntil(timeoutMillis = timeoutMs) {
            composeRule.onAllNodes(
                androidx.compose.ui.test.hasContentDescription(description),
            ).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.waitForIdle()
    }

    @Test
    fun fullManualWorkoutJourneyPersistsLocallyAndNeverQueuesWhenOptedOut() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Port 1 refuses immediately: the global stream retries in the background without touching the UI.
        val container = AppContainer(context, "http://127.0.0.1:1")
        val viewModel = MainViewModel(container)

        composeRule.setContent {
            Box(modifier = Modifier.fillMaxSize()) { WattsApp(viewModel) }
        }

        // First launch → onboarding page 1.
        waitForText("let's go")
        composeRule.onNodeWithText("let's go").performClick()
        settle()
        waitForText("hands-free reps.")
        composeRule.onNodeWithText("got it").performClick()
        settle()
        waitForText("your reps. your call.")
        composeRule.onNodeWithText("keep it local").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("start moving").performClick()

        // Home appears; onboarding choice is persisted and nothing is queued.
        waitForText("start workout")
        val onboarded = runBlocking {
            withTimeout(10_000L) { container.settingsRepository.settings.first { it.onboarded } }
        }
        assertFalse("keep it local must never opt in", onboarded.globalOptIn)
        assertEquals(0, runBlocking { container.workoutRepository.pendingCount() })

        // Start a workout without camera permission: manual +1 works.
        composeRule.onNodeWithText("start workout").performScrollTo().performClick()
        waitForContentDescription("add a rep")
        assertNotNull(viewModel.activeWorkout.value)
        composeRule.onNodeWithText("finish set").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("add a rep").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("add a rep").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(250L)
        composeRule.waitForIdle()

        val afterManual = viewModel.activeWorkout.value
        assertNotNull(afterManual)
        assertEquals(2, afterManual!!.currentReps)
        assertEquals(2, afterManual.totalReps)

        // Finish the set → rest sheet with the logged set; then finish the workout from rest.
        composeRule.onNodeWithText("finish set").performClick()
        waitForText("set 1 logged.")
        val resting = viewModel.activeWorkout.value
        assertNotNull(resting)
        assertTrue(resting!!.resting)
        assertEquals(listOf(2), resting.completedSets)
        assertEquals(2, resting.setNumber)
        assertEquals(0, resting.currentReps)

        composeRule.onNodeWithText("finish workout").performClick()

        // Summary screen + persisted Room row; no pending contribution because opt-out.
        waitForText("WORKOUT COMPLETE")
        val stored = runBlocking {
            withTimeout(10_000L) { container.workoutRepository.workouts.first { it.isNotEmpty() } }
        }
        assertEquals(1, stored.size)
        assertEquals(2, stored.single().reps)
        assertEquals(listOf(2), stored.single().sets)
        assertNull(viewModel.activeWorkout.value)
        assertEquals(0, runBlocking { container.workoutRepository.pendingCount() })
        composeRule.onNodeWithText("PERSONAL BEST").assertExists()

        // Done → Home reflects today's reps immediately.
        composeRule.onNodeWithText("done").performScrollTo().performClick()
        waitForText("start workout")
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            viewModel.dashboard.value.todayReps == 2
        }
        assertEquals(2, viewModel.dashboard.value.allTimeReps)
        assertEquals(1, viewModel.dashboard.value.streak)

        // History lists the saved workout and can open its detail screen.
        composeRule.onNodeWithContentDescription("your history").performScrollTo().performClick()
        waitForText("EVERY SET COUNTS")
        waitForText("TODAY")
        composeRule.onNodeWithText("global push-ups").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("back").performClick()
        waitForText("start workout")

        // Settings: opt in, then opt out; with no pending rows nothing is ever sent.
        composeRule.onNodeWithContentDescription("settings").performClick()
        waitForText("settings")
        // Toggle via the labeled switch's accessibility action: FlowTest covers physical taps,
        // while this end-to-end test focuses on persistence and repository wiring. waitUntil keeps
        // pumping the main looper so the ViewModel's DataStore coroutine completes before we read it.
        // Toggle via the labeled switch's accessibility action: FlowTest covers physical taps,
        // while this end-to-end test focuses on persistence and repository wiring.
        composeRule.onNodeWithContentDescription("share my reps").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        settle()
        waitForSwitch("share my reps", on = true)
        val optedIn = runBlocking { container.settingsRepository.settings.first() }
        assertTrue(optedIn.globalOptIn)
        assertEquals(0, container.workoutRepository.pendingCountBlocking())

        composeRule.onNodeWithContentDescription("share my reps").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        settle()
        waitForSwitch("share my reps", on = false)
        val optedOut = runBlocking { container.settingsRepository.settings.first() }
        assertFalse(optedOut.globalOptIn)
        assertEquals(0, container.workoutRepository.pendingCountBlocking())
    }

    private fun waitForSwitch(description: String, on: Boolean) {
        val matcher = hasContentDescription(description) and if (on) isOn() else isOff()
        composeRule.waitUntil(timeoutMillis = 10_000L) {
            composeRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
        settle()
    }

    private fun com.wattsup.app.data.WorkoutRepository.pendingCountBlocking(): Int =
        runBlocking { pendingCount() }
}
