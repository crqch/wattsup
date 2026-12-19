package com.wattsup.app.widget

import com.wattsup.app.domain.HeatmapCalculator
import com.wattsup.app.domain.WeekStart
import com.wattsup.app.domain.Workout
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetGeometryTest {

    @Test
    fun sanitizeUsesDefaultsForMissingOrInvalidDimensions() {
        assertEquals(WidgetSize(250f, 110f), WidgetGeometry.sanitize(null, null))
        assertEquals(WidgetSize(250f, 110f), WidgetGeometry.sanitize(0f, -4f))
        assertEquals(WidgetSize(250f, 110f), WidgetGeometry.sanitize(Float.NaN, Float.POSITIVE_INFINITY))
        assertEquals(WidgetSize(104f, 48f), WidgetGeometry.sanitize(10f, 10f))
        assertEquals(WidgetSize(720f, 720f), WidgetGeometry.sanitize(2000f, 2000f))
    }

    @Test
    fun optionsUsePortraitWidthAndHeightForCurrentOrientation() {
        assertEquals(
            WidgetSize(160f, 150f),
            WidgetGeometry.sizeFromOptions(
                minWidthDp = 160f,
                maxWidthDp = 250f,
                minHeightDp = 90f,
                maxHeightDp = 150f,
                portrait = true,
            ),
        )
        assertEquals(
            WidgetSize(250f, 90f),
            WidgetGeometry.sizeFromOptions(
                minWidthDp = 160f,
                maxWidthDp = 250f,
                minHeightDp = 90f,
                maxHeightDp = 150f,
                portrait = false,
            ),
        )
        assertEquals(
            WidgetSize(170f, 170f),
            WidgetGeometry.sizeFromOptions(170f, 170f, 170f, 170f, portrait = true),
        )
        assertEquals(
            WidgetSize(250f, 110f),
            WidgetGeometry.sizeFromOptions(null, 0f, -1f, null, portrait = true),
        )
        assertEquals(
            WidgetSize(200f, 140f),
            WidgetGeometry.sizeFromOptions(0f, 200f, 0f, 140f, portrait = true),
        )
    }

    @Test
    fun layoutModesMatchTypicalWidgetResizes() {
        assertEquals(
            WidgetLayoutMode.WIDE,
            WidgetGeometry.modeFor(WidgetGeometry.sanitize(250f, 110f)),
        )
        assertEquals(
            WidgetLayoutMode.WIDE,
            WidgetGeometry.modeFor(WidgetGeometry.sanitize(320f, 130f)),
        )
        assertEquals(
            WidgetLayoutMode.WIDE,
            WidgetGeometry.modeFor(WidgetGeometry.sanitize(366f, 199f)),
        )
        assertEquals(
            WidgetLayoutMode.WIDE,
            WidgetGeometry.modeFor(WidgetGeometry.sanitize(250f, 180f)),
        )
        assertEquals(
            WidgetLayoutMode.WIDE,
            WidgetGeometry.modeFor(WidgetGeometry.sanitize(320f, 230f)),
        )
        assertEquals(
            WidgetLayoutMode.STACKED,
            WidgetGeometry.modeFor(WidgetGeometry.sanitize(320f, 280f)),
        )
        assertEquals(
            WidgetLayoutMode.STACKED,
            WidgetGeometry.modeFor(WidgetGeometry.sanitize(250f, 200f)),
        )
        assertEquals(
            WidgetLayoutMode.COMPACT,
            WidgetGeometry.modeFor(WidgetGeometry.sanitize(110f, 110f)),
        )
        assertEquals(
            WidgetLayoutMode.COMPACT,
            WidgetGeometry.modeFor(WidgetGeometry.sanitize(160f, 160f)),
        )
    }

    @Test
    fun responsiveWeekCountsFillTheAvailableGridBox() {
        assertEquals(
            8,
            WidgetGeometry.weekCountFor(133f, 80f, WidgetLayoutMode.COMPACT),
        )
        assertEquals(
            12,
            WidgetGeometry.weekCountFor(170f, 84f, WidgetLayoutMode.WIDE),
        )
        assertEquals(
            12,
            WidgetGeometry.weekCountFor(131f, 69f, WidgetLayoutMode.WIDE),
        )
        assertEquals(
            12,
            WidgetGeometry.weekCountFor(124.3f, 71.6f, WidgetLayoutMode.WIDE),
        )
        assertEquals(
            15,
            WidgetGeometry.weekCountFor(230f, 110f, WidgetLayoutMode.WIDE),
        )
        assertEquals(
            10,
            WidgetGeometry.weekCountFor(140f, 90f, WidgetLayoutMode.WIDE),
        )
        assertEquals(
            15,
            WidgetGeometry.weekCountFor(288f, 130f, WidgetLayoutMode.STACKED),
        )
    }

    @Test
    fun recentWeeksRecomputesVisibleTotalsAndKeepsVisibleBadges() {
        val today = LocalDate.of(2026, 12, 18)
        val workouts = listOf(
            workout(today, 28),
            workout(today.minusDays(1), 18),
            workout(today.minusDays(60), 30),
        )
        val full = HeatmapCalculator.compute(
            workouts = workouts,
            today = today,
            weeks = 15,
            weekStart = WeekStart.SUNDAY,
        )
        assertEquals(3, full.activeDays)
        assertEquals(76, full.totalReps)

        val recent = full.recentWeeks(8)
        assertEquals(8, recent.weeks.size)
        assertEquals(2, recent.activeDays)
        assertEquals(46, recent.totalReps)
        assertEquals(28, recent.bestDayReps)
        assertEquals(28, recent.todayReps())
        assertTrue(recent.startDate.isAfter(full.startDate))

        val withVisibleBadge = HeatmapCalculator.compute(
            workouts = workouts,
            today = today,
            weeks = 15,
            weekStart = WeekStart.SUNDAY,
            trackingSince = today.minusDays(1),
        )
        assertEquals(1, withVisibleBadge.badges.size)
        assertEquals("\uD83D\uDC23", withVisibleBadge.badges.first().emoji)
        assertEquals(1, withVisibleBadge.recentWeeks(8).badges.size)

        val withOldBadge = HeatmapCalculator.compute(
            workouts = workouts,
            today = today,
            weeks = 15,
            weekStart = WeekStart.SUNDAY,
            trackingSince = LocalDate.of(2026, 10, 1),
        )
        assertEquals(1, withOldBadge.badges.size)
        assertTrue(withOldBadge.recentWeeks(4).badges.isEmpty())
    }

    @Test
    fun gridFitsInsideBoundsAndIsCentered() {
        val left = 10f
        val top = 20f
        val right = 210f
        val bottom = 130f
        val grid = GridGeometry.fit(left, top, right, bottom, columns = 15, rows = 7)

        assertTrue(grid.cellSize > 0f)
        assertTrue(grid.gap > 0f)
        assertTrue(grid.originX >= left - 0.001f)
        assertTrue(grid.originY >= top - 0.001f)
        assertTrue(grid.originX + grid.gridWidth <= right + 0.001f)
        assertTrue(grid.originY + grid.gridHeight <= bottom + 0.001f)

        assertEquals(grid.cellSize * 15 + grid.gap * 14, grid.gridWidth, 0.001f)
        assertEquals(grid.cellSize * 7 + grid.gap * 6, grid.gridHeight, 0.001f)
        assertEquals(left + (right - left - grid.gridWidth) / 2f, grid.originX, 0.001f)
        assertEquals(top + (bottom - top - grid.gridHeight) / 2f, grid.originY, 0.001f)
    }

    @Test
    fun gridConstrainedByHeightStaysSquareAndCenteredHorizontally() {
        val grid = GridGeometry.fit(0f, 0f, 300f, 40f, columns = 15, rows = 7)
        assertTrue(grid.cellSize > 0f)
        assertEquals(40f, grid.gridHeight, 0.01f)
        assertTrue(grid.gridWidth < 300f)
        assertEquals((300f - grid.gridWidth) / 2f, grid.originX, 0.01f)
        assertEquals(0f, grid.originY, 0.01f)
    }

    @Test
    fun gridReturnsEmptyMetricsForInvalidInput() {
        val grid = GridGeometry.fit(10f, 20f, 100f, 80f, columns = 0, rows = 7)
        assertEquals(0f, grid.cellSize, 0f)
        assertEquals(0f, grid.gridWidth, 0f)
        assertEquals(0f, grid.gridHeight, 0f)
        assertEquals(10f, grid.originX, 0f)
        assertEquals(20f, grid.originY, 0f)
    }

    private fun workout(date: LocalDate, reps: Int): Workout = Workout(
        id = "w-$date-$reps",
        startedAt = 0L,
        completedAt = 0L,
        localDate = date.toString(),
        reps = reps,
        sets = listOf(reps),
        durationMs = 60_000L,
        restMs = 0L,
    )
}
