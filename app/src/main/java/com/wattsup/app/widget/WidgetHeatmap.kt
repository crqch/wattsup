package com.wattsup.app.widget

import com.wattsup.app.domain.PushupHeatmap

internal fun PushupHeatmap.todayReps(): Int =
    weeks.asSequence()
        .flatMap { it.days.asSequence() }
        .firstOrNull { it.isToday }
        ?.reps
        ?: 0

/**
 * Returns a copy of the heatmap limited to the most recent [count] weeks.
 *
 * Badges outside the visible window are dropped and the visible totals/active-day count are
 * recomputed so labels under a responsive subset never quote numbers for hidden weeks.
 */
internal fun PushupHeatmap.recentWeeks(count: Int): PushupHeatmap {
    if (weeks.isEmpty()) return this
    val takeCount = count.coerceIn(1, weeks.size)
    val selectedWeeks = weeks.takeLast(takeCount)
    val visibleDates = HashSet<java.time.LocalDate>()
    var visibleTotal = 0
    var visibleActiveDays = 0
    var visibleBestDay = 0
    selectedWeeks.forEach { week ->
        week.days.forEach { day ->
            visibleDates += day.date
            if (!day.isFuture && !day.isBeforeTracking) {
                visibleTotal += day.reps
                if (day.reps > 0) visibleActiveDays += 1
                if (day.reps > visibleBestDay) visibleBestDay = day.reps
            }
        }
    }
    val visibleStart = selectedWeeks.firstOrNull()?.days?.firstOrNull()?.date ?: startDate
    val visibleEnd = selectedWeeks.lastOrNull()?.days?.lastOrNull()?.date ?: endDate
    return copy(
        weeks = selectedWeeks,
        startDate = visibleStart,
        endDate = visibleEnd,
        totalReps = visibleTotal,
        activeDays = visibleActiveDays,
        bestDayReps = visibleBestDay,
        badges = badges.filter { it.date in visibleDates },
    )
}
