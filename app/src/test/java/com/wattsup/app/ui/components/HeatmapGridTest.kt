package com.wattsup.app.ui.components

import com.wattsup.app.domain.HeatmapCalculator
import com.wattsup.app.domain.WeekStart
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeatmapGridTest {

    private val today = LocalDate.of(2026, 12, 18)

    private fun heatmap(weeks: Int = 4) = HeatmapCalculator.compute(
        workouts = emptyList(),
        today = today,
        weeks = weeks,
        weekStart = WeekStart.SUNDAY,
    )

    @Test
    fun hitTestingMapsSlotsToMatchingDays() {
        val heatmap = heatmap()
        val width = 400f
        val height = 700f
        val stepX = width / heatmap.weeks.size
        val stepY = height / 7f

        val first = heatmapDayAt(heatmap, stepX / 2f, stepY / 2f, width, height)
        assertEquals(heatmap.startDate, first?.date)

        val last = heatmapDayAt(heatmap, width - 1f, height - 1f, width, height)
        assertEquals(heatmap.endDate, last?.date)

        val columnTwoRowThree = heatmapDayAt(
            heatmap = heatmap,
            x = stepX * 1.05f,
            y = stepY * 2.05f,
            widthPx = width,
            heightPx = height,
        )
        assertEquals(heatmap.weeks[1].days[2].date, columnTwoRowThree?.date)
    }

    @Test
    fun monthLabelsAreShortAndPlacedAtMonthBoundaries() {
        val calendar = HeatmapCalculator.compute(
            workouts = emptyList(),
            today = today,
            weeks = 15,
            weekStart = WeekStart.SUNDAY,
        )
        val labels = heatmapMonthLabels(calendar, java.util.Locale.US)
        assertEquals("sep", labels.first().label)
        assertEquals(0, labels.first().column)
        assertTrue(labels.any { it.label == "oct" })
        assertTrue(labels.any { it.label == "nov" })
        assertEquals("dec", labels.last().label)
        assertTrue(labels.all { it.label.length in 3..4 && it.label == it.label.lowercase(java.util.Locale.US) })
        assertTrue(labels.zipWithNext().all { (a, b) -> b.column > a.column })
    }

    @Test
    fun hitTestingClampsOutsideTapsAndHandlesMissingCells() {
        val heatmap = heatmap()
        assertEquals(heatmap.startDate, heatmapDayAt(heatmap, -20f, -20f, 400f, 700f)?.date)
        assertEquals(heatmap.endDate, heatmapDayAt(heatmap, 999f, 999f, 400f, 700f)?.date)
        assertNull(heatmapDayAt(heatmap, 10f, 10f, 0f, 700f))
        assertNull(heatmapDayAt(heatmap.copy(weeks = emptyList()), 10f, 10f, 400f, 700f))
        assertNull(heatmapDayAt(heatmap, Float.NaN, 10f, 400f, 700f))
    }
}
