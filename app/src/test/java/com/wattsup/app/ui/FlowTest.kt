package com.wattsup.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.swipeDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.BuildConfig
import com.wattsup.app.domain.ActiveWorkout
import com.wattsup.app.domain.ArchitectureReport
import com.wattsup.app.domain.ConnectionState
import com.wattsup.app.domain.DashboardCalculator
import com.wattsup.app.domain.GlobalSnapshot
import com.wattsup.app.domain.GlobalUiState
import com.wattsup.app.domain.Sensitivity
import com.wattsup.app.domain.Settings
import com.wattsup.app.domain.ThemeMode
import com.wattsup.app.domain.TrackingPhase
import com.wattsup.app.domain.TrackingState
import com.wattsup.app.domain.WeekStart
import com.wattsup.app.domain.Workout
import com.wattsup.app.domain.WorkoutSummary
import com.wattsup.app.ui.screens.HistoryDetailScreen
import com.wattsup.app.ui.screens.ProfileScreen
import com.wattsup.app.ui.screens.HomeScreen
import com.wattsup.app.ui.screens.OnboardingScreen
import com.wattsup.app.ui.screens.SettingsScreen
import com.wattsup.app.ui.screens.SummaryScreen
import com.wattsup.app.ui.screens.WorkoutScreen
import com.wattsup.app.ui.theme.WattsTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Robolectric Compose interaction tests over the stateless screens: onboarding choice gating,
 * callback wiring, enabled/disabled states, rest-sheet controls and settings dialogs. Screenshot
 * rendering lives in [ScreenshotTest].
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class FlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today: LocalDate = LocalDate.now()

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

    /** Presses a node, keeps it held past its hold threshold, then lifts the finger. */
    private fun holdText(text: String, holdMs: Long = 2_000L) {
        composeRule.onNodeWithText(text).performTouchInput {
            down(center)
            advanceEventTime(holdMs)
            up()
        }
        composeRule.waitForIdle()
    }

    private fun epoch(date: LocalDate, hour: Int): Long =
        LocalDateTime.of(date.year, date.monthValue, date.dayOfMonth, hour, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    private fun workout(id: String, date: LocalDate, reps: Int, sets: List<Int>, hour: Int, durationMs: Long): Workout {
        val completed = epoch(date, hour)
        return Workout(
            id = id,
            startedAt = completed - durationMs - 1_000L,
            completedAt = completed,
            localDate = date.toString(),
            reps = reps,
            sets = sets,
            durationMs = durationMs,
            restMs = 0L,
        )
    }

    private fun sampleWorkouts(): List<Workout> = listOf(
        workout("today", today, 28, listOf(10, 8, 10), 16, 92_000L),
        workout("yesterday", today.minusDays(1), 18, listOf(10, 8), 18, 55_000L),
        workout("wed", today.minusDays(2), 24, listOf(12, 12), 7, 61_000L),
        workout("older", today.minusDays(6), 20, listOf(10, 10), 12, 62_000L),
    )

    private fun sampleDashboard(empty: Boolean = false) = DashboardCalculator.compute(
        workouts = if (empty) emptyList() else sampleWorkouts(),
        today = today,
        locale = Locale.US,
    )

    private val liveGlobal = GlobalUiState(
        connection = ConnectionState.LIVE,
        snapshot = GlobalSnapshot(total = 9_727_929L, today = 12_480L, workoutsToday = 612L, updatedAt = 1_000L),
        lastUpdatedAt = 1_000L,
    )

    private fun sampleSettings(): Settings = Settings(
        onboarded = true,
        themeMode = ThemeMode.LIGHT,
        sensitivity = Sensitivity.BALANCED,
        remindersEnabled = false,
        reminderMinutes = 420,
        globalOptIn = true,
        deviceId = "11111111-1111-4111-8111-111111111111",
        serverUrl = "http://10.0.2.2:8787",
        sharedReps = 42,
        trackingSince = LocalDate.now().toString(),
    )

    // ---------------------------------------------------------------------------------------------
    // Onboarding
    // ---------------------------------------------------------------------------------------------

    @Test
    fun onboardingRequiresAnExplicitChoiceBeforeContinuing() {
        val completed = mutableListOf<Triple<Boolean, String, String>>()
        setContent {
            OnboardingScreen(onComplete = { optIn, name, avatar ->
                completed += Triple(optIn, name, avatar)
            })
        }

        // Page 1 has no final action yet.
        composeRule.onNodeWithText("continue").assertDoesNotExist()
        composeRule.onNodeWithText("let's go").performClick()
        settle()

        composeRule.onNodeWithText(
            if (BuildConfig.CAMERA_COUNTING) "hands-free reps." else "tap to count.",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("got it").performClick()
        settle()

        composeRule.onNodeWithText("your reps. your call.").assertIsDisplayed()
        // No preselect: the CTA stays disabled until a choice is made.
        composeRule.onNodeWithText("continue").assertIsNotEnabled()
        composeRule.onNodeWithText("keep it local").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("continue").assertIsEnabled().performClick()
        settle()
        composeRule.onNodeWithText("make it yours.").assertIsDisplayed()
        composeRule.onNodeWithText("skip for now").performClick()
        settle()
        assertEquals(listOf(Triple(false, "", "")), completed)
    }

    @Test
    fun onboardingCanOptIn() {
        val completed = mutableListOf<Triple<Boolean, String, String>>()
        setContent {
            OnboardingScreen(onComplete = { optIn, name, avatar ->
                completed += Triple(optIn, name, avatar)
            })
        }

        composeRule.onNodeWithText("let's go").performClick()
        settle()
        composeRule.onNodeWithText("got it").performClick()
        settle()
        composeRule.onNodeWithText("continue").assertIsNotEnabled()
        composeRule.onNodeWithText("join the global count").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("continue").assertIsEnabled().performClick()
        settle()
        composeRule.onNodeWithText("make it yours.").assertIsDisplayed()
        composeRule.onNodeWithText("start moving").performClick()
        settle()

        assertEquals(listOf(Triple(true, "", "")), completed)
    }

    @Test
    fun onboardingCanSetOptionalNameAndShowsPhotoPicker() {
        val completed = mutableListOf<Triple<Boolean, String, String>>()
        setContent {
            OnboardingScreen(onComplete = { optIn, name, photo ->
                completed += Triple(optIn, name, photo)
            })
        }
        composeRule.onNodeWithText("let's go").performClick()
        settle()
        composeRule.onNodeWithText("got it").performClick()
        settle()
        composeRule.onNodeWithText("keep it local").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("continue").performClick()
        settle()
        composeRule.onNodeWithContentDescription("choose profile photo").assertExists()
        composeRule.onNode(hasSetTextAction()).performTextInput("Alex")
        composeRule.onNodeWithText("start moving").performClick()
        settle()

        assertEquals(listOf(Triple(false, "Alex", "")), completed)
    }

    // ---------------------------------------------------------------------------------------------
    // Home
    // ---------------------------------------------------------------------------------------------

    @Test
    fun homeShowsLiveCountsAndWiresPrimaryActions() {
        var started = 0
        var profile = 0
        var history = 0
        var progress = 0
        var settings = 0
        setContent {
            HomeScreen(
                dashboard = sampleDashboard(),
                global = liveGlobal,
                onStartWorkout = { started += 1 },
                onOpenProfile = { profile += 1 },
                onOpenHistory = { history += 1 },
                onOpenProgress = { progress += 1 },
                onOpenSettings = { settings += 1 },
            )
        }

        composeRule.onNodeWithText("global push-ups").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("9,727,929").assertIsDisplayed()
        composeRule.onNodeWithText("today", substring = false).assertIsDisplayed()
        composeRule.onNodeWithText("TODAY +12,480").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("your progress", substring = true).assertExists()
        composeRule.onNodeWithText("your progress").assertExists()

        composeRule.onNodeWithText("start workout").performClick()
        composeRule.onNodeWithContentDescription("your profile").performClick()
        composeRule.onNodeWithContentDescription("today's push-ups").performClick()
        composeRule.onNodeWithContentDescription("open progress").performClick()
        composeRule.onNodeWithContentDescription("settings").performClick()
        settle()

        assertEquals(1, started)
        assertEquals(1, profile)
        assertEquals(1, history)
        assertEquals(1, progress)
        assertEquals(1, settings)
    }

    // ---------------------------------------------------------------------------------------------
    // Workout
    // ---------------------------------------------------------------------------------------------

    private fun activeWorkout(currentReps: Int = 5) = ActiveWorkout(
        id = "session",
        startedAt = 0L,
        setNumber = 1,
        currentReps = currentReps,
        completedSets = emptyList(),
        elapsedMs = 12_000L,
        repPulse = currentReps,
    )

    @Test
    fun workoutManualControlsRespectAvailabilityAndFireCallbacks() {
        var added = 0
        var finishedSet = 0
        var pausedToggles = 0
        var cameraToggles = 0
        var ended = 0

        setContent {
            WorkoutScreen(
                active = activeWorkout(currentReps = 0),
                tracking = TrackingState(enabled = false),
                cameraActive = false,
                showCameraNudge = true,
                nudgeText = "camera off · counting manually",
                nudgeActionLabel = "allow camera",
                onNudgeAction = {},
                onToggleCamera = { cameraToggles += 1 },
                onTogglePause = { pausedToggles += 1 },
                onAddRep = { added += 1 },
                onFinishSet = { finishedSet += 1 },
                onAddRest = {},
                onSkipRest = {},
                onFinishWorkout = { ended += 1 },
            )
        }

        composeRule.onNodeWithText("camera off · counting manually").assertIsDisplayed()
        composeRule.onNodeWithText("allow camera").assertIsDisplayed()
        // Zero reps in the current set: hold-to-finish is disabled, manual +1 and controls work.
        composeRule.onNodeWithText("finish set").assertIsNotEnabled().performClick()
        composeRule.onNodeWithContentDescription("add a rep").performClick()
        composeRule.onNodeWithContentDescription("pause workout").performClick()
        composeRule.onNodeWithContentDescription("turn camera on").performClick()
        settle()
        assertEquals(1, added)
        assertEquals(0, finishedSet)
        assertEquals(1, pausedToggles)
        assertEquals(1, cameraToggles)
        assertEquals(0, ended)

        // The close button opens a confirmation modal instead of ending immediately.
        composeRule.onNodeWithContentDescription("end workout").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("leave without a workout?").assertIsDisplayed()
        assertEquals(0, ended)
        composeRule.onNodeWithText("keep going").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("leave without a workout?").assertDoesNotExist()

        // Finishing from the modal requires the short hold.
        composeRule.onNodeWithContentDescription("end workout").performClick()
        composeRule.waitForIdle()
        holdText("finish")
        settle()
        assertEquals(1, ended)
    }

    @Test
    fun finishWorkoutDrawerOpensAndCanBeDraggedDownToDismiss() {
        var ended = 0
        setContent {
            WorkoutScreen(
                active = activeWorkout(currentReps = 5),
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
                onFinishWorkout = { ended += 1 },
            )
        }
        composeRule.onNodeWithContentDescription("end workout").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("finish this session?").assertExists()
        composeRule.onNodeWithTag("finishSessionDrawer").performTouchInput { swipeDown() }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("finish this session?").assertDoesNotExist()
        assertEquals(0, ended)
    }

    @Test
    fun workoutWithRepsEnablesFinishSetAndPausedStateShowsResume() {
        var finishedSet = 0
        var pauseToggles = 0
        setContent {
            WorkoutScreen(
                active = activeWorkout(currentReps = 5).copy(paused = true),
                tracking = TrackingState(enabled = true, phase = TrackingPhase.UP, faceFound = true, depth = 0.4f),
                cameraActive = true,
                showCameraNudge = false,
                nudgeText = "",
                nudgeActionLabel = null,
                onNudgeAction = {},
                onToggleCamera = {},
                onTogglePause = { pauseToggles += 1 },
                onAddRep = {},
                onFinishSet = { finishedSet += 1 },
                onAddRest = {},
                onSkipRest = {},
                onFinishWorkout = {},
            )
        }

        // While paused: chip overrides tracking, resume control is shown, finish set disabled.
        composeRule.onNodeWithText("paused").assertIsDisplayed()
        composeRule.onNodeWithText("PAUSED").assertIsDisplayed()
        composeRule.onNodeWithText("finish set").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("resume workout").performClick()
        composeRule.onNodeWithContentDescription("turn camera off").assertIsDisplayed()
        settle()
        assertEquals(0, finishedSet)
        assertEquals(1, pauseToggles)
    }

    @Test
    fun workoutFinishSetEnabledWhenCounting() {
        var finishedSet = 0
        setContent {
            WorkoutScreen(
                active = activeWorkout(currentReps = 5),
                tracking = TrackingState(enabled = true, phase = TrackingPhase.DOWN, faceFound = true, depth = 0.9f),
                cameraActive = true,
                showCameraNudge = false,
                nudgeText = "",
                nudgeActionLabel = null,
                onNudgeAction = {},
                onToggleCamera = {},
                onTogglePause = {},
                onAddRep = {},
                onFinishSet = { finishedSet += 1 },
                onAddRest = {},
                onSkipRest = {},
                onFinishWorkout = {},
            )
        }
        composeRule.onNodeWithText("counting").assertIsDisplayed()
        composeRule.onNodeWithText("finish set").assertIsEnabled()
        // A quick tap is not enough to finish a set.
        composeRule.onNodeWithText("finish set").performClick()
        composeRule.waitForIdle()
        assertEquals(0, finishedSet)
        // Holding for the full short duration completes the hold action exactly once.
        holdText("finish set")
        settle()
        assertEquals(1, finishedSet)
    }

    @Test
    fun preparingStateShowsCountdownAndSkipStartsTheSet() {
        var skipped = 0
        setContent {
            WorkoutScreen(
                active = ActiveWorkout(
                    id = "prep",
                    startedAt = 0L,
                    setNumber = 1,
                    preparing = true,
                    prepareRemainingMs = 2_100L,
                ),
                tracking = TrackingState(enabled = true, phase = TrackingPhase.CALIBRATING, faceFound = false),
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
                onSkipPrepare = { skipped += 1 },
            )
        }
        composeRule.onNodeWithText("get into plank position.").assertIsDisplayed()
        composeRule.onNodeWithText("phone on the floor, facing you. counting starts in a moment.").assertIsDisplayed()
        // During the countdown only the countdown controls are available.
        composeRule.onNodeWithText("finish set").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("add a rep").assertDoesNotExist()
        composeRule.onNodeWithText("start now").performClick()
        settle()
        assertEquals(1, skipped)
    }

    @Test
    fun restSheetShowsLoggedSetAndWiresRestActions() {
        var addedRest = 0
        var skipped = 0
        var finished = 0
        setContent {
            WorkoutScreen(
                active = activeWorkout(currentReps = 0).copy(
                    setNumber = 2,
                    completedSets = listOf(14),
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
                onAddRest = { addedRest += 1 },
                onSkipRest = { skipped += 1 },
                onFinishWorkout = { finished += 1 },
            )
        }

        composeRule.onNodeWithContentDescription("set 1 logged.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("14 reps").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("0:29").assertIsDisplayed()
        composeRule.onNodeWithText("+30s").performClick()
        composeRule.onNodeWithText("skip rest").performClick()
        settle()
        assertEquals(1, addedRest)
        assertEquals(1, skipped)
        assertEquals(0, finished)

        // Finishing from the rest sheet opens the confirmation modal; keep going leaves it open.
        composeRule.onNodeWithText("finish workout").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("finish this session?").assertIsDisplayed()
        assertEquals(0, finished)
        composeRule.onNodeWithText("keep going").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("finish this session?").assertDoesNotExist()

        // Finishing requires the hold action in the modal.
        composeRule.onNodeWithText("finish workout").performClick()
        composeRule.waitForIdle()
        holdText("finish")
        settle()
        assertEquals(1, finished)
    }

    // ---------------------------------------------------------------------------------------------
    // Summary, History, detail
    // ---------------------------------------------------------------------------------------------

    @Test
    fun summaryShowsPersonalBestAndWiresShareDone() {
        val summaryWorkout = sampleWorkouts().first()
        val shared = mutableListOf<Workout>()
        var done = 0
        setContent {
            SummaryScreen(
                summary = WorkoutSummary(summaryWorkout, isPersonalBest = true),
                onShare = { shared += it },
                onDone = { done += 1 },
            )
        }

        composeRule.onNodeWithText("WORKOUT COMPLETE").assertDoesNotExist()
        composeRule.onNodeWithText("SET LOGGED").assertDoesNotExist()
        composeRule.onNodeWithText("PERSONAL BEST").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("28").assertIsDisplayed()
        composeRule.onNodeWithText("ACTIVE TIME").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("back home").assertDoesNotExist()
        composeRule.onNodeWithText("share result").performScrollTo().performClick()
        composeRule.onNodeWithText("done").performScrollTo().performClick()
        settle()

        assertEquals(listOf(summaryWorkout), shared)
        assertEquals(1, done)
    }

    @Test
    fun historyEmptyStateStartsWorkoutWithoutHeaderBackButton() {
        var started = 0
        setContent {
            ProfileScreen(
                dashboard = sampleDashboard(empty = true),
                onBack = {},
                onStartWorkout = { started += 1 },
                onOpenWorkout = {},
            )
        }
        composeRule.onNodeWithContentDescription("back").assertDoesNotExist()
        composeRule.onNodeWithText("history").performClick()
        settle()

        composeRule.onNodeWithText("no workouts yet.").assertIsDisplayed()
        composeRule.onNodeWithText("start a set").performClick()
        settle()

        assertEquals(1, started)
    }

    @Test
    fun historyRowsOpenTheTappedWorkout() {
        val opened = mutableListOf<String>()
        setContent {
            ProfileScreen(
                dashboard = sampleDashboard(),
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = { opened += it },
            )
        }
        composeRule.onNodeWithText("history").performClick()
        settle()

        composeRule.onNodeWithText("last 7 days").assertIsDisplayed()
        // "1m 1s" appears only on the 2-day-old 24-rep workout.
        composeRule.onNodeWithContentDescription("1m 1s").performScrollTo().performClick()
        settle()
        assertEquals(listOf("wed"), opened)
    }

    @Test
    fun historyHeatmapShowsGridAndFirstDayEmoji() {
        setContent {
            ProfileScreen(
                dashboard = sampleDashboard(),
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
                trackingSince = today.minusDays(4),
                weekStart = WeekStart.SUNDAY,
                today = today,
            )
        }
        composeRule.onNodeWithText("progress").performClick()
        settle()
        composeRule.onNodeWithText("your progress").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("your progress", substring = true).assertExists()
        composeRule.onNodeWithText("last 15 weeks").assertDoesNotExist()
        composeRule.onAllNodesWithText("🐣").onFirst().assertExists()
        composeRule.onNodeWithText("reps").assertExists()
        composeRule.onAllNodesWithText("active days").onFirst().assertExists()
        composeRule.onNodeWithText("best day").assertExists()
        composeRule.onNodeWithText("calendar").assertDoesNotExist()
    }

    @Test
    fun historyHeatmapDayOpensDayLogsAndAchievements() {
        val since = today.minusDays(4)
        val opened = mutableListOf<String>()
        setContent {
            ProfileScreen(
                dashboard = sampleDashboard(),
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = { opened += it },
                trackingSince = since,
                weekStart = WeekStart.SUNDAY,
                today = today,
            )
        }
        composeRule.onNodeWithText("progress").performClick()
        settle()
        val todayDescription = com.wattsup.app.ui.components.heatmapDayDescription(
            com.wattsup.app.domain.HeatmapDay(
                date = today,
                reps = 28,
                level = 3,
                isToday = true,
                isFuture = false,
                isBeforeTracking = false,
            ),
        )
        composeRule.onNodeWithContentDescription(todayDescription).performClick()
        settle()
        composeRule.onNodeWithText("today", substring = true).assertIsDisplayed()
        // The logged workout card opens the session detail and dismisses the day drawer.
        composeRule.onNodeWithTag("heatmapWorkoutLog-today").performClick()
        settle()
        assertEquals(listOf("today"), opened)
        composeRule.onNodeWithText("done").assertDoesNotExist()

        // The tracking start day carries the rotated day-one achievement badge and its log.
        val firstDescription = com.wattsup.app.ui.components.heatmapDayDescription(
            com.wattsup.app.domain.HeatmapDay(
                date = since,
                reps = 0,
                level = 0,
                isToday = false,
                isFuture = false,
                isBeforeTracking = false,
                isFirstDay = true,
            ),
        )
        composeRule.onNodeWithContentDescription(firstDescription).performClick()
        settle()
        composeRule.onNodeWithText("day one").assertIsDisplayed()
        composeRule.onNodeWithText("the first day of your tracking journey").assertIsDisplayed()
        composeRule.onAllNodesWithText("🐣").onFirst().assertExists()
    }

    @Test
    fun historyDetailDeleteNeedsConfirmationAndShares() {
        val selected = sampleWorkouts().first { it.id == "wed" }
        val shared = mutableListOf<Workout>()
        var deleted = 0
        setContent {
            HistoryDetailScreen(
                workout = selected,
                isPersonalBest = true,
                onShare = { shared += it },
                onDelete = { deleted += 1 },
                achievements = listOf(
                    com.wattsup.app.domain.SessionAchievement(
                        key = "badge:set_of_twenty:wed",
                        emoji = "🔥",
                        label = "set of twenty",
                        description = "completed a single set of 20+ reps",
                        major = true,
                    ),
                ),
            )
        }

        composeRule.onNodeWithText("PERSONAL BEST").assertIsDisplayed()
        composeRule.onNodeWithText("WORKOUT").assertDoesNotExist()
        composeRule.onNodeWithText("ACHIEVEMENTS EARNED").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("set of twenty").assertExists()
        composeRule.onNodeWithText("share result").performScrollTo().performClick()
        settle()
        assertEquals(listOf(selected), shared)

        // Open via the text action, cancel: nothing is deleted.
        composeRule.onNodeWithText("delete workout").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("delete this workout?").assertIsDisplayed()
        composeRule.onNodeWithText("keep it").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("delete this workout?").assertDoesNotExist()
        assertEquals(0, deleted)
        assertTrue(shared.size == 1)

        // Open again and confirm: deletion fires exactly once.
        composeRule.onNodeWithText("delete workout").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("delete").performClick()
        composeRule.waitForIdle()
        assertEquals(1, deleted)
    }

    @Test
    fun wrongArchitectureScreenExplainsTheMismatchAndOpensReleases() {
        var opened = 0
        setContent {
            WrongArchitectureScreen(
                report = ArchitectureReport(
                    deviceAbis = listOf("armeabi-v7a"),
                    apkAbis = listOf("arm64-v8a"),
                ),
                onOpenReleases = { opened += 1 },
            )
        }
        composeRule.onNodeWithText("this APK doesn't fit your phone.").assertIsDisplayed()
        composeRule.onNodeWithText("arm64-v8a").assertIsDisplayed()
        composeRule.onNodeWithText("armeabi-v7a").assertIsDisplayed()
        composeRule.onNodeWithText("open releases").performClick()
        composeRule.waitForIdle()
        assertEquals(1, opened)
    }

    // ---------------------------------------------------------------------------------------------
    // Settings
    // ---------------------------------------------------------------------------------------------

    @Test
    fun settingsSegmentsTogglesAndDialogsDelegateToCallbacks() {
        val themes = mutableListOf<ThemeMode>()
        val sensitivities = mutableListOf<Sensitivity>()
        var remindersEnabled: Boolean? = null
        var globalOptIn: Boolean? = null
        var hapticsEnabled: Boolean? = null
        var clearCount = 0
        val weekStarts = mutableListOf<WeekStart>()
        setContent {
            SettingsScreen(
                // Reminders start on so tapping turns them off without requesting the runtime
                // notification permission; sharing starts off so tapping turns it on.
                settings = sampleSettings().copy(remindersEnabled = true, globalOptIn = false),
                global = liveGlobal,
                dashboard = sampleDashboard(),
                onBack = {},
                onSetTheme = { themes += it },
                onSetSensitivity = { sensitivities += it },
                onSetRemindersEnabled = { remindersEnabled = it },
                onSetReminderMinutes = {},
                onSetGlobalOptIn = { globalOptIn = it },
                onSetServerUrl = {},
                onClearHistory = { clearCount += 1 },
                onSetWeekStart = { weekStarts += it },
                onSetHapticsEnabled = { hapticsEnabled = it },
            )
        }

        composeRule.onNodeWithText("settings").assertIsDisplayed()
        // Segments.
        composeRule.onNodeWithText("dark").performClick()
        if (BuildConfig.CAMERA_COUNTING) {
            composeRule.onNodeWithText("strict").performScrollTo().performClick()
            settle()
            assertEquals(listOf(Sensitivity.STRICT), sensitivities)
        } else {
            composeRule.onNodeWithText("manual counting").performScrollTo().assertIsDisplayed()
            assertTrue(sensitivities.isEmpty())
        }
        settle()
        assertEquals(listOf(ThemeMode.DARK), themes)

        // Week start option lives in Settings and reports the selected day.
        composeRule.onNodeWithText("monday").performScrollTo().performClick()
        settle()
        assertEquals(listOf(WeekStart.MONDAY), weekStarts)

        // Labeled switches: reminders turns off, sharing turns on, haptics toggles off.
        composeRule.onNodeWithContentDescription("daily nudge").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("share my reps").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("haptic feedback").performScrollTo().performClick()
        settle()
        assertEquals(false, remindersEnabled)
        assertEquals(true, globalOptIn)
        assertEquals(false, hapticsEnabled)

        // Counting guide (full edition) opens and closes; the lite edition has no camera guide.
        if (BuildConfig.CAMERA_COUNTING) {
            composeRule.onNodeWithText("counting guide").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("got it").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("got it").assertDoesNotExist()
        } else {
            composeRule.onNodeWithText("counting guide").assertDoesNotExist()
        }

        // Privacy dialog.
        composeRule.onNodeWithText("privacy").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("privacy, plainly.").assertIsDisplayed()
        composeRule.onNodeWithText("stays on this phone").assertIsDisplayed()
        composeRule.onNodeWithText("close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("privacy, plainly.").assertDoesNotExist()

        // Your data now lives inside the collapsible Advanced card at the bottom of Settings.
        composeRule.onNodeWithText("advanced").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("advanced").assertIsDisplayed()

        // Clear history: cancel first, then confirm.
        composeRule.onNodeWithText("clear local history").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("keep it").performClick()
        composeRule.waitForIdle()
        assertEquals(0, clearCount)
        composeRule.onNodeWithText("clear local history").performScrollTo().performClick()
        composeRule.waitForIdle()
        // Quick tap on the destructive hold button must not clear anything.
        composeRule.onNodeWithText("clear").performClick()
        composeRule.waitForIdle()
        assertEquals(0, clearCount)
        composeRule.onNodeWithText("clear").performTouchInput {
            down(center)
            advanceEventTime(2_000L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(1, clearCount)
    }

    @Test
    fun settingsServerDialogValidatesUrlBeforeSaving() {
        val savedUrls = mutableListOf<String>()
        setContent {
            SettingsScreen(
                settings = sampleSettings(),
                global = liveGlobal,
                dashboard = sampleDashboard(),
                onBack = {},
                onSetTheme = {},
                onSetSensitivity = {},
                onSetRemindersEnabled = {},
                onSetReminderMinutes = {},
                onSetGlobalOptIn = {},
                onSetServerUrl = { savedUrls += it },
                onClearHistory = {},
            )
        }

        composeRule.onNodeWithText("connection").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("global counter server").assertIsDisplayed()
        // All actions must stay on screen even in the taller server drawer.
        composeRule.onNodeWithText("cancel").assertIsDisplayed()
        composeRule.onNodeWithText("save").assertIsDisplayed()

        val field = composeRule.onNode(hasSetTextAction())
        field.performTextClearance()
        field.performTextInput("not a url")
        composeRule.onNodeWithText("save").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("use a full http:// or https:// URL").assertIsDisplayed()
        assertTrue(savedUrls.isEmpty())

        field.performTextClearance()
        field.performTextInput("https://counter.example.com/")
        composeRule.onNodeWithText("save").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("https://counter.example.com"), savedUrls)
        composeRule.onNodeWithText("global counter server").assertDoesNotExist()
    }

    @Test
    fun settingsShowsBackupResultDialogAndDismissesIt() {
        var dismissed = 0
        setContent {
            SettingsScreen(
                settings = sampleSettings(),
                global = liveGlobal,
                dashboard = sampleDashboard(),
                onBack = {},
                onSetTheme = {},
                onSetSensitivity = {},
                onSetRemindersEnabled = {},
                onSetReminderMinutes = {},
                onSetGlobalOptIn = {},
                onSetServerUrl = {},
                onClearHistory = {},
                backupMessage = "backup saved with 2 workouts. history starts 2026-12-18.",
                onDismissBackupMessage = { dismissed += 1 },
            )
        }
        composeRule.onNodeWithText("backup saved with 2 workouts. history starts 2026-12-18.").assertIsDisplayed()
        composeRule.onNodeWithText("ok").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test
    fun settingsWithoutHistoryDisablesClearRow() {
        var cleared = 0
        setContent {
            SettingsScreen(
                settings = sampleSettings().copy(sharedReps = 0, trackingSince = LocalDate.now().toString()),
                global = liveGlobal,
                dashboard = sampleDashboard(empty = true),
                onBack = {},
                onSetTheme = {},
                onSetSensitivity = {},
                onSetRemindersEnabled = {},
                onSetReminderMinutes = {},
                onSetGlobalOptIn = {},
                onSetServerUrl = {},
                onClearHistory = { cleared += 1 },
            )
        }
        composeRule.onNodeWithText("advanced").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("no saved workouts on this phone.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("clear local history").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("clear local history?").assertDoesNotExist()
        assertFalse(cleared != 0)
    }
}
