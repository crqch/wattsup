package com.wattsup.app.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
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
class SheetBackdropTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun hostScalesAppCardDirectlyWithDrawerProgressAndRestoresIt() {
        val state = SheetBackdropState()
        composeRule.setContent {
            WattsTheme(darkTheme = false) {
                SheetBackdropHost(state = state) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White)
                            .testTag("appContent"),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val before = composeRule.onNodeWithTag("appContent").fetchSemanticsNode().boundsInRoot
        val handle = state.attach()
        composeRule.runOnIdle { handle.setProgress(1f) }
        composeRule.waitForIdle()

        val during = composeRule.onNodeWithTag("appContent").fetchSemanticsNode().boundsInRoot
        // The whole app shrinks toward its center (to 92 %) while the drawer is open.
        assertTrue(during.width < before.width * 0.94f)
        assertTrue(during.height < before.height * 0.94f)
        assertTrue(kotlin.math.abs(during.center.x - before.center.x) < 1f)
        assertTrue(kotlin.math.abs(during.center.y - before.center.y) < 1f)

        // Mid-drag progress scales the card proportionally, without waiting for a tween.
        composeRule.runOnIdle { handle.setProgress(0.5f) }
        composeRule.waitForIdle()
        val midway = composeRule.onNodeWithTag("appContent").fetchSemanticsNode().boundsInRoot
        assertTrue(midway.width > during.width + 1f)
        assertTrue(midway.width < before.width - 1f)

        composeRule.runOnIdle {
            handle.setProgress(0f)
            handle.detach()
        }
        composeRule.waitForIdle()

        val after = composeRule.onNodeWithTag("appContent").fetchSemanticsNode().boundsInRoot
        assertTrue(kotlin.math.abs(after.width - before.width) < 1f)
        assertTrue(kotlin.math.abs(after.height - before.height) < 1f)
    }

