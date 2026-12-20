package com.wattsup.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.wattsup.app.domain.AchievementCalculator
import com.wattsup.app.domain.ActiveWorkout
import com.wattsup.app.domain.ConnectionState
import com.wattsup.app.domain.DashboardCalculator
import com.wattsup.app.domain.GlobalSnapshot
import com.wattsup.app.domain.GlobalUiState
import com.wattsup.app.domain.HeatmapCalculator
import com.wattsup.app.domain.Sensitivity
import com.wattsup.app.domain.Settings
import com.wattsup.app.domain.ThemeMode
import com.wattsup.app.domain.TrackingPhase
import com.wattsup.app.domain.TrackingState
import com.wattsup.app.domain.Workout
import com.wattsup.app.domain.WeekStart
import com.wattsup.app.domain.WorkoutSummary
import com.wattsup.app.domain.AchievementCelebration
import com.wattsup.app.domain.AchievementUnlock
import com.wattsup.app.ui.components.AchievementCelebrationOverlay
import com.wattsup.app.ui.components.FaceDistanceArt
import com.wattsup.app.ui.components.FakeCameraPreview
import com.wattsup.app.ui.screens.HistoryDetailScreen
import com.wattsup.app.ui.screens.ProfileScreen
import com.wattsup.app.ui.screens.HomeScreen
import com.wattsup.app.ui.screens.OnboardingScreen
import com.wattsup.app.ui.screens.SettingsScreen
import com.wattsup.app.ui.screens.SummaryScreen
import com.wattsup.app.ui.screens.WorkoutScreen
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.WattsTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale
import java.util.TimeZone
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Real Compose renders through Robolectric Native Graphics + Roborazzi. Run with
 * `./gradlew :app:recordRoborazziDebug` to refresh PNGs under `app/build/outputs/roborazzi`, then
 * copy the selected set into `docs/screenshots`. All screenshots use a 412 × 915 dp viewport
 * (xhdpi) and fixed sample data independent of the machine clock.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class ScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 18)

    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    // ---------------------------------------------------------------------------------------------
    // Sample data
    // ---------------------------------------------------------------------------------------------

    private fun epoch(date: LocalDate, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(date.year, date.monthValue, date.dayOfMonth, hour, minute)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()

    private fun workout(
        id: String,
        date: LocalDate,
        reps: Int,
        sets: List<Int>,
        hour: Int = 9,
        minute: Int = 0,
        durationMs: Long = 60_000L,
        restMs: Long = 0L,
    ): Workout {
        val completed = epoch(date, hour, minute)
        return Workout(
            id = id,
            startedAt = completed - durationMs - restMs - 1_000L,
            completedAt = completed,
            localDate = date.toString(),
            reps = reps,
            sets = sets,
            durationMs = durationMs,
            restMs = restMs,
        )
    }

    private fun sampleWorkouts(): List<Workout> = listOf(
        workout("today", today, 28, listOf(10, 8, 10), hour = 16, minute = 17, durationMs = 92_000, restMs = 28_000),
        workout("thu", today.minusDays(1), 18, listOf(10, 8), hour = 18, minute = 5, durationMs = 55_000),
        workout("wed", LocalDate.of(2026, 12, 16), 24, listOf(12, 12), hour = 7, minute = 5, durationMs = 61_000),
        workout("tue", LocalDate.of(2026, 12, 15), 14, listOf(14), hour = 8, minute = 20, durationMs = 38_000),
        workout("sun", LocalDate.of(2026, 12, 13), 12, listOf(12), hour = 10, minute = 0, durationMs = 33_000),
        workout("nov", LocalDate.of(2026, 11, 30), 20, listOf(10, 10), hour = 12, minute = 0, durationMs = 62_000),
        workout("oct", LocalDate.of(2026, 10, 12), 24, listOf(12, 12), hour = 17, minute = 30, durationMs = 66_000),
    )

    private fun dashboard(empty: Boolean = false) = DashboardCalculator.compute(
        workouts = if (empty) emptyList() else sampleWorkouts(),
        today = today,
        locale = Locale.US,
    )

    private fun sampleHeatmap() = HeatmapCalculator.compute(
        workouts = sampleWorkouts(),
        today = today,
        weekStart = WeekStart.SUNDAY,
        trackingSince = LocalDate.of(2026, 11, 1),
        scrollableHistory = true,
    )

    private fun liveGlobal(): GlobalUiState = GlobalUiState(
        connection = ConnectionState.LIVE,
        snapshot = GlobalSnapshot(
            total = 9_727_929L,
            today = 12_480L,
            workoutsToday = 612L,
            updatedAt = epoch(today, 16, 18),
        ),
        lastUpdatedAt = epoch(today, 16, 18),
    )

    private fun offlineGlobal(): GlobalUiState {
        val now = System.currentTimeMillis()
        return GlobalUiState(
            connection = ConnectionState.OFFLINE,
            snapshot = GlobalSnapshot(total = 9_727_929L, today = 12_480L, workoutsToday = 612L, updatedAt = now - 300_000L),
            lastUpdatedAt = now - 300_000L,
        )
    }

    private fun sampleSettings(mode: ThemeMode): Settings = Settings(
        onboarded = true,
        themeMode = mode,
        sensitivity = Sensitivity.BALANCED,
        remindersEnabled = true,
        reminderMinutes = 7 * 60,
        globalOptIn = true,
        deviceId = "11111111-1111-4111-8111-111111111111",
        serverUrl = "http://10.0.2.2:8787",
        sharedReps = 84,
        weekStart = WeekStart.SUNDAY,
        trackingSince = "2026-11-01",
    )

    // ---------------------------------------------------------------------------------------------
    // Capture helpers
    // ---------------------------------------------------------------------------------------------

    private fun setScreen(dark: Boolean = false, content: @Composable () -> Unit) {
        composeRule.setContent {
            WattsTheme(darkTheme = dark) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(WattsTheme.colors.paper),
                ) {
                    content()
                }
            }
        }
        settle()
    }

    private fun settle() {
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_500L)
        composeRule.waitForIdle()
    }

    private fun capture(name: String) {
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    // ---------------------------------------------------------------------------------------------
    // Onboarding
    // ---------------------------------------------------------------------------------------------

    @Test
    fun onboardingWelcome() {
        setScreen { OnboardingScreen(onComplete = { _, _, _ -> }) }
        capture("01-onboarding-welcome")
    }

    @Test
    fun onboardingCounting() {
        setScreen { OnboardingScreen(onComplete = { _, _, _ -> }) }
        composeRule.onNodeWithText("let's go").performClick()
        settle()
        capture("02-onboarding-counting")
    }

    @Test
    fun onboardingOptInSelected() {
        setScreen { OnboardingScreen(onComplete = { _, _, _ -> }) }
        composeRule.onNodeWithText("let's go").performClick()
        settle()
        composeRule.onNodeWithText("got it").performClick()
        settle()
        composeRule.onNodeWithText("join the global count").performClick()
        settle()
        capture("03-onboarding-optin")
    }

    @Test
    fun onboardingProfileSetup() {
        setScreen { OnboardingScreen(onComplete = { _, _, _ -> }) }
        composeRule.onNodeWithText("let's go").performClick()
        settle()
        composeRule.onNodeWithText("got it").performClick()
        settle()
        composeRule.onNodeWithText("join the global count").performClick()
        settle()
        composeRule.onNodeWithText("continue").performClick()
        settle()
        capture("23-onboarding-profile")
    }

    // ---------------------------------------------------------------------------------------------
    // Home
    // ---------------------------------------------------------------------------------------------

    @Test
    fun homeLight() {
        setScreen(dark = false) {
            HomeScreen(
                dashboard = dashboard(),
                global = liveGlobal(),
                onStartWorkout = {},
                onOpenProfile = {},
                onOpenHistory = {},
                onOpenProgress = {},
                onOpenSettings = {},
                heatmap = sampleHeatmap(),
            )
        }
        capture("04-home-light")
    }

    @Test
    fun homeDark() {
        setScreen(dark = true) {
            HomeScreen(
                dashboard = dashboard(),
                global = liveGlobal(),
                onStartWorkout = {},
                onOpenProfile = {},
                onOpenHistory = {},
                onOpenProgress = {},
                onOpenSettings = {},
                heatmap = sampleHeatmap(),
            )
        }
        capture("05-home-dark-live")
    }

    @Test
    fun homeOfflineWithCachedCount() {
        setScreen(dark = false) {
            HomeScreen(
                dashboard = dashboard(),
                global = offlineGlobal(),
                onStartWorkout = {},
                onOpenProfile = {},
                onOpenHistory = {},
                onOpenProgress = {},
                onOpenSettings = {},
                heatmap = sampleHeatmap(),
            )
        }
        capture("06-home-offline")
    }

    // ---------------------------------------------------------------------------------------------
    // Active workout
    // ---------------------------------------------------------------------------------------------

    private fun countingWorkout() = ActiveWorkout(
        id = "session",
        startedAt = 0L,
        setNumber = 2,
        currentReps = 14,
        completedSets = listOf(10),
        paused = false,
        resting = false,
        elapsedMs = 92_000L,
        restMs = 31_000L,
        repPulse = 14,
    )

    @Test
    fun workoutPrepare() {
        setScreen(dark = false) {
            WorkoutScreen(
                active = ActiveWorkout(
                    id = "prepare",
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
                onSkipPrepare = {},
                preview = { FakeCameraPreview(modifier = Modifier.fillMaxSize()) },
            )
        }
        capture("17-workout-prepare")
    }

    @Test
    fun workoutCounting() {
        setScreen(dark = false) {
            WorkoutScreen(
                active = countingWorkout(),
                tracking = TrackingState(
                    enabled = true,
                    phase = TrackingPhase.UP,
                    faceFound = true,
                    depth = 0.56f,
                    calibratingProgress = 1f,
                    baseline = 0.2f,
                ),
                cameraActive = true,
                showCameraNudge = false,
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
                preview = { FakeCameraPreview(modifier = Modifier.fillMaxSize()) },
            )
        }
        capture("07-workout-counting")
    }

    @Test
    fun workoutRest() {
        setScreen(dark = false) {
            WorkoutScreen(
                active = countingWorkout().copy(
                    currentReps = 0,
                    completedSets = listOf(14),
                    setNumber = 2,
                    resting = true,
                    restRemainingMs = 28_400L,
                    restMs = 1_600L,
                    elapsedMs = 74_000L,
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
                preview = { FakeCameraPreview(modifier = Modifier.fillMaxSize()) },
            )
        }
        capture("08-workout-rest")
    }

    @Test
    fun workoutManualModeNoCamera() {
        setScreen(dark = false) {
            WorkoutScreen(
                active = ActiveWorkout(
                    id = "manual",
                    startedAt = 0L,
                    setNumber = 1,
                    currentReps = 7,
                    completedSets = emptyList(),
                    elapsedMs = 18_000L,
                    repPulse = 7,
                ),
                tracking = TrackingState(enabled = false, phase = TrackingPhase.CALIBRATING, faceFound = false),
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
                preview = null,
            )
        }
        capture("09-workout-manual")
    }

    // ---------------------------------------------------------------------------------------------
    // Summary, History, detail
    // ---------------------------------------------------------------------------------------------

    @Test
    fun summaryPersonalBest() {
        val summaryWorkout = sampleWorkouts().first()
        setScreen(dark = false) {
            SummaryScreen(
                summary = WorkoutSummary(workout = summaryWorkout, isPersonalBest = true),
                onShare = {},
                onDone = {},
            )
        }
        capture("10-summary-personal-best")
    }

    @Test
    @Config(qualifiers = "w412dp-h1600dp-xhdpi")
    fun historyPopulatedTall() {
        setScreen(dark = false) {
            ProfileScreen(
                dashboard = dashboard(),
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
            )
        }
        composeRule.onNodeWithText("history").performClick()
        settle()
        capture("11-history")
    }

    @Test
    @Config(qualifiers = "w412dp-h1800dp-xhdpi")
    fun profileAchievements() {
        setScreen(dark = false) {
            ProfileScreen(
                dashboard = dashboard(),
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
                profileName = "Alex",
                profilePhoto = "",
                trackingSince = LocalDate.of(2026, 11, 1),
                weekStart = WeekStart.SUNDAY,
                today = today,
            )
        }
        capture("24-profile-achievements")
    }

    @Test
    @Config(qualifiers = "w412dp-h1050dp-xhdpi")
    fun profileAchievementsDark() {
        setScreen(dark = true) {
            ProfileScreen(
                dashboard = dashboard(),
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
                profileName = "Jordan",
                profilePhoto = "",
                trackingSince = LocalDate.of(2026, 11, 1),
                weekStart = WeekStart.SUNDAY,
                today = today,
            )
        }
        capture("25-profile-achievements-dark")
    }

    @Test
    fun achievementCelebrationMajor() {
        composeRule.mainClock.autoAdvance = false
        setScreen(dark = true) {
            AchievementCelebrationOverlay(
                celebration = AchievementCelebration(
                    unlock = AchievementUnlock(
                        key = "lifetime_reps:10000",
                        achievementId = "lifetime_reps",
                        label = "ten thousand",
                        description = "10,000 lifetime reps",
                        emoji = "👑",
                        date = today,
                        major = true,
                        threshold = 10_000,
                        unit = "reps",
                    ),
                ),
                onDismiss = {},
            )
        }
        composeRule.mainClock.advanceTimeBy(650L)
        composeRule.waitForIdle()
        capture("26-achievement-celebration")
    }

    @Test
    @Config(qualifiers = "w412dp-h1050dp-xhdpi")
    fun historyHeatmap() {
        setScreen(dark = false) {
            ProfileScreen(
                dashboard = dashboard(),
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
                trackingSince = LocalDate.of(2026, 11, 1),
                weekStart = WeekStart.SUNDAY,
                today = today,
            )
        }
        composeRule.onNodeWithText("progress").performClick()
        settle()
        capture("18-history-heatmap")
    }

    @Test
    fun historyEmpty() {
        setScreen(dark = false) {
            ProfileScreen(
                dashboard = dashboard(empty = true),
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
            )
        }
        composeRule.onNodeWithText("history").performClick()
        settle()
        capture("12-history-empty")
    }

    @Test
    fun historyDetail() {
        val selected = sampleWorkouts().first { it.localDate == "2026-12-16" }
        val summary = AchievementCalculator.compute(
            workouts = sampleWorkouts(),
            trackingSince = LocalDate.of(2026, 11, 1),
            today = today,
            weekStart = WeekStart.SUNDAY,
            zoneId = ZoneOffset.UTC,
        )
        setScreen(dark = false) {
            HistoryDetailScreen(
                workout = selected,
                isPersonalBest = false,
                onBack = {},
                onShare = {},
                onDelete = {},
                achievements = summary.achievementsForSession(selected.id),
            )
        }
        capture("13-history-detail")
    }

    @Test
    @Config(qualifiers = "w412dp-h280dp-xhdpi")
    fun faceDistanceGuideDark() {
        setScreen(dark = true) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = "counting guide",
                    color = WattsTheme.colors.ink,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = InterTight,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        fontSize = 24.sp,
                    ),
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(WattsTheme.colors.surfaceAlt)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    FaceDistanceArt(modifier = Modifier.fillMaxSize())
                }
            }
        }
        capture("19-face-distance-guide-dark")
    }

    // ---------------------------------------------------------------------------------------------
    // Settings
    // ---------------------------------------------------------------------------------------------

    @Test
    @Config(qualifiers = "w412dp-h2200dp-xhdpi")
    fun settingsLightTall() {
        setScreen(dark = false) {
            SettingsScreen(
                settings = sampleSettings(ThemeMode.LIGHT),
                global = liveGlobal(),
                dashboard = dashboard(),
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
        capture("14-settings-light")
    }

    @Test
    @Config(qualifiers = "w412dp-h2200dp-xhdpi")
    fun settingsDarkTall() {
        setScreen(dark = true) {
            SettingsScreen(
                settings = sampleSettings(ThemeMode.DARK),
                global = liveGlobal(),
                dashboard = dashboard(),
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
        capture("15-settings-dark")
    }
}
