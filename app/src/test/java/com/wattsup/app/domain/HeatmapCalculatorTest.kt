package com.wattsup.app.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeatmapCalculatorTest {

    private val today = LocalDate.of(2026, 12, 18)

    private fun workout(date: String, reps: Int) = Workout(
        id = "id-$date-$reps",
        startedAt = 1_700_000_000_000L,
        completedAt = 1_700_000_060_000L,
        localDate = date,
        reps = reps,
        sets = listOf(reps),
        durationMs = 60_000L,
        restMs = 0L,
    )

    @Test
    fun levelsScaleRelativeToTheLargestDay() {
        assertEquals(0, HeatmapCalculator.levelFor(0, 100))
        assertEquals(0, HeatmapCalculator.levelFor(10, 0))
        assertEquals(1, HeatmapCalculator.levelFor(1, 100))
        assertEquals(1, HeatmapCalculator.levelFor(25, 100))
        assertEquals(2, HeatmapCalculator.levelFor(26, 100))
        assertEquals(2, HeatmapCalculator.levelFor(50, 100))
        assertEquals(3, HeatmapCalculator.levelFor(51, 100))
        assertEquals(3, HeatmapCalculator.levelFor(75, 100))
        assertEquals(4, HeatmapCalculator.levelFor(76, 100))
        assertEquals(4, HeatmapCalculator.levelFor(100, 100))
        // A 10-rep max reaches full intensity too; a 1-rep max is full volt.
        assertEquals(4, HeatmapCalculator.levelFor(10, 10))
        assertEquals(1, HeatmapCalculator.levelFor(1, 10))
        assertEquals(4, HeatmapCalculator.levelFor(1, 1))
        // Same day amount gets a hotter level when it is the user's best day.
        assertEquals(2, HeatmapCalculator.levelFor(30, 100))
        assertEquals(4, HeatmapCalculator.levelFor(30, 30))
    }

    @Test
    fun gridEndsOnCurrentWeekAndMarksTodayAndFutureDays() {
        val heatmap = HeatmapCalculator.compute(
            workouts = emptyList(),
            today = today,
            weeks = 15,
            weekStart = WeekStart.SUNDAY,
        )
        assertEquals(15, heatmap.weeks.size)
        assertTrue(heatmap.weeks.all { it.days.size == 7 })
        // 2026-12-18 is a Friday. Sunday-first week starts Dec 13 and ends Dec 19.
        assertEquals(LocalDate.of(2026, 12, 13), heatmap.weeks.last().days.first().date)
        assertEquals(LocalDate.of(2026, 12, 19), heatmap.weeks.last().days.last().date)
        assertEquals(LocalDate.of(2026, 9, 6), heatmap.startDate)

        val cells = heatmap.weeks.flatMap { it.days }
        val todayCell = cells.single { it.isToday }
        assertEquals(today, todayCell.date)
        assertFalse(todayCell.isFuture)
        assertEquals(1, cells.count { it.isToday })
        assertEquals(1, cells.count { it.isFuture })
        assertTrue(cells.single { it.isFuture }.date.isAfter(today))
    }

    @Test
    fun mondayWeekStartShiftsColumnsAndRespectsTrackingWindow() {
        val heatmap = HeatmapCalculator.compute(
            workouts = listOf(
                workout("2026-12-18", 28),
                workout("2026-12-17", 18),
                workout("2026-12-16", 24),
                workout("2026-12-16", 6),
                workout("2026-12-13", 20),
            ),
            today = today,
            weeks = 4,
            weekStart = WeekStart.MONDAY,
            trackingSince = LocalDate.of(2026, 12, 15),
        )
        // Monday-first current week is Dec 14 to Dec 20.
        assertEquals(LocalDate.of(2026, 12, 14), heatmap.weeks.last().days.first().date)
        val cells = heatmap.weeks.flatMap { it.days }
        val dec13 = cells.single { it.date == LocalDate.of(2026, 12, 13) }
        assertTrue(dec13.isBeforeTracking)
        assertEquals(0, dec13.reps)
        assertEquals(0, dec13.level)
        val dec15 = cells.single { it.date == LocalDate.of(2026, 12, 15) }
        assertFalse(dec15.isBeforeTracking)
        assertEquals(0, dec15.reps)
        assertEquals(0, dec15.level)
        val dec16 = cells.single { it.date == LocalDate.of(2026, 12, 16) }
        assertFalse(dec16.isBeforeTracking)
        assertEquals(30, dec16.reps)
        assertEquals(4, dec16.level) // 30 is the biggest day in the tracked range.
        val dec17 = cells.single { it.date == LocalDate.of(2026, 12, 17) }
        assertEquals(18, dec17.reps)
        assertEquals(3, dec17.level) // 18 / 30 = 60% of max.
        val dec18 = cells.single { it.date == today }
        assertEquals(28, dec18.reps)
        assertEquals(4, dec18.level) // 28 / 30 = 93% of max.
        // 76 reps across Dec 16-18 (Dec 13 workout is outside the tracking window).
        assertEquals(76, heatmap.totalReps)
        assertEquals(3, heatmap.activeDays)
        assertEquals(30, heatmap.bestDayReps)
        assertEquals(3, heatmap.currentStreak)
    }

    @Test
    fun streakAnchorsOnYesterdayWhenTodayIsEmpty() {
        val heatmap = HeatmapCalculator.compute(
            workouts = listOf(
                workout("2026-12-17", 10),
                workout("2026-12-16", 10),
                workout("2026-12-15", 10),
            ),
            today = today,
        )
        assertEquals(3, heatmap.currentStreak)
        assertEquals(30, heatmap.totalReps)
        assertEquals(3, heatmap.activeDays)
    }

    @Test
    fun emptyAndGapStreaksAreZero() {
        assertEquals(0, HeatmapCalculator.compute(emptyList(), today).currentStreak)
        val gapped = HeatmapCalculator.compute(
            workouts = listOf(workout("2026-12-16", 12)),
            today = today,
        )
        assertEquals(0, gapped.currentStreak)
        val singleToday = HeatmapCalculator.compute(
            workouts = listOf(workout("2026-12-18", 1)),
            today = today,
        )
        assertEquals(1, singleToday.currentStreak)
    }

    @Test
    fun futureTrackingStartClampsAndFutureWorkoutsAreIgnored() {
        val heatmap = HeatmapCalculator.compute(
            workouts = listOf(
                workout("2026-12-18", 12),
                workout("2026-12-20", 50),
            ),
            today = today,
            weeks = 8,
            trackingSince = today.plusDays(2),
        )
        // A tracking date after today is clamped to today.
        assertEquals(today, heatmap.weeks.last().days.first { it.isToday }.date)
        assertEquals(1, heatmap.activeDays)
        assertEquals(12, heatmap.totalReps)
        assertTrue(heatmap.weeks.flatMap { it.days }.first { it.date == LocalDate.of(2026, 12, 18) }.isBeforeTracking == false)
    }

    @Test
    fun firstDayBadgeCarriesEmojiRotationAndHumanLabel() {
        val trackingStart = LocalDate.of(2026, 12, 1)
        val heatmap = HeatmapCalculator.compute(
            workouts = emptyList(),
            today = today,
            weeks = 15,
            weekStart = WeekStart.SUNDAY,
            trackingSince = trackingStart,
        )
        val badge = heatmap.badges.single()
        assertEquals(trackingStart, badge.date)
        assertEquals("\uD83D\uDC23", badge.emoji)
        assertEquals(-16f, badge.rotationDegrees, 0.001f)
        assertEquals("day one", badge.label)
        assertEquals("", HeatmapBadge(date = trackingStart, emoji = "x").label)
    }

    @Test
    fun scrollableHistoryExtendsPastThe105DayWindowOnlyWhenRequested() {
        val since = LocalDate.of(2026, 6, 1)
        val oldWorkout = workout("2026-07-04", 16)
        val recent = workout("2026-12-18", 20)
        val fixed = HeatmapCalculator.compute(
            workouts = listOf(oldWorkout, recent),
            today = today,
            weeks = 15,
            trackingSince = since,
        )
        assertEquals(15, fixed.weeks.size)
        assertEquals(20, fixed.totalReps)

        val scrollable = HeatmapCalculator.compute(
            workouts = listOf(oldWorkout, recent),
            today = today,
            weeks = 15,
            trackingSince = since,
            scrollableHistory = true,
        )
        assertTrue(scrollable.weeks.size > 15)
        assertEquals(HeatmapCalculator.FUTURE_TRAILING_WEEKS, scrollable.weeks.count { week ->
            week.days.all { it.isFuture }
        })
        assertEquals(LocalDate.of(2026, 5, 31), scrollable.startDate)
        assertEquals(since, scrollable.badges.single().date)
        assertTrue(scrollable.weeks.first().days.any { it.date == since && it.isFirstDay })
        assertEquals(36, scrollable.totalReps)
        val oldCell = scrollable.weeks.flatMap { it.days }.single { it.date == LocalDate.of(2026, 7, 4) }
        assertEquals(16, oldCell.reps)
        // 16 of the 20-rep best day is above 75%, so it renders at full intensity.
        assertEquals(4, oldCell.level)
        val recentCell = scrollable.weeks.flatMap { it.days }.single { it.date == LocalDate.of(2026, 12, 18) }
        assertEquals(20, recentCell.reps)
        assertEquals(4, recentCell.level)
    }

    @Test
    fun workoutsAndBadgesForDayFilterByDate() {
        val date = LocalDate.of(2026, 12, 18)
        val first = workout("2026-12-18", 12).copy(id = "first", startedAt = 100L)
        val second = workout("2026-12-18", 18).copy(id = "second", startedAt = 200L)
        val otherDay = workout("2026-12-17", 20)
        val malformed = workout("not-a-date", 5)

        val logs = HeatmapCalculator.workoutsForDay(
            workouts = listOf(second, otherDay, malformed, first),
            date = date,
        )
        assertEquals(listOf("first", "second"), logs.map { it.id })

        val badges = listOf(
            HeatmapBadge(date = date.plusDays(1), emoji = "🔥", label = "streak"),
            HeatmapBadge(date = date, emoji = "🐣", label = "day one"),
            HeatmapBadge(date = date, emoji = "💯"),
        )
        val dayBadges = HeatmapCalculator.badgesForDay(badges, date)
        assertEquals(listOf("day one", ""), dayBadges.map { it.label })
        assertEquals(listOf("🐣", "💯"), dayBadges.map { it.emoji })
    }
}