    @Test
    fun bottomSheetTracksLiveProgressAndDetachesAfterDismiss() {
        val state = SheetBackdropState()
        var showSheet by mutableStateOf(true)
        composeRule.setContent {
            WattsTheme(darkTheme = false) {
                CompositionLocalProvider(LocalSheetBackdrop provides state) {
                    SheetBackdropHost(state = state) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (showSheet) {
                                WattsBottomSheet(onDismissRequest = { showSheet = false }) {
                                    Text("sheet content")
                                }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("sheet content").assertIsDisplayed()
        assertEquals(1, state.openCount)
        assertTrue(state.isOpen)
        assertTrue("progress should reach open state, was ${state.progress}", state.progress > 0.95f)

        // Tapping the scrim collapses the sheet and zooms the card back in immediately, in sync.
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithContentDescription("close sheet").performClick()
        composeRule.mainClock.advanceTimeBy(120L)
        composeRule.waitForIdle()
        assertTrue("mid-collapse progress should recede, was ${state.progress}", state.progress < 0.95f)
        assertTrue("mid-collapse card should still be partly open, was ${state.progress}", state.progress > 0f)

        composeRule.mainClock.autoAdvance = true
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        assertEquals(0, state.openCount)
        assertEquals(0f, state.progress)
    }

    @Test
    fun draggingSheetDownAndBackUpUpdatesBackdropLive() {
        val state = SheetBackdropState()
        composeRule.setContent {
            WattsTheme(darkTheme = false) {
                CompositionLocalProvider(LocalSheetBackdrop provides state) {
                    SheetBackdropHost(state = state) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            WattsBottomSheet(onDismissRequest = {}) {
                                Box(
                                    modifier = Modifier
                                        .height(300.dp),
                                ) {
                                    Text("draggable content")
                                }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        assertTrue("sheet should start fully open, was ${state.progress}", state.progress > 0.95f)

        val node = composeRule.onNodeWithText("draggable content")
        node.performTouchInput {
            down(center)
            moveBy(Offset(0f, 90f))
        }
        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.waitForIdle()
        val draggedDown = state.progress
        assertTrue("dragging down should zoom the card in live, was $draggedDown", draggedDown < 0.92f)
        assertTrue("partial drag should not fully close the card, was $draggedDown", draggedDown > 0.1f)

        node.performTouchInput {
            moveBy(Offset(0f, -60f))
        }
        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.waitForIdle()
        val draggedBackUp = state.progress
        assertTrue(
            "dragging back up should re-zoom the card live, was $draggedBackUp vs $draggedDown",
            draggedBackUp > draggedDown,
        )

        node.performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        assertTrue("releasing near open should settle back open, was ${state.progress}", state.progress > 0.95f)
    }

    @Test
    fun dismissButtonSlidesSheetDownBeforeCallingOnDismiss() {
        val state = SheetBackdropState()
        var showSheet by mutableStateOf(true)
        var dismissed = 0
        composeRule.setContent {
            WattsTheme(darkTheme = false) {
                CompositionLocalProvider(LocalSheetBackdrop provides state) {
                    SheetBackdropHost(state = state) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (showSheet) {
                                WattsBottomSheet(
                                    onDismissRequest = {
                                        dismissed += 1
                                        showSheet = false
                                    },
                                ) {
                                    val dismiss = rememberSheetDismiss {
                                        dismissed += 1
                                        showSheet = false
                                    }
                                    Text("sheet content")
                                    androidx.compose.material3.Button(onClick = dismiss) {
                                        Text("done sheet")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        assertTrue(state.progress > 0.95f)

        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithText("done sheet").performClick()
        composeRule.mainClock.advanceTimeBy(120L)
        composeRule.waitForIdle()
        // The sheet is sliding down and the parent has not removed it yet.
        assertEquals(0, dismissed)
        assertEquals(1, state.openCount)
        assertTrue("sheet should be mid-slide, was ${state.progress}", state.progress in 0.05f..0.9f)
        composeRule.onNodeWithText("sheet content").assertExists()

        composeRule.mainClock.autoAdvance = true
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        assertEquals(1, dismissed)
        assertEquals(0, state.openCount)
        assertEquals(0f, state.progress)
    }

    @Test
    fun predictiveBackDrivesSheetAndBackdropTogether() {
        val state = SheetBackdropState()
        var showSheet by mutableStateOf(true)
        var dispatcher: OnBackPressedDispatcher? = null
        composeRule.setContent {
            WattsTheme(darkTheme = false) {
                CompositionLocalProvider(LocalSheetBackdrop provides state) {
                    SheetBackdropHost(state = state) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (showSheet) {
                                WattsBottomSheet(onDismissRequest = { showSheet = false }) {
                                    dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                                    Text("sheet content")
                                }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        val dialogDispatcher = requireNotNull(dispatcher)
        assertTrue(state.progress > 0.95f)

        // Dragging back partway previews the collapse and zooms the card in by the same amount.
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread {
            dialogDispatcher.dispatchOnBackStarted(
                BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_LEFT),
            )
            dialogDispatcher.dispatchOnBackProgressed(
                BackEventCompat(0f, 0f, 0.5f, BackEventCompat.EDGE_LEFT),
            )
        }
        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.waitForIdle()
        assertTrue("predictive progress should shrink the card, was ${state.progress}", state.progress in 0.2f..0.8f)
        assertEquals(1, state.openCount)

        // Cancelling returns the sheet and card to fully open.
        composeRule.runOnUiThread { dialogDispatcher.dispatchOnBackCancelled() }
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()
        assertTrue("cancelled predictive back should restore the card, was ${state.progress}", state.progress > 0.95f)
        assertEquals(1, state.openCount)

        // Committing dismisses the sheet and restores the app card.
        composeRule.runOnUiThread {
            dialogDispatcher.dispatchOnBackStarted(
                BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_LEFT),
            )
            dialogDispatcher.dispatchOnBackProgressed(
                BackEventCompat(0f, 0f, 0.4f, BackEventCompat.EDGE_LEFT),
            )
        }
        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.waitForIdle()
        composeRule.runOnUiThread { dialogDispatcher.onBackPressed() }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertEquals(0, state.openCount)
        assertEquals(0f, state.progress)
    }
}
