package com.wattsup.app.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class RollingNumberTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val style = TextStyle(
        fontSize = 48.sp,
        lineHeight = 52.sp,
        fontWeight = FontWeight.Bold,
    )

    @Test
    fun semanticsExposeFinalFormattedValueAndCustomDescription() {
        var value by mutableIntStateOf(1240)
        var custom by mutableIntStateOf(0)
        composeRule.setContent {
            RollingNumber(
                value = value,
                style = style,
                color = Color.Black,
                durationMs = 0,
                modifier = Modifier.testTag("number"),
                contentDescription = if (custom == 1) "push-ups today" else null,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("1,240").assertExists()

        composeRule.runOnUiThread { value = 42 }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("42").assertExists()

        composeRule.runOnUiThread { custom = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("push-ups today").assertExists()
        composeRule.onNodeWithContentDescription("42").assertDoesNotExist()
    }

    @Test
    fun animationAndMidFlightRetargetSettleWithoutCrashing() {
        composeRule.mainClock.autoAdvance = false
        var target by mutableIntStateOf(24)
        composeRule.setContent {
            RollingNumber(
                value = target,
                style = style,
                color = Color.Black,
                durationMs = 300,
                formatter = { it.toString() },
            )
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(120L)
        composeRule.runOnUiThread { target = 10 }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("10").assertExists()
    }
}
