package com.wattsup.app.domain

import com.wattsup.app.util.formatHistoryGroupLabel
import com.wattsup.app.util.weekdayLetter
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * Pure statistics for Home, History and Summary. All time bucketing uses the `localDate` stored on
 * each workout (derived in the device's zone at save time), so results are stable regardless of
 * when or where they are recomputed. See PLAN.md §6.4 for the rules.
 */
object DashboardCalculator {

    fun compute(
        workouts: List<Workout>,
        today: LocalDate,
        locale: Locale = Locale.US,
    ): DashboardData {
        val sorted = workouts.sortedByDescending { it.completedAt }
        val byDate: Map<LocalDate, List<Workout>> = sorted.groupBy { LocalDate.parse(it.localDate) }
        val repsByDate: Map<LocalDate, Int> = byDate.mapValues { (_, list) -> list.sumOf { it.reps } }

        val todayReps = repsByDate[today] ?: 0

        val weekFields = WeekFields.of(locale)
        val weekStart = today.with(TemporalAdjusters.previousOrSame(weekFields.firstDayOfWeek))
        val weekDates = (0L..6L).map { weekStart.plusDays(it) }
        val weekEnd = weekStart.plusDays(6)
        val weekReps = repsByDate.filterKeys { !it.isBefore(weekStart) && !it.isAfter(weekEnd) }.values.sum()

        val currentMonth = YearMonth.from(today)
        val monthReps = repsByDate.filterKeys { YearMonth.from(it) == currentMonth }.values.sum()

        val allTimeReps = sorted.sumOf { it.reps }

        val weekDays = weekDates.map { date ->
            val reps = repsByDate[date] ?: 0
            val isToday = date == today
            val isFuture = date.isAfter(today)
            DayMark(
                date = date,
                letter = weekdayLetter(date, locale),
                reps = reps,
                isToday = isToday,
                isFuture = isFuture,
                isDone = !isFuture && reps > 0,
            )
        }

        val last7Days = (6L downTo 0L).map { offset ->
            val date = today.minusDays(offset)
            DayBar(
                date = date,
                letter = weekdayLetter(date, locale),
                reps = repsByDate[date] ?: 0,
                isToday = date == today,
            )
        }

        val groups = byDate.keys
            .sortedDescending()
            .map { date ->
                WorkoutGroup(
                    date = date,
                    label = formatHistoryGroupLabel(date, today, locale),
                    workouts = byDate[date].orEmpty().sortedByDescending { it.completedAt },
                )
            }

        return DashboardData(
            todayReps = todayReps,
            weekReps = weekReps,
            monthReps = monthReps,
            allTimeReps = allTimeReps,
            streak = streakFrom(repsByDate, today),
            weekDays = weekDays,
            last7Days = last7Days,
            groups = groups,
            workouts = sorted,
            activeDays = repsByDate.count { (_, reps) -> reps > 0 },
        )
    }

    /**
     * Consecutive days with at least one rep, anchored at today when today is active, otherwise
     * at yesterday so a streak stays alive until the end of the current day.
     */
    fun streakFrom(repsByDate: Map<LocalDate, Int>, today: LocalDate): Int {
        val activeToday = (repsByDate[today] ?: 0) > 0
        val yesterday = today.minusDays(1)
        val anchor = when {
            activeToday -> today
            (repsByDate[yesterday] ?: 0) > 0 -> yesterday
            else -> return 0
        }
        var streak = 0
        var cursor = anchor
        while ((repsByDate[cursor] ?: 0) > 0) {
            streak += 1
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /** True for the user's first workout or when its total reps beat every earlier workout. */
    fun isPersonalBest(workout: Workout, all: List<Workout>): Boolean {
        val previous = all.filter { it.id != workout.id && it.startedAt < workout.startedAt }
        if (previous.isEmpty()) return true
        return workout.reps > previous.maxOf { it.reps }
    }
}
