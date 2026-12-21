package com.wattsup.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.domain.AchievementCelebration
import com.wattsup.app.domain.AchievementUnlock
import com.wattsup.app.domain.DashboardCalculator
import com.wattsup.app.domain.ProfileTab
import com.wattsup.app.domain.StreakFreeze
import com.wattsup.app.domain.WeekStart
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.components.AchievementCelebrationOverlay
import com.wattsup.app.ui.theme.WattsTheme
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Base64
import java.util.Locale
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
class ProfileAchievementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 20)

    private fun workout(
        id: String,
        date: LocalDate,
        reps: Int,
        sets: List<Int> = listOf(reps),
        hour: Int = 12,
    ): Workout {
        val completed = date.atTime(hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        return Workout(
            id = id,
            startedAt = completed - 60_000L,
            completedAt = completed,
            localDate = date.toString(),
            reps = reps,
            sets = sets,
            durationMs = 60_000L,
            restMs = 0L,
        )
    }

    private fun setContent(content: @androidx.compose.runtime.Composable () -> Unit) {
        composeRule.setContent {
            WattsTheme(darkTheme = false) {
                Box(modifier = Modifier.fillMaxSize()) { content() }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun profileShowsFlatAchievementsProgressiveChecksRepeatablesAndHiddenEggs() {
        val workouts = listOf(
            workout("a", today.minusDays(2), 10, hour = 9),
            workout("b", today.minusDays(2), 5, hour = 10),
            workout("c", today.minusDays(1), 20, hour = 11),
        )
        val dashboard = DashboardCalculator.compute(workouts, today, Locale.US, WeekStart.SUNDAY)
        setContent {
            ProfileScreen(
                dashboard = dashboard,
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
                profileName = "Alex",
                profilePhoto = "",
                trackingSince = today.minusDays(10),
                today = today,
                weekStart = WeekStart.SUNDAY,
            )
        }

        composeRule.onNodeWithText("Alex").assertExists()
        composeRule.onNodeWithText("achievements").assertExists()
        composeRule.onNodeWithText("streak").assertExists()
        composeRule.onNodeWithText("reps in a day").assertExists()
        composeRule.onNodeWithContentDescription("back-to-back, 2d, unlocked").assertExists()
        composeRule.onNodeWithContentDescription("seven straight, 7d, locked").assertExists()
        composeRule.onNodeWithContentDescription("double digits, 10, unlocked").assertExists()
        composeRule.onNodeWithContentDescription("quarter century, 25, locked").assertExists()
        // Earned entries lead the list (ordering is covered in AchievementsTest).
        composeRule.onAllNodesWithText("personal best").onLast().performScrollTo().assertExists()
        composeRule.onNodeWithText("best day yet").performScrollTo().assertExists()
        // Both records were broken twice (10 then 20, and 15 then 20).
        composeRule.onAllNodesWithText("×2").onFirst().assertExists()
        composeRule.onAllNodesWithText("hidden achievement").onFirst().performScrollTo().assertExists()
        composeRule.onNodeWithText("early bird").assertDoesNotExist()
        // No missed days, so the restore-streak callout stays hidden.
        composeRule.onNodeWithText("restore your streak").assertDoesNotExist()
        composeRule.onNodeWithText("history").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("last 7 days").assertExists()
        composeRule.onNodeWithText("progress").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("your progress").assertExists()
    }

    @Test
    fun streakFreezeSheetRestoresGapWithOptionalReasonAndShowsPrivateLog() {
        val active = listOf(
            workout("a", LocalDate.of(2026, 12, 16), 10),
            workout("b", LocalDate.of(2026, 12, 17), 10),
            workout("c", LocalDate.of(2026, 12, 19), 10),
        )
        val dashboard = DashboardCalculator.compute(active, today, Locale.US, WeekStart.SUNDAY)
        var addedStart: LocalDate? = null
        var addedEnd: LocalDate? = null
        var addedReason: String? = null
        var removedId: String? = null
        setContent {
            ProfileScreen(
                dashboard = dashboard,
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
                profileName = "Sam",
                profilePhoto = "",
                freezes = listOf(
                    StreakFreeze("f-old", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 10), "family"),
                ),
                onAddFreeze = { start, end, reason ->
                    addedStart = start
                    addedEnd = end
                    addedReason = reason
                },
                onRemoveFreeze = { removedId = it },
                trackingSince = LocalDate.of(2026, 12, 1),
                today = today,
                weekStart = WeekStart.SUNDAY,
            )
        }
        // A missed day shows the conversational restore callout instead of a generic button.
        composeRule.onNodeWithText("restore your streak").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("restore your streak").onLast().assertExists()
        // Existing restore log shows the private reason and can be removed.
        composeRule.onNodeWithText("family").assertExists()
        composeRule.onNodeWithText("remove").performClick()
        composeRule.waitForIdle()
        assertEquals("f-old", removedId)
        // Dec 18 is the unfrozen gap between Dec 17 and Dec 19.
        composeRule.onAllNodesWithText("dec 18, 2026").onFirst().assertExists()
        composeRule.onAllNodesWithText("restore").onFirst().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("restore these days?").assertExists()
        composeRule.onNode(hasSetTextAction()).performTextInput("travelling")
        composeRule.onAllNodesWithText("restore").onLast().performClick()
        composeRule.waitForIdle()
        assertEquals(LocalDate.of(2026, 12, 18), addedStart)
        assertEquals(LocalDate.of(2026, 12, 18), addedEnd)
        assertEquals("travelling", addedReason)
    }

    @Test
    fun majorAchievementCelebrationShowsRareBurstAndMilestoneNumber() {
        var dismissed = 0
        composeRule.mainClock.autoAdvance = false
        setContent {
            AchievementCelebrationOverlay(
                celebration = AchievementCelebration(
                    unlock = AchievementUnlock(
                        key = "lifetime_reps:10000",
                        achievementId = "lifetime_reps",
                        label = "ten thousand",
                        description = "10000 lifetime reps",
                        emoji = "👑",
                        date = today,
                        major = true,
                        threshold = 10_000,
                        unit = "reps",
                    ),
                ),
                onDismiss = { dismissed += 1 },
            )
        }
        composeRule.mainClock.advanceTimeBy(1_600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("rare achievement").assertExists()
        composeRule.onNodeWithText("ten thousand").assertExists()
        composeRule.onNodeWithContentDescription("10,000 reps").assertExists()
        composeRule.onNodeWithText("also unlocked").assertDoesNotExist()
        // The animation settles and waits for an explicit accept.
        composeRule.mainClock.advanceTimeBy(4_000L)
        composeRule.waitForIdle()
        assertEquals(0, dismissed)
        composeRule.onNodeWithText("accept").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test
    fun celebrationWaitsForAcceptBeforeShowingNextQueuedAchievement() {
        var dismissed = 0
        composeRule.mainClock.autoAdvance = false
        setContent {
            AchievementCelebrationOverlay(
                celebration = AchievementCelebration(
                    unlock = AchievementUnlock(
                        key = "badge:first_rep",
                        achievementId = "first_rep",
                        label = "first rep",
                        description = "your first logged push-up",
                        emoji = "✅",
                        date = today,
                    ),
                ),
                onDismiss = { dismissed += 1 },
                hasNext = true,
            )
        }
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("achievement unlocked").assertExists()
        composeRule.onNodeWithText("accept & next").assertExists()
        // The finite animation completes but never dismisses itself.
        composeRule.mainClock.advanceTimeBy(3_000L)
        composeRule.waitForIdle()
        assertEquals(0, dismissed)
        composeRule.onNodeWithText("accept & next").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test
    fun profileEditDialogSavesNameAndKeepsPhotoActions() {
        var savedName: String? = null
        var savedPhoto: String? = null
        val dashboard = DashboardCalculator.compute(emptyList(), today, Locale.US, WeekStart.SUNDAY)
        setContent {
            ProfileScreen(
                dashboard = dashboard,
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
                profileName = "Alex",
                profilePhoto = "",
                onUpdateProfile = { name, photo ->
                    savedName = name
                    savedPhoto = photo
                },
                trackingSince = today,
                today = today,
            )
        }
        composeRule.onNodeWithText("edit").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("edit profile").assertExists()
        composeRule.onNodeWithContentDescription("choose profile photo").assertExists()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("Jordan")
        composeRule.onNodeWithText("save").performClick()
        composeRule.waitForIdle()
        assertEquals("Jordan", savedName)
        assertEquals("", savedPhoto)
        assertTrue(savedName!!.isNotBlank())
    }

    @Test
    fun profileRendersPickedPhotoAndEditKeepsIt() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dir = File(context.filesDir, "profile").apply { mkdirs() }
        val fileName = "avatar_test.png"
        val png = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=",
        )
        File(dir, fileName).writeBytes(png)
        var savedName: String? = null
        var savedPhoto: String? = null
        val dashboard = DashboardCalculator.compute(emptyList(), today, Locale.US, WeekStart.SUNDAY)
        setContent {
            ProfileScreen(
                dashboard = dashboard,
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
                profileName = "Alex",
                profilePhoto = fileName,
                onUpdateProfile = { name, photo ->
                    savedName = name
                    savedPhoto = photo
                },
                trackingSince = today,
                today = today,
            )
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithContentDescription("profile photo").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("edit").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("change profile photo").assertExists()
        composeRule.onNodeWithContentDescription("remove profile photo").assertExists()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("Riley")
        composeRule.onNodeWithText("save").performClick()
        composeRule.waitForIdle()
        assertEquals("Riley", savedName)
        assertEquals(fileName, savedPhoto)
    }

    @Test
    fun singleSessionBadgeOpensTheWorkoutDirectly() {
        val workouts = listOf(
            workout("a", today.minusDays(2), 10, sets = listOf(10)),
            workout("b", today.minusDays(1), 5, sets = listOf(5)),
        )
        val opened = mutableListOf<String>()
        val dashboard = DashboardCalculator.compute(workouts, today, Locale.US, WeekStart.SUNDAY)
        setContent {
            ProfileScreen(
                dashboard = dashboard,
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = { opened += it },
                trackingSince = today.minusDays(2),
                today = today,
                weekStart = WeekStart.SUNDAY,
            )
        }
        composeRule.onNodeWithText("first rep").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("a"), opened)
        composeRule.onNodeWithText("SESSIONS", substring = true).assertDoesNotExist()
    }

    @Test
    fun repeatableBadgeOpensSessionDrawerWithEveryProducingWorkout() {
        val workouts = listOf(
            workout("a", today.minusDays(3), 10),
            workout("b", today.minusDays(2), 12),
            workout("c", today.minusDays(1), 20),
        )
        val opened = mutableListOf<String>()
        val dashboard = DashboardCalculator.compute(workouts, today, Locale.US, WeekStart.SUNDAY)
        setContent {
            ProfileScreen(
                dashboard = dashboard,
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = { opened += it },
                trackingSince = today.minusDays(3),
                today = today,
                weekStart = WeekStart.SUNDAY,
            )
        }
        composeRule.onAllNodesWithText("personal best").onLast().performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("3 SESSIONS").assertExists()
        composeRule.onNodeWithText("20 reps", substring = true).assertExists()
        composeRule.onNodeWithText("12 reps", substring = true).assertExists()
        composeRule.onNodeWithText("10 reps", substring = true).assertExists()
        composeRule.onNodeWithText("20 reps", substring = true).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("c"), opened)
    }

    @Test
    fun progressiveAchievementWithSeveralMilestonesOpensDrawer() {
        val workouts = (0..6).map { offset ->
            workout("s$offset", today.minusDays(6L - offset), 5)
        }
        var opened: String? = null
        val dashboard = DashboardCalculator.compute(workouts, today, Locale.US, WeekStart.SUNDAY)
        setContent {
            ProfileScreen(
                dashboard = dashboard,
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = { opened = it },
                trackingSince = today.minusDays(6),
                today = today,
                weekStart = WeekStart.SUNDAY,
            )
        }
        composeRule.onNodeWithText("streak").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2 SESSIONS").assertExists()
        composeRule.onNodeWithText("seven straight", substring = true).assertExists()
        composeRule.onNodeWithText("back-to-back", substring = true).assertExists()
        composeRule.onNodeWithText("seven straight", substring = true).performClick()
        composeRule.waitForIdle()
        assertEquals("s6", opened)
    }

    @Test
    fun heatmapDayDrawerListsAllAchievementsWithDescriptions() {
        val workouts = listOf(
            workout("a", today, 60, sets = listOf(20, 20, 20), hour = 9),
            workout("b", today, 74, sets = listOf(25, 25, 24), hour = 10),
        )
        val dashboard = DashboardCalculator.compute(workouts, today, Locale.US, WeekStart.SUNDAY)
        setContent {
            ProfileScreen(
                dashboard = dashboard,
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
                initialTab = ProfileTab.PROGRESS,
                trackingSince = today,
                today = today,
                weekStart = WeekStart.SUNDAY,
            )
        }
        val todayDay = com.wattsup.app.domain.HeatmapDay(
            date = today,
            reps = 134,
            level = 4,
            isToday = true,
            isFuture = false,
            isBeforeTracking = false,
            isFirstDay = true,
        )
        composeRule.onNodeWithContentDescription(
            com.wattsup.app.ui.components.heatmapDayDescription(todayDay),
        ).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ACHIEVEMENTS EARNED").assertExists()
        composeRule.onAllNodesWithText("hundred club").onFirst().assertExists()
        composeRule.onNodeWithText("100+ reps in one day").assertExists()
        composeRule.onAllNodesWithText("double day").onFirst().assertExists()
        composeRule.onNodeWithText("logged two workouts in one day").assertExists()
        composeRule.onNodeWithText("50+ reps in one day").assertExists()
    }

    @Test
    fun profileScrollSurvivesOpeningSessionAndReturning() {
        val workouts = listOf(
            workout("a", today.minusDays(5), 10, sets = listOf(10)),
            workout("b", today.minusDays(4), 12),
            workout("c", today.minusDays(3), 14),
            workout("d", today.minusDays(2), 16),
            workout("e", today.minusDays(1), 20),
        )
        val dashboard = DashboardCalculator.compute(workouts, today, Locale.US, WeekStart.SUNDAY)
        val uiState = ProfileUiState(ProfileTab.ACHIEVEMENTS)
        val showDetail = mutableStateOf(false)
        setContent {
            if (showDetail.value) {
                Text("detail stub")
            } else {
                ProfileScreen(
                    dashboard = dashboard,
                    onBack = {},
                    onStartWorkout = {},
                    onOpenWorkout = { showDetail.value = true },
                    initialTab = ProfileTab.ACHIEVEMENTS,
                    uiState = uiState,
                    trackingSince = today.minusDays(5),
                    today = today,
                    weekStart = WeekStart.SUNDAY,
                )
            }
        }
        composeRule.onNodeWithText("set of twenty").performScrollTo()
        composeRule.waitForIdle()
        val scrolled = uiState.scrollState.value
        assertTrue(scrolled > 0)
        composeRule.onNodeWithText("set of twenty").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("detail stub").assertExists()

        composeRule.runOnIdle { showDetail.value = false }
        composeRule.waitForIdle()
        assertEquals(scrolled, uiState.scrollState.value)
        composeRule.onNodeWithText("set of twenty").assertExists()
    }

    @Test
    fun profileTabsSwitchWithHorizontalSwipe() {
        val workouts = listOf(
            workout("a", today.minusDays(1), 10),
        )
        val dashboard = DashboardCalculator.compute(workouts, today, Locale.US, WeekStart.SUNDAY)
        setContent {
            ProfileScreen(
                dashboard = dashboard,
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
                trackingSince = today.minusDays(1),
                today = today,
                weekStart = WeekStart.SUNDAY,
            )
        }
        composeRule.onNodeWithTag("profileTabContent").performTouchInput { swipeLeft() }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("last 7 days").assertExists()
        composeRule.onNodeWithTag("profileTabContent").performTouchInput { swipeLeft() }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("your progress").assertExists()
        composeRule.onNodeWithTag("profileTabContent").performTouchInput { swipeRight() }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("last 7 days").assertExists()
    }

    @Test
    fun profileCanOpenDirectlyOnHistoryOrProgressTab() {
        val workouts = listOf(
            workout("a", today.minusDays(1), 10),
        )
        val dashboard = DashboardCalculator.compute(workouts, today, Locale.US, WeekStart.SUNDAY)
        setContent {
            ProfileScreen(
                dashboard = dashboard,
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
                initialTab = com.wattsup.app.domain.ProfileTab.PROGRESS,
                trackingSince = today.minusDays(1),
                today = today,
                weekStart = WeekStart.SUNDAY,
            )
        }
        composeRule.onNodeWithText("your progress").assertExists()
        composeRule.onNodeWithText("last 7 days").assertDoesNotExist()
    }

    @Test
    fun progressTabContentFillsViewportAndAcceptsBottomDrag() {
        val workouts = listOf(workout("a", today.minusDays(1), 10))
        val dashboard = DashboardCalculator.compute(workouts, today, Locale.US, WeekStart.SUNDAY)
        setContent {
            ProfileScreen(
                dashboard = dashboard,
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
                initialTab = ProfileTab.PROGRESS,
                trackingSince = today.minusDays(1),
                today = today,
                weekStart = WeekStart.SUNDAY,
            )
        }
        composeRule.waitForIdle()
        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val tab = composeRule.onNodeWithTag("profileTabContent").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "progress tab content should reach the viewport bottom: tab=${tab.bottom}, root=${root.bottom}",
            tab.bottom >= root.bottom - 2f,
        )

        // A drag starting on the empty bottom area (below the heatmap card) switches tabs.
        composeRule.onNodeWithTag("profileTabContent").performTouchInput {
            swipe(
                start = Offset(width * 0.2f, height - 24f),
                end = Offset(width * 0.8f, height - 24f),
                durationMillis = 200L,
            )
        }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("last 7 days").assertExists()
    }
}
