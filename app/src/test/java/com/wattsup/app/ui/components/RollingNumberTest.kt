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
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("10").assertExists()
    }

    @Test
    fun diffOnlyRollsChangingCharacters() {
        val seconds = rollingTextDiff("0:18", "0:19")
        assertTrue(seconds.sameLength)
        assertEquals("0:1", seconds.prefix)
        assertEquals("8", seconds.lowMiddle)
        assertEquals("9", seconds.highMiddle)
        assertEquals("", seconds.suffix)

        val carry = rollingTextDiff("0:19", "0:20")
        assertEquals("0:", carry.prefix)
        assertEquals("19", carry.lowMiddle)
        assertEquals("20", carry.highMiddle)

        val suffix = rollingTextDiff("set 1 logged.", "set 2 logged.")
        assertEquals("set ", suffix.prefix)
        assertEquals("1", suffix.lowMiddle)
        assertEquals("2", suffix.highMiddle)
        assertEquals(" logged.", suffix.suffix)

        val grouped = rollingTextDiff("1,240", "1,241")
        assertEquals("1,24", grouped.prefix)
        assertEquals("0", grouped.lowMiddle)
        assertEquals("1", grouped.highMiddle)

        val growing = rollingTextDiff("9", "10")
        assertTrue(!growing.sameLength)
        assertEquals("9", growing.lowMiddle)
        assertEquals("10", growing.highMiddle)
    }

    @Test
    fun motionBlurRadiusFollowsVelocityAndRespectsCap() {
        assertEquals(0f, motionBlurRadiusPx(0f, pitchPx = 100f, maxBlurPx = 12f), EPSILON)
        val rising = motionBlurRadiusPx(5f, pitchPx = 100f, maxBlurPx = 12f)
        assertTrue(rising > 0f)
        assertTrue(rising <= 12f)
        assertEquals(rising, motionBlurRadiusPx(-5f, pitchPx = 100f, maxBlurPx = 12f), EPSILON)
        assertEquals(12f, motionBlurRadiusPx(1000f, pitchPx = 100f, maxBlurPx = 12f), EPSILON)
    }

    @Test
    fun drumDepthCompressesAndFadesOnlyAwayFromCentre() {
        assertEquals(1f, perspectiveScaleX(0f), EPSILON)
        assertEquals(1f, perspectiveScaleY(0f), EPSILON)
        assertEquals(1f, edgeFadeAlpha(0f), EPSILON)

        assertTrue(perspectiveScaleY(0.5f) in 0.8f..0.98f)
        assertTrue(perspectiveScaleY(0.75f) < perspectiveScaleY(0.5f))
        assertEquals(perspectiveScaleY(0.75f), perspectiveScaleY(-0.75f), EPSILON)

        assertTrue(perspectiveScaleX(0.75f) < perspectiveScaleX(0.5f))
        assertTrue(perspectiveScaleX(0.75f) > 0.8f)

        val edgeAlpha = edgeFadeAlpha(0.75f)
        assertTrue(edgeAlpha in 0.5f..0.95f)
        assertTrue(edgeFadeAlpha(1.5f) >= 0.5f)
        assertTrue(perspectiveScaleY(10f) >= 0.5f)
    }

    @Test
    fun depthCueAndTiltTrackMotionDirectionAtRestAreNeutral() {
        assertEquals(0f, rollDepthAmount(0f, 10f), EPSILON)
        assertEquals(0f, rollDepthAmount(5f, 0f), EPSILON)
        assertTrue(rollDepthAmount(5f, 10f) > 0.5f)
        assertEquals(1f, rollDepthAmount(100f, 10f), EPSILON)

        assertEquals(1f, rollDirection(3f, -2f), EPSILON)
        assertEquals(-1f, rollDirection(-3f, 2f), EPSILON)
        assertEquals(-1f, rollDirection(0f, -0.5f), EPSILON)
        assertEquals(1f, rollDirection(0f, 0.5f), EPSILON)
        assertEquals(0f, rollDirection(0f, 0f), EPSILON)
    }

    private companion object {
        const val EPSILON = 0.0001f
    }
}
