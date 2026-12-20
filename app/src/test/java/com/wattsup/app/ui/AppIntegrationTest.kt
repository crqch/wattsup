package com.wattsup.app.ui

import android.content.Context
import android.net.Uri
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
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.AppContainer
import com.wattsup.app.BuildConfig
import com.wattsup.app.MainViewModel
import com.wattsup.app.domain.BackupCodec
import com.wattsup.app.domain.Settings
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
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

    /** Presses a node, keeps it held past its hold threshold, then lifts the finger. */
    private fun holdText(text: String, holdMs: Long = 2_000L) {
        composeRule.onNodeWithText(text).performTouchInput {
            down(center)
            advanceEventTime(holdMs)
            up()
        }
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

        // A fresh install anchors the calendar tracking start date to today.
        val freshSettings = waitForSettings(container) { it.trackingSince == LocalDate.now().toString() }
        assertEquals(LocalDate.now().toString(), freshSettings.trackingSince)

        // First launch → onboarding page 1.
        waitForText("let's go")
        composeRule.onNodeWithText("let's go").performClick()
        settle()
        waitForText(if (BuildConfig.CAMERA_COUNTING) "hands-free reps." else "tap to count.")
        composeRule.onNodeWithText("got it").performClick()
        settle()
        waitForText("your reps. your call.")
        composeRule.onNodeWithText("keep it local").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("continue").performClick()
        settle()
        waitForText("make it yours.")
        composeRule.onNodeWithText("skip for now").performClick()

        // Home appears; onboarding choice is persisted and nothing is queued.
        waitForText("start workout")
        val onboarded = runBlocking {
            withTimeout(10_000L) { container.settingsRepository.settings.first { it.onboarded } }
        }
        assertFalse("keep it local must never opt in", onboarded.globalOptIn)
        assertEquals(0, runBlocking { container.workoutRepository.pendingCount() })

        // Start a workout: a get-ready countdown appears before any rep can be counted.
        composeRule.onNodeWithText("start workout").performClick()
        waitForText("get into plank position.")
        val preparing = viewModel.activeWorkout.value
        assertNotNull(preparing)
        assertTrue("session should open in the get-ready countdown", preparing!!.preparing)
        composeRule.onNodeWithContentDescription("add a rep").assertDoesNotExist()
        // Skip the countdown to drive the manual flow deterministically. Without camera
        // permission the workout still works with manual +1.
        composeRule.onNodeWithText("start now").performClick()
        waitForContentDescription("add a rep")
        assertNotNull(viewModel.activeWorkout.value)
        assertFalse(viewModel.activeWorkout.value!!.preparing)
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

        // Finishing a set is a short hold; completion opens the rest sheet with the logged set.
        holdText("finish set")
        waitForContentDescription("set 1 logged.")
        val resting = viewModel.activeWorkout.value
        assertNotNull(resting)
        assertTrue(resting!!.resting)
        assertEquals(listOf(2), resting.completedSets)
        assertEquals(2, resting.setNumber)
        assertEquals(0, resting.currentReps)

        // Finishing from rest opens the confirmation modal; finishing is another hold action.
        composeRule.onNodeWithText("finish workout").performClick()
        waitForText("finish this session?")
        assertTrue(viewModel.activeWorkout.value?.resting == true)
        holdText("finish")

        // Summary screen + persisted Room row; no pending contribution because opt-out.
        waitForText("share result")
        composeRule.runOnIdle {
            while (viewModel.celebrations.value.isNotEmpty()) viewModel.dismissCelebration()
        }
        composeRule.waitForIdle()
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

        // The profile hub lists the saved workout in its history tab.
        composeRule.onNodeWithContentDescription("your profile").performClick()
        waitForText("achievements")
        composeRule.onNodeWithText("history").performClick()
        waitForText("last 7 days")
        waitForText("TODAY")
        composeRule.onNodeWithText("global push-ups").assertDoesNotExist()
        // Profile has no header back button; system back returns Home.
        composeRule.runOnIdle { viewModel.onBack() }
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

        // Backup export writes a valid JSON backup of the saved workout.
        val exportFile = File(context.cacheDir, "wattsup-export-test.json")
        composeRule.runOnIdle { viewModel.exportData(Uri.fromFile(exportFile)) }
        val exportMessage = waitForBackupMessage(viewModel)
        assertTrue("unexpected export message: $exportMessage", exportMessage?.startsWith("backup saved") == true)
        assertTrue(exportFile.exists())
        val exported = BackupCodec.decode(exportFile.readText())
        assertEquals(1, exported.workouts.size)
        assertEquals(2, exported.workouts.single().reps)

        // Import a valid backup whose calendar start date is older than today. Import replaces
        // history and restores the start date from the file, without queueing any contribution.
        val olderStart = LocalDate.now().minusDays(4)
        val importFile = File(context.cacheDir, "wattsup-import-test.json")
        importFile.writeText(BackupCodec.encode(olderStart, exported.workouts))
        composeRule.runOnIdle {
            viewModel.clearBackupMessage()
            viewModel.importData(Uri.fromFile(importFile))
        }
        val importMessage = waitForBackupMessage(viewModel)
        assertTrue("unexpected import message: $importMessage", importMessage?.startsWith("imported") == true)
        composeRule.waitUntil(timeoutMillis = 10_000L) {
            viewModel.dashboard.value.workouts.size == 1
        }
        val afterImport = runBlocking {
            withTimeout(10_000L) {
                container.settingsRepository.settings.first { it.trackingSince == olderStart.toString() }
            }
        }
        assertEquals(olderStart.toString(), afterImport.trackingSince)
        assertEquals(0, container.workoutRepository.pendingCountBlocking())

        // Clearing local history resets the calendar start date to today and the local shared
        // counter to zero. Importing the original backup restores the workout again.
        composeRule.runOnIdle {
            viewModel.clearBackupMessage()
            viewModel.clearHistory()
        }
        settle()
        composeRule.waitUntil(timeoutMillis = 10_000L) {
            viewModel.dashboard.value.workouts.isEmpty()
        }
        // resetTrackingState runs after clearHistory on the main coroutine, so keep pumping the
        // Compose/Robolectric looper until the DataStore reset is observable.
        val afterClear = waitForSettings(container) {
            it.trackingSince == LocalDate.now().toString() && it.sharedReps == 0
        }
        assertEquals(LocalDate.now().toString(), afterClear.trackingSince)
        assertEquals(0, afterClear.sharedReps)

        composeRule.runOnIdle {
            viewModel.clearBackupMessage()
            viewModel.importData(Uri.fromFile(exportFile))
        }
        val secondImportMessage = waitForBackupMessage(viewModel)
        assertTrue(
            "unexpected second import message: $secondImportMessage",
            secondImportMessage?.startsWith("imported") == true,
        )
        composeRule.waitUntil(timeoutMillis = 10_000L) {
            viewModel.dashboard.value.workouts.size == 1
        }
        assertEquals(0, container.workoutRepository.pendingCountBlocking())
    }

    /**
     * File export/import hops onto Dispatchers.IO and back to the main coroutine dispatcher. Sleep
     * briefly and pump Compose/Robolectric idling between checks so that continuation runs.
     */
    private fun waitForBackupMessage(viewModel: MainViewModel, timeoutMs: Long = 10_000L): String? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(50L)
            viewModel.backupMessage.value?.let { return it }
            Thread.sleep(40L)
        }
        return viewModel.backupMessage.value
    }

    private fun waitForSettings(
        container: AppContainer,
        timeoutMs: Long = 10_000L,
        predicate: (Settings) -> Boolean,
    ): Settings {
        val deadline = System.currentTimeMillis() + timeoutMs
        var last: Settings? = null
        while (System.currentTimeMillis() < deadline) {
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(50L)
            val current = runBlocking {
                withTimeoutOrNull(250L) { container.settingsRepository.settings.first() }
            }
            if (current != null) {
                last = current
                if (predicate(current)) return current
            }
            Thread.sleep(40L)
        }
        throw AssertionError("settings condition not met; last=$last")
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
