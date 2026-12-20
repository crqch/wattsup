package com.wattsup.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.AppContainer
import com.wattsup.app.MainViewModel
import com.wattsup.app.domain.ProfileDefaults
import com.wattsup.app.domain.Workout
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class AchievementsIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun waitUntil(timeoutMs: Long = 10_000L, predicate: () -> Boolean) {
        // Uses the Compose test clock so async DataStore/Room launches settle deterministically.
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(50L)
            if (predicate()) return
            Thread.sleep(30L)
        }
        throw AssertionError("condition not met before timeout")
    }

    private fun workout(id: String, date: LocalDate, reps: Int): Workout {
        val completed = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return Workout(
            id = id,
            startedAt = completed - 60_000L,
            completedAt = completed,
            localDate = date.toString(),
            reps = reps,
            sets = listOf(reps),
            durationMs = 60_000L,
            restMs = 0L,
        )
    }

    @Test
    fun streakFreezeRestoresStreakAndProfilePersists() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = AppContainer(context, "http://127.0.0.1:1")
        val today = LocalDate.now()
        val freezeDay = today.minusDays(2)
        runBlocking {
            container.settingsRepository.completeOnboarding(false, "Alice", "")
            container.settingsRepository.setTrackingSince(today.minusDays(10).toString())
            container.workoutRepository.saveWorkout(workout("a", today.minusDays(4), 10), false)
            container.workoutRepository.saveWorkout(workout("b", today.minusDays(3), 10), false)
            container.workoutRepository.saveWorkout(workout("c", today.minusDays(1), 10), false)
        }
        val viewModel = MainViewModel(container)
        composeRule.setContent { Box(modifier = Modifier.fillMaxSize()) }
        waitUntil { viewModel.dashboard.value.workouts.size == 3 && viewModel.settings.value.profileName == "Alice" }
        waitUntil { viewModel.dashboard.value.streak == 1 }

        composeRule.runOnIdle {
            viewModel.addStreakFreeze(freezeDay, freezeDay, "sick")
        }
        waitUntil { viewModel.freezes.value.size == 1 && viewModel.dashboard.value.streak == 4 }
        val freeze = viewModel.freezes.value.single()
        assertEquals(freezeDay, freeze.startDate)
        assertEquals(freezeDay, freeze.endDate)
        assertEquals("sick", freeze.reason)

        composeRule.runOnIdle { viewModel.updateProfile("Sam", "") }
        waitUntil { viewModel.settings.value.profileName == "Sam" && viewModel.settings.value.profilePhoto == "" }

        composeRule.runOnIdle { viewModel.removeStreakFreeze(freeze.id) }
        waitUntil { viewModel.freezes.value.isEmpty() && viewModel.dashboard.value.streak == 1 }
    }

    @Test
    fun finishingWorkoutGeneratesProfileDefaultsCelebratesAndMarksSeen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = AppContainer(context, "http://127.0.0.1:1")
        val viewModel = MainViewModel(container)
        composeRule.setContent { Box(modifier = Modifier.fillMaxSize()) }
        composeRule.runOnIdle { viewModel.completeOnboarding(false, "", "") }
        waitUntil {
            viewModel.settings.value.onboarded &&
                viewModel.settings.value.profileName.isNotBlank() &&
                viewModel.settings.value.trackingSince.isNotBlank()
        }
        assertTrue(viewModel.settings.value.profileName in ProfileDefaults.names)
        assertEquals("", viewModel.settings.value.profilePhoto)

        composeRule.runOnIdle {
            viewModel.startWorkout()
            viewModel.skipPrepare()
            repeat(10) { viewModel.addManualRep() }
            viewModel.finishWorkout()
        }
        waitUntil { viewModel.celebrations.value.isNotEmpty() }
        val keys = viewModel.celebrations.value.map { it.animationKey }
        assertTrue(keys.any { it == "badge:first_rep" })
        assertTrue(keys.any { it == "daily_reps:10" })
        // One queued overlay per unlock, never a combined multi-achievement card.
        assertEquals(keys.size, keys.distinct().size)
        assertTrue(viewModel.celebrations.value.size > 1)
        val total = viewModel.celebrations.value.size
        composeRule.runOnIdle { viewModel.dismissCelebration() }
        waitUntil { viewModel.celebrations.value.size == total - 1 }
        waitUntil { viewModel.settings.value.achievementSeenKeys.isNotEmpty() }

        composeRule.runOnIdle {
            while (viewModel.celebrations.value.isNotEmpty()) viewModel.dismissCelebration()
        }
        assertTrue(viewModel.celebrations.value.isEmpty())
    }

    @Test
    fun profileShortcutsRequestTheMatchingTab() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = AppContainer(context, "http://127.0.0.1:1")
        runBlocking { container.settingsRepository.completeOnboarding(false, "Alex", "") }
        val viewModel = MainViewModel(container)
        composeRule.setContent { Box(modifier = Modifier.fillMaxSize()) }
        waitUntil { viewModel.settings.value.onboarded && viewModel.navStack.value.isNotEmpty() }

        composeRule.runOnIdle { viewModel.openHistory(com.wattsup.app.domain.ProfileTab.HISTORY) }
        waitUntil { viewModel.navStack.value.lastOrNull() is com.wattsup.app.domain.Screen.History }
        assertEquals(
            com.wattsup.app.domain.ProfileTab.HISTORY,
            (viewModel.navStack.value.last() as com.wattsup.app.domain.Screen.History).initialTab,
        )
        composeRule.runOnIdle { viewModel.onBack() }
        composeRule.runOnIdle { viewModel.openHistory(com.wattsup.app.domain.ProfileTab.PROGRESS) }
        waitUntil { viewModel.navStack.value.lastOrNull() is com.wattsup.app.domain.Screen.History }
        assertEquals(
            com.wattsup.app.domain.ProfileTab.PROGRESS,
            (viewModel.navStack.value.last() as com.wattsup.app.domain.Screen.History).initialTab,
        )
    }
}
