package com.wattsup.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.domain.ActiveWorkout
import com.wattsup.app.domain.ConnectionState
import com.wattsup.app.domain.DashboardCalculator
import com.wattsup.app.domain.GlobalUiState
import com.wattsup.app.domain.Settings
import com.wattsup.app.domain.TrackingState
import com.wattsup.app.ui.screens.OnboardingScreen
import com.wattsup.app.ui.screens.SettingsScreen
import com.wattsup.app.ui.screens.WorkoutRoute
import com.wattsup.app.ui.theme.WattsTheme
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Lite edition checks: no camera permission, no ML Kit, manual counting onboarding and settings,
 * and a workout screen without camera controls.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class LiteEditionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(content: @Composable () -> Unit) {
        composeRule.setContent {
            WattsTheme(darkTheme = false) {
                Box(modifier = Modifier.fillMaxSize()) { content() }
            }
        }
        settle()
    }

    private fun settle() {
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(900L)
        composeRule.waitForIdle()
    }

    @Test
    fun onboardingDescribesManualCounting() {
        setContent { OnboardingScreen(onComplete = { _, _, _ -> }) }
        composeRule.onNodeWithText("let's go").performClick()
        settle()
        composeRule.onNodeWithText("tap to count.").assertIsDisplayed()
        composeRule.onNodeWithText("keep your phone within reach.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("no camera permission needed").assertIsDisplayed()
        composeRule.onNodeWithText("hands-free reps.").assertDoesNotExist()
        composeRule.onNodeWithText("got it").performClick()
        settle()
        composeRule.onNodeWithText("never shared: location, contacts or an account.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w412dp-h2200dp-xhdpi")
    fun settingsHasManualCountingAndNoCameraRows() {
        setContent {
            SettingsScreen(
                settings = Settings(themeMode = com.wattsup.app.domain.ThemeMode.LIGHT),
                global = GlobalUiState(connection = ConnectionState.OFFLINE),
                dashboard = DashboardCalculator.compute(emptyList(), LocalDate.of(2026, 12, 18), Locale.US),
                onBack = {},
                onSetTheme = {},
                onSetSensitivity = {},
                onSetRemindersEnabled = {},
                onSetReminderMinutes = {},
                onSetGlobalOptIn = {},
                onSetServerUrl = {},
                onClearHistory = {},
            )
        }
        composeRule.onNodeWithText("manual counting").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("sensitivity").assertDoesNotExist()
        composeRule.onNodeWithText("counting guide").assertDoesNotExist()
        composeRule.onNodeWithText("0.4.15-lite (26)").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("privacy").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("workout history, streak, settings and reminders.").assertIsDisplayed()
    }

    @Test
    fun workoutRouteCountsManuallyWithoutCameraControls() {
        var reps = 0
        val cameraStates = mutableListOf<Boolean>()
        setContent {
            WorkoutRoute(
                active = ActiveWorkout(id = "session", startedAt = 0L, setNumber = 1),
                tracking = TrackingState(enabled = false),
                onFaceSample = { _, _, _ -> },
                onCameraActiveChanged = { cameraStates += it },
                onTogglePause = {},
                onAddRep = { reps += 1 },
                onFinishSet = {},
                onAddRest = {},
                onSkipRest = {},
                onFinishWorkout = {},
            )
        }
        composeRule.onNodeWithText("manual mode").assertIsDisplayed()
        assertTrue(cameraStates.isNotEmpty() && cameraStates.all { it == false })
        composeRule.onNodeWithContentDescription("turn camera on").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("turn camera off").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("add a rep").performClick()
        composeRule.waitForIdle()
        assertEquals(1, reps)
    }
}
