package com.wattsup.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.domain.HeatmapCalculator
import com.wattsup.app.domain.HeatmapDay
import com.wattsup.app.domain.WeekStart
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.theme.WattsTheme
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class HeatmapScrollTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 18)

    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
    }

    @Test
    fun heatmapStartsCenteredOnCurrentWeekOnTheFirstFrame() {
        val oldest = today.minusDays(200)
        val completed = oldest.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val workout = Workout(
            id = "old",
            startedAt = completed - 60_000L,
            completedAt = completed,
            localDate = oldest.toString(),
            reps = 10,
            sets = listOf(10),
            durationMs = 60_000L,
            restMs = 0L,
        )
        val heatmap = HeatmapCalculator.compute(
            workouts = listOf(workout),
            today = today,
            weekStart = WeekStart.SUNDAY,
            trackingSince = oldest,
            scrollableHistory = true,
        )
        composeRule.setContent {
            WattsTheme(darkTheme = false) {
                Box(modifier = Modifier.size(412.dp, 140.dp)) {
                    PushupHeatmapGrid(
                        heatmap = heatmap,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val todayDay = HeatmapDay(
            date = today,
            reps = 0,
            level = 0,
            isToday = true,
            isFuture = false,
            isBeforeTracking = false,
        )
        val node = composeRule
            .onNodeWithContentDescription(heatmapDayDescription(todayDay))
            .fetchSemanticsNode()
        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val delta = abs(node.boundsInRoot.center.x - root.center.x)
        // Current week sits in the middle of the 15 visible columns, not at the right edge.
        assertTrue("today cell is $delta px from the center", delta < 80f)
    }
}
