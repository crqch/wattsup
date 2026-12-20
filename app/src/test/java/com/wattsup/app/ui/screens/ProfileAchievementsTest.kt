package com.wattsup.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.domain.AchievementCelebration
import com.wattsup.app.domain.AchievementUnlock
import com.wattsup.app.domain.DashboardCalculator
import com.wattsup.app.domain.StreakFreeze
import com.wattsup.app.domain.WeekStart
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.components.AchievementCelebrationOverlay
import com.wattsup.app.ui.theme.WattsTheme
import java.time.LocalDate
import java.time.ZoneOffset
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
                profileName = "Native Pusher",
                profileAvatar = "💪",
                trackingSince = today.minusDays(10),
                today = today,
                weekStart = WeekStart.SUNDAY,
            )
        }

        composeRule.onNodeWithText("Native Pusher").assertExists()
        composeRule.onNodeWithText("achievements").assertExists()
        composeRule.onNodeWithText("streak").assertExists()
        composeRule.onNodeWithText("reps in a day").assertExists()
        composeRule.onNodeWithContentDescription("back-to-back, 2d, unlocked").assertExists()
        composeRule.onNodeWithContentDescription("seven straight, 7d, locked").assertExists()
        composeRule.onNodeWithContentDescription("double digits, 10, unlocked").assertExists()
        composeRule.onNodeWithContentDescription("quarter century, 25, locked").assertExists()
        composeRule.onAllNodesWithText("personal best").onLast().performScrollTo().assertExists()
        composeRule.onNodeWithText("best day yet").performScrollTo().assertExists()
        // Both records were broken twice (10 then 20, and 15 then 20).
        composeRule.onAllNodesWithText("×2").onFirst().assertExists()
        composeRule.onAllNodesWithText("hidden achievement").onFirst().performScrollTo().assertExists()
        composeRule.onNodeWithText("early bird").assertDoesNotExist()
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
                profileName = "Chad",
                profileAvatar = "⚡",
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
        composeRule.onNodeWithText("streak freeze").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("streak freeze").onLast().assertExists()
        // Existing freeze log shows the private reason and can be removed.
        composeRule.onNodeWithText("family").assertExists()
        composeRule.onNodeWithText("remove").performClick()
        composeRule.waitForIdle()
        assertEquals("f-old", removedId)
        // Dec 18 is the unfrozen gap between Dec 17 and Dec 19.
        composeRule.onAllNodesWithText("dec 18, 2026").onFirst().assertExists()
        composeRule.onAllNodesWithText("freeze").onFirst().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("freeze these days?").assertExists()
        composeRule.onNode(hasSetTextAction()).performTextInput("travelling")
        composeRule.onAllNodesWithText("freeze").onLast().performClick()
        composeRule.waitForIdle()
        assertEquals(LocalDate.of(2026, 12, 18), addedStart)
        assertEquals(LocalDate.of(2026, 12, 18), addedEnd)
        assertEquals("travelling", addedReason)
    }

    @Test
    fun majorAchievementCelebrationShowsRareBurstAndMilestoneNumber() {
        var dismissed = 0
        setContent {
            AchievementCelebrationOverlay(
                celebration = AchievementCelebration(
                    primary = AchievementUnlock(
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
                    additional = listOf(
                        AchievementUnlock(
                            key = "badge:regular_contributor:1",
                            achievementId = "regular_contributor",
                            label = "regular contributor",
                            description = "shared 10 workouts with the world",
                            emoji = "🤝",
                            date = today,
                        ),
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
        composeRule.onNodeWithText("ALSO UNLOCKED").assertExists()
        composeRule.onNodeWithText("🤝 regular contributor", substring = true).assertExists()
        composeRule.onNodeWithText("keep going").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test
    fun profileEditDialogSavesNameAndAvatar() {
        var savedName: String? = null
        var savedAvatar: String? = null
        val dashboard = DashboardCalculator.compute(emptyList(), today, Locale.US, WeekStart.SUNDAY)
        setContent {
            ProfileScreen(
                dashboard = dashboard,
                onBack = {},
                onStartWorkout = {},
                onOpenWorkout = {},
                profileName = "Native Pusher",
                profileAvatar = "💪",
                onUpdateProfile = { name, avatar ->
                    savedName = name
                    savedAvatar = avatar
                },
                trackingSince = today,
                today = today,
            )
        }
        composeRule.onNodeWithText("edit").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("edit profile").assertExists()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("Chad")
        composeRule.onNodeWithText("🦉").performClick()
        composeRule.onNodeWithText("save").performClick()
        composeRule.waitForIdle()
        assertEquals("Chad", savedName)
        assertEquals("🦉", savedAvatar)
        assertTrue(savedName!!.isNotBlank())
    }
}
