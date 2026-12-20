package com.wattsup.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.BuildConfig
import com.wattsup.app.domain.DashboardData
import com.wattsup.app.domain.GlobalUiState
import com.wattsup.app.domain.Settings
import com.wattsup.app.domain.TelemetrySessionInfo
import com.wattsup.app.domain.TelemetryUiState
import com.wattsup.app.ui.theme.WattsTheme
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
class DetectorReviewSettingsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun detectorReviewControlsLiveInsideAdvancedAccordion() {
        var overlay = false
        var recording = false
        var started = false
        composeRule.setContent {
            WattsTheme(darkTheme = false) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SettingsScreen(
                        settings = Settings(),
                        global = GlobalUiState(),
                        dashboard = DashboardData(),
                        onBack = {},
                        onSetTheme = {},
                        onSetSensitivity = {},
                        onSetRemindersEnabled = {},
                        onSetReminderMinutes = {},
                        onSetGlobalOptIn = {},
                        onSetServerUrl = {},
                        onClearHistory = {},
                        onSetReviewOverlayEnabled = { overlay = it },
                        onSetTelemetryRecordingEnabled = { recording = it },
                        telemetryState = TelemetryUiState(
                            sessions = listOf(
                                TelemetrySessionInfo(
                                    fileName = "wattsup-telemetry-20261220-120000-abcd1234.json",
                                    savedAtMs = 1_000L,
                                    sizeBytes = 2_048L,
                                ),
                            ),
                        ),
                        onStartReviewWorkout = { started = true },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Not in the main settings list until Advanced is expanded.
        composeRule.onNodeWithText("record telemetry").assertDoesNotExist()
        composeRule.onNodeWithText("review overlay").assertDoesNotExist()

        composeRule.onNodeWithText("advanced").performScrollTo().performClick()
        composeRule.waitForIdle()

        if (!BuildConfig.CAMERA_COUNTING) {
            composeRule.onNodeWithText("record telemetry").assertDoesNotExist()
            composeRule.onNodeWithText("review overlay").assertDoesNotExist()
            composeRule.onNodeWithText("recorded sessions").assertDoesNotExist()
            return
        }

        composeRule.onNodeWithText("record telemetry").performScrollTo().assertExists()
        composeRule.onNodeWithText("review overlay").assertExists()
        composeRule.onNodeWithText("start review workout").assertExists()
        composeRule.onNodeWithText("recorded sessions").assertExists()

        composeRule.onNodeWithContentDescription("review overlay")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertTrue(overlay)

        composeRule.onNodeWithContentDescription("record telemetry")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertTrue(recording)

        composeRule.onNodeWithText("start review workout").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(true, started)

        composeRule.onNodeWithText("recorded sessions").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("numeric face-scale telemetry only. no camera frames or images are saved.")
            .assertExists()
        composeRule.onNodeWithText("done").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("numeric face-scale telemetry only. no camera frames or images are saved.")
            .assertDoesNotExist()
    }
}
