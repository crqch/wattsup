package com.wattsup.app.domain

import com.wattsup.app.util.formatHistoryGroupLabel
import com.wattsup.app.util.weekdayLetter
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * Pure statistics for Home, History, the month calendar and Summary. All time bucketing uses the
 * `localDate` stored on each workout (derived in the device's zone at save time), so results are
 * stable regardless of when or where they are recomputed.
 */
object DashboardCalculator {

    fun compute(
        workouts: List<Workout>,
        today: LocalDate,
        locale: Locale = Locale.US,
        weekStart: WeekStart? = null,
        frozenDates: Set<LocalDate> = emptySet(),
    ): DashboardData {
        val sorted = workouts.sortedByDescending { it.completedAt }
        val byDate: Map<LocalDate, List<Workout>> = sorted.groupBy { LocalDate.parse(it.localDate) }
        val repsByDate: Map<LocalDate, Int> = byDate.mapValues { (_, list) -> list.sumOf { it.reps } }

        val todayReps = repsByDate[today] ?: 0

        // An explicit user setting wins; null falls back to the locale's first day (Sunday in
        // en-US, Monday in en-GB) for callers that have no setting.
        val startDay = weekStart?.dayOfWeek ?: WeekFields.of(locale).firstDayOfWeek
        val weekStartDate = today.with(TemporalAdjusters.previousOrSame(startDay))
        val weekDates = (0L..7L).map { weekStartDate.plusDays(it) }
        val weekEnd = weekStartDate.plusDays(6)
        val weekReps = repsByDate.filterKeys { !it.isBefore(weekStartDate) && !it.isAfter(weekEnd) }.values.sum()

        val currentMonth = YearMonth.from(today)
        val monthReps = repsByDate.filterKeys { YearMonth.from(it) == currentMonth }.values.sum()

        val allTimeReps = sorted.sumOf { it.reps }

        val weekDays = weekDates.take(7).map { date ->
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
            streak = streakFrom(repsByDate, today, frozenDates),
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
    fun streakFrom(
        repsByDate: Map<LocalDate, Int>,
        today: LocalDate,
        frozenDates: Set<LocalDate> = emptySet(),
    ): Int {
        fun active(date: LocalDate): Boolean = (repsByDate[date] ?: 0) > 0 || date in frozenDates
        val yesterday = today.minusDays(1)
        val anchor = when {
            active(today) -> today
            active(yesterday) -> yesterday
            else -> return 0
        }
        var streak = 0
        var cursor = anchor
        while (active(cursor)) {
            streak += 1
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /**
     * Month grid limited to the tracking window: days before [trackingSince] are blank and never
     * active, months before it are unreachable, and [trackingSince] is marked as the start date.
     * Requested months outside the window are clamped to the tracking-onset month or current month.
     */
    fun computeMonthCalendar(
        workouts: List<Workout>,
        today: LocalDate,
        month: YearMonth,
        trackingSince: LocalDate,
        weekStart: WeekStart? = null,
        locale: Locale = Locale.US,
    ): MonthCalendar {
        val effectiveTracking = if (trackingSince.isAfter(today)) today else trackingSince
        val todayMonth = YearMonth.from(today)
        val minMonth = YearMonth.from(effectiveTracking).coerceAtMost(todayMonth)
        val displayedMonth = month.coerceIn(minMonth, todayMonth)
        val startDay = weekStart?.dayOfWeek ?: WeekFields.of(locale).firstDayOfWeek

        val repsByDate: Map<LocalDate, Int> = workouts
            .groupBy { LocalDate.parse(it.localDate) }
            .mapValues { (_, list) -> list.sumOf { it.reps } }

        val firstOfMonth = displayedMonth.atDay(1)
        val leadingBlanks = (firstOfMonth.dayOfWeek.value - startDay.value + 7) % 7
        val daysInMonth = displayedMonth.lengthOfMonth()

        val cells = ArrayList<CalendarDay?>()
        repeat(leadingBlanks) { cells.add(null) }

        var totalReps = 0
        var activeDays = 0
        val activeDates = ArrayList<LocalDate>()

        for (day in 1..daysInMonth) {
            val date = displayedMonth.atDay(day)
            val beforeTracking = date.isBefore(effectiveTracking)
            val future = date.isAfter(today)
            val rawReps = repsByDate[date] ?: 0
            val visibleReps = if (beforeTracking || future) 0 else rawReps
            val active = visibleReps > 0
            if (active) {
                totalReps += visibleReps
                activeDays += 1
                activeDates.add(date)
            }
            cells.add(
                CalendarDay(
                    date = date,
                    dayOfMonth = day,
                    reps = visibleReps,
                    isToday = date == today,
                    isFuture = future,
                    isBeforeTracking = beforeTracking,
                    isStartDate = date == effectiveTracking,
                    isActive = active,
                ),
            )
        }
        while (cells.size % 7 != 0) cells.add(null)
        val weeks = cells.chunked(7).map { CalendarWeek(it) }

        val firstWeekStart = firstOfMonth.minusDays(leadingBlanks.toLong())
        val weekdayLetters = (0L..6L).map { weekdayLetter(firstWeekStart.plusDays(it), locale) }

        return MonthCalendar(
            month = displayedMonth,
            weeks = weeks,
            weekdayLetters = weekdayLetters,
            totalReps = totalReps,
            activeDays = activeDays,
            bestStreak = longestStreak(activeDates),
            trackingSince = effectiveTracking,
            today = today,
            canGoOlder = displayedMonth.isAfter(minMonth),
            canGoNewer = displayedMonth.isBefore(todayMonth),
        )
    }

    private fun longestStreak(sortedDates: List<LocalDate>): Int {
        if (sortedDates.isEmpty()) return 0
        var best = 1
        var current = 1
        for (index in 1 until sortedDates.size) {
            if (sortedDates[index] == sortedDates[index - 1].plusDays(1)) {
                current += 1
                if (current > best) best = current
            } else {
                current = 1
            }
        }
        return best
    }

    /** True for the user's first workout or when its total reps beat every earlier workout. */
    fun isPersonalBest(workout: Workout, all: List<Workout>): Boolean {
        val previous = all.filter { it.id != workout.id && it.startedAt < workout.startedAt }
        if (previous.isEmpty()) return true
        return workout.reps > previous.maxOf { it.reps }
    }
}
