package com.wattsup.app.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardCalculatorTest {

    private val today = LocalDate.of(2026, 12, 18) // Friday

    private fun workout(
        id: String,
        date: LocalDate,
        reps: Int,
        sets: List<Int> = listOf(reps),
        hour: Int = 12,
        durationMs: Long = 60_000L,
        restMs: Long = 0L,
    ): Workout {
        val completed = LocalDateTime.of(date.year, date.month, date.dayOfMonth, hour, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        return Workout(
            id = id,
            startedAt = completed - durationMs - 1_000L,
            completedAt = completed,
            localDate = date.toString(),
            reps = reps,
            sets = sets,
            durationMs = durationMs,
            restMs = restMs,
        )
    }

    private fun sampleWorkouts(): List<Workout> = listOf(
        workout("today-morning", today, 20, listOf(10, 10), hour = 9, durationMs = 70_000L),
        workout("today-evening", today, 8, listOf(8), hour = 17, durationMs = 22_000L),
        workout("yesterday", today.minusDays(1), 15, hour = 18),
        workout("wed", LocalDate.of(2026, 12, 16), 30, hour = 7),
        workout("mon", LocalDate.of(2026, 12, 14), 12, hour = 8),
        workout("sun", LocalDate.of(2026, 12, 13), 5, hour = 9),
        workout("sat", LocalDate.of(2026, 12, 12), 7, hour = 10),
        workout("nov", LocalDate.of(2026, 11, 30), 100, hour = 11),
        workout("jan", LocalDate.of(2026, 1, 5), 50, hour = 12),
    )

    @Test
    fun computesTotalsStreakWeekDaysAndHistoryForSundayFirstLocale() {
        val result = DashboardCalculator.compute(sampleWorkouts(), today, Locale.US)

        assertEquals(28, result.todayReps)
        // Sunday-start week: Dec 13..19 -> 5 + 12 + 0 + 30 + 15 + 28 + 0
        assertEquals(90, result.weekReps)
        // December 2026 -> 7 + 5 + 12 + 30 + 15 + 28
        assertEquals(97, result.monthReps)
        assertEquals(247, result.allTimeReps)
        // Today, yesterday, Wednesday; Tuesday (Dec 15) is a gap.
        assertEquals(3, result.streak)
        assertEquals(8, result.activeDays)

        assertEquals(listOf("today-evening", "today-morning", "yesterday", "wed", "mon", "sun", "sat", "nov", "jan"), result.workouts.map { it.id })

        assertEquals(7, result.weekDays.size)
        assertEquals(
            listOf(LocalDate.of(2026, 12, 13), LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 17), LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 19)),
            result.weekDays.map { it.date },
        )
        assertEquals(listOf("S", "M", "T", "W", "T", "F", "S"), result.weekDays.map { it.letter })
        assertEquals(listOf(5, 12, 0, 30, 15, 28, 0), result.weekDays.map { it.reps })
        assertEquals(listOf(true, true, false, true, true, true, false), result.weekDays.map { it.isDone })
        assertEquals(listOf(false, false, false, false, false, true, false), result.weekDays.map { it.isToday })
        assertEquals(listOf(false, false, false, false, false, false, true), result.weekDays.map { it.isFuture })

        assertEquals(7, result.last7Days.size)
        assertEquals(LocalDate.of(2026, 12, 12), result.last7Days.first().date)
        assertEquals(today, result.last7Days.last().date)
        assertEquals(listOf(7, 5, 12, 0, 30, 15, 28), result.last7Days.map { it.reps })
        assertEquals(listOf(false, false, false, false, false, false, true), result.last7Days.map { it.isToday })
        assertEquals(listOf("S", "S", "M", "T", "W", "T", "F"), result.last7Days.map { it.letter })

        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 18),
                LocalDate.of(2026, 12, 17),
                LocalDate.of(2026, 12, 16),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 13),
                LocalDate.of(2026, 12, 12),
                LocalDate.of(2026, 11, 30),
                LocalDate.of(2026, 1, 5),
            ),
            result.groups.map { it.date },
        )
        assertEquals(
            listOf("TODAY", "YESTERDAY", "WED · DEC 16", "MON · DEC 14", "SUN · DEC 13", "SAT · DEC 12", "MON · NOV 30", "MON · JAN 5"),
            result.groups.map { it.label },
        )
        assertEquals(listOf("today-evening", "today-morning"), result.groups.first().workouts.map { it.id })
    }

    @Test
    fun mondayFirstLocaleShiftsWeekBoundaryAndOrder() {
        val london = Locale.UK
        val result = DashboardCalculator.compute(sampleWorkouts(), today, london)

        // Monday-start week: Dec 14..20 -> Sunday Dec 13 drops out.
        assertEquals(85, result.weekReps)
        assertEquals(
            listOf(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 17), LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 19), LocalDate.of(2026, 12, 20)),
            result.weekDays.map { it.date },
        )
        assertEquals(listOf("M", "T", "W", "T", "F", "S", "S"), result.weekDays.map { it.letter })
        assertEquals(listOf(12, 0, 30, 15, 28, 0, 0), result.weekDays.map { it.reps })
        assertEquals(listOf(true, false, true, true, true, false, false), result.weekDays.map { it.isDone })
        assertEquals(listOf(false, false, false, false, true, false, false), result.weekDays.map { it.isToday })
        assertEquals(listOf(false, false, false, false, false, true, true), result.weekDays.map { it.isFuture })
        assertEquals(3, result.streak)
    }

    @Test
    fun emptyDatasetStillBuildsWeekAndBarSkeletons() {
        val result = DashboardCalculator.compute(emptyList(), today, Locale.US)
        assertEquals(0, result.todayReps)
        assertEquals(0, result.weekReps)
        assertEquals(0, result.monthReps)
        assertEquals(0, result.allTimeReps)
        assertEquals(0, result.streak)
        assertEquals(0, result.activeDays)
        assertTrue(result.workouts.isEmpty())
        assertTrue(result.groups.isEmpty())
        assertEquals(7, result.weekDays.size)
        assertEquals(7, result.last7Days.size)
        assertTrue(result.weekDays.none { it.isDone })
        assertEquals(1, result.weekDays.count { it.isToday })
        assertEquals(1, result.weekDays.count { it.isFuture })
        assertTrue(result.last7Days.all { it.reps == 0 })
    }

    @Test
    fun monthBoundaryUsesCalendarMonthsNotRollingThirtyDays() {
        val jan2 = LocalDate.of(2026, 1, 2)
        val workouts = listOf(
            workout("dec31", LocalDate.of(2025, 12, 31), 40, hour = 23),
            workout("jan1", LocalDate.of(2026, 1, 1), 10, hour = 8),
            workout("jan2", jan2, 5, hour = 9),
        )
        val result = DashboardCalculator.compute(workouts, jan2, Locale.US)
        assertEquals(5, result.todayReps)
        assertEquals(15, result.monthReps)
        assertEquals(55, result.allTimeReps)
        assertEquals(3, result.streak)
        // Sunday-start week containing Fri Jan 2 2026 starts Sun Dec 28 2025 and includes Dec 31.
        assertEquals(55, result.weekReps)
        assertEquals(listOf("TODAY", "YESTERDAY", "DEC 31, 2025"), result.groups.map { it.label })
    }

    @Test
    fun streakAnchorsTodayWhenActiveOtherwiseYesterday() {
        val yesterday = today.minusDays(1)
        // No workout today, but yesterday and the two days before are active: streak stays alive.
        val alive = listOf(
            workout("y", yesterday, 5),
            workout("d2", today.minusDays(2), 5),
            workout("d3", today.minusDays(3), 5),
            workout("gap", today.minusDays(5), 5),
        )
        assertEquals(3, DashboardCalculator.compute(alive, today, Locale.US).streak)

        // Today active but yesterday missing: streak resets to 1.
        assertEquals(1, DashboardCalculator.compute(listOf(workout("t", today, 5)), today, Locale.US).streak)

        // Neither today nor yesterday: streak is 0 even if older days are active.
        val stale = listOf(workout("d2", today.minusDays(2), 5), workout("d3", today.minusDays(3), 5))
        assertEquals(0, DashboardCalculator.compute(stale, today, Locale.US).streak)
    }

    @Test
    fun streakCountsConsecutiveDaysAcrossWeekAndMonthBoundaries() {
        val dates = listOf(
            LocalDate.of(2026, 12, 30),
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2027, 1, 1),
            LocalDate.of(2027, 1, 2),
        )
        val workouts = dates.mapIndexed { index, date -> workout("w$index", date, 3) }
        val result = DashboardCalculator.compute(workouts, LocalDate.of(2027, 1, 2), Locale.US)
        assertEquals(4, result.streak)
        // Sunday-start week containing Sat Jan 2 2027 begins Sun Dec 27 2026, so all four days count.
        assertEquals(12, result.weekReps)
        assertEquals(6, result.monthReps)
        assertEquals(12, result.allTimeReps)
    }

    @Test
    fun streakIgnoresZeroRepWorkouts() {
        val zero = workout("zero", today, 0, sets = emptyList())
        val result = DashboardCalculator.compute(listOf(zero), today, Locale.US)
        assertEquals(0, result.todayReps)
        assertEquals(0, result.streak)
        assertFalse(result.weekDays.first { it.isToday }.isDone)
    }

    @Test
    fun personalBestRequiresStrictlyMoreThanEveryEarlierWorkout() {
        val first = workout("first", today.minusDays(3), 20, hour = 9)
        val second = workout("second", today.minusDays(2), 25, hour = 9)
        val equal = workout("equal", today.minusDays(1), 25, hour = 9)
        val bigger = workout("bigger", today, 31, hour = 9)

        assertTrue(DashboardCalculator.isPersonalBest(first, listOf(first)))
        assertTrue(DashboardCalculator.isPersonalBest(second, listOf(first, second)))
        assertFalse(DashboardCalculator.isPersonalBest(equal, listOf(first, second, equal)))
        assertTrue(DashboardCalculator.isPersonalBest(bigger, listOf(first, second, equal, bigger)))
        // Earlier workout evaluated against later, larger workouts is judged only against those
        // that started before it.
        assertTrue(DashboardCalculator.isPersonalBest(first, listOf(first, second, bigger)))
        assertTrue(DashboardCalculator.isPersonalBest(second, listOf(first, second, bigger)))
        assertFalse(DashboardCalculator.isPersonalBest(workout("small", today.plusDays(1), 5), listOf(first, second, bigger)))
    }

    @Test
    fun weeksWithRepsOverOneHundredThousandStillSumExactly() {
        val huge = workout("huge", today, 120_000, sets = listOf(120_000))
        val result = DashboardCalculator.compute(listOf(huge), today, Locale.US)
        assertEquals(120_000, result.todayReps)
        assertEquals(120_000, result.weekReps)
        assertEquals(120_000, result.monthReps)
        assertEquals(120_000, result.allTimeReps)
        assertEquals(1, result.streak)
    }
}
