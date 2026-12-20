package com.wattsup.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.max

/** One day in the progress heatmap grid. */
data class HeatmapDay(
    val date: LocalDate,
    val reps: Int,
    /** 0 = none, 1..4 = increasing intensity. */
    val level: Int,
    val isToday: Boolean,
    val isFuture: Boolean,
    val isBeforeTracking: Boolean,
    val isFirstDay: Boolean = false,
)

/** Seven days in one heatmap column, starting on the chosen week start day. */
data class HeatmapWeek(val days: List<HeatmapDay>)

/**
 * An emoji achievement badge pinned near a heatmap day (for example the hatching chick on the
 * tracking start day). Future milestones can add more badges without changing the grid renderers.
 * [label] is the short human-readable achievement title shown in the day detail dialog.
 */
data class HeatmapBadge(
    val date: LocalDate,
    val emoji: String,
    val rotationDegrees: Float = -16f,
    val label: String = "",
    val description: String = "",
)

/** Rolling window of daily push-up activity for the in-app heatmap and home-screen widget. */
data class PushupHeatmap(
    val weeks: List<HeatmapWeek>,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val totalReps: Int,
    val activeDays: Int,
    val bestDayReps: Int,
    val currentStreak: Int,
    val firstDay: LocalDate? = null,
    val badges: List<HeatmapBadge> = emptyList(),
)

/**
 * Builds a compact contribution-style heatmap for push-ups. Weeks are columns (oldest to newest)
 * and days run top to bottom in the configured week order. Days after today are marked future and
 * days before the tracking start date stay empty, matching the History calendar rules.
 */
object HeatmapCalculator {
    const val DEFAULT_WEEKS = 15
    const val MAX_HISTORY_WEEKS = 520

    /** Future columns appended on the in-app progress view so the current week sits centered. */
    const val FUTURE_TRAILING_WEEKS = 7

    /**
     * @param scrollableHistory when true, the grid grows older than [weeks] as far back as the
     * earliest tracked day or workout (capped at [MAX_HISTORY_WEEKS]), so the in-app heatmap can
     * scroll to every entry. When false (widgets), the grid stays a fixed [weeks] window.
     */
    fun compute(
        workouts: List<Workout>,
        today: LocalDate,
        weeks: Int = DEFAULT_WEEKS,
        weekStart: WeekStart = WeekStart.SUNDAY,
        trackingSince: LocalDate? = null,
        scrollableHistory: Boolean = false,
        frozenDates: Set<LocalDate> = emptySet(),
        extraBadges: List<HeatmapBadge> = emptyList(),
    ): PushupHeatmap {
        val requestedWeeks = weeks.coerceIn(4, MAX_HISTORY_WEEKS)
        val startOfCurrentWeek = startOfWeek(today, weekStart)
        val effectiveTracking = trackingSince?.let { if (it.isAfter(today)) today else it }
        val earliestWorkoutDate = workouts.mapNotNull { workout ->
            runCatching { LocalDate.parse(workout.localDate) }.getOrNull()
        }.filter { it <= today }.minOrNull()
        val firstDay = effectiveTracking ?: earliestWorkoutDate
        val earliestRelevant = if (scrollableHistory) {
            listOfNotNull(effectiveTracking, earliestWorkoutDate).minOrNull()
        } else {
            null
        }
        val neededWeeks = earliestRelevant?.let { earliest ->
            val earliestWeekStart = startOfWeek(earliest, weekStart)
            val daysBetween = ChronoUnit.DAYS.between(earliestWeekStart, startOfCurrentWeek)
            (max(0L, daysBetween) / 7L).toInt() + 1
        } ?: requestedWeeks
        val trailingFutureWeeks = if (scrollableHistory) FUTURE_TRAILING_WEEKS else 0
        val pastColumnCount = max(requestedWeeks, neededWeeks)
            .coerceAtMost(MAX_HISTORY_WEEKS - trailingFutureWeeks)
        val columnCount = pastColumnCount + trailingFutureWeeks
        val startDate = startOfCurrentWeek.minusWeeks((pastColumnCount - 1).toLong())
        val endDate = startOfCurrentWeek.plusWeeks(trailingFutureWeeks.toLong()).plusDays(6)
        val repsByDate = HashMap<LocalDate, Int>()
        for (workout in workouts) {
            val date = runCatching { LocalDate.parse(workout.localDate) }.getOrNull() ?: continue
            if (date.isBefore(startDate) || date.isAfter(endDate)) continue
            if (effectiveTracking != null && date.isBefore(effectiveTracking)) continue
            repsByDate[date] = (repsByDate[date] ?: 0) + workout.reps
        }

        // Scale colours against the biggest day in the tracked range so the strongest day always
        // reaches full volt, no matter whether the user's normal day is 10 reps or 200.
        val maxDayReps = repsByDate
            .filterKeys { !it.isAfter(today) }
            .values
            .maxOrNull() ?: 0
        var totalReps = 0
        var activeDays = 0
        var bestDayReps = 0
        val columns = mutableListOf<HeatmapWeek>()
        for (weekIndex in 0 until columnCount) {
            val days = mutableListOf<HeatmapDay>()
            for (dayIndex in 0 until 7) {
                val date = startDate.plusDays((weekIndex * 7 + dayIndex).toLong())
                val isFuture = date.isAfter(today)
                val isBeforeTracking = effectiveTracking != null && date.isBefore(effectiveTracking)
                val reps = if (isFuture || isBeforeTracking) 0 else repsByDate[date] ?: 0
                if (!isFuture && !isBeforeTracking) {
                    totalReps += reps
                    if (reps > 0) activeDays += 1
                    if (reps > bestDayReps) bestDayReps = reps
                }
                days += HeatmapDay(
                    date = date,
                    reps = reps,
                    level = if (isFuture || isBeforeTracking) 0 else levelFor(reps, maxDayReps),
                    isToday = date == today,
                    isFuture = isFuture,
                    isBeforeTracking = isBeforeTracking,
                    isFirstDay = date == firstDay,
                )
            }
            columns += HeatmapWeek(days)
        }
        val dayOneBadges = if (firstDay != null && !firstDay.isBefore(startDate) && !firstDay.isAfter(today)) {
            listOf(
                HeatmapBadge(
                    date = firstDay,
                    emoji = "\uD83D\uDC23",
                    rotationDegrees = -16f,
                    label = "day one",
                    description = "the first day of your tracking journey",
                ),
            )
        } else {
            emptyList()
        }
        val extraInRange = extraBadges
            .filter { badge ->
                badge.label != "day one" &&
                    badge.date != firstDay &&
                    !badge.date.isBefore(startDate) &&
                    !badge.date.isAfter(today) &&
                    (effectiveTracking == null || !badge.date.isBefore(effectiveTracking))
            }
            .distinctBy { it.date }
        return PushupHeatmap(
            weeks = columns,
            startDate = startDate,
            endDate = endDate,
            totalReps = totalReps,
            activeDays = activeDays,
            bestDayReps = bestDayReps,
            currentStreak = currentStreak(workouts, today, effectiveTracking, frozenDates),
            firstDay = firstDay,
            // One pin per day; day one is owned solely by HeatmapCalculator so it never doubles.
            badges = (dayOneBadges + extraInRange)
                .filter { it.label != "day one" || it.date == firstDay }
                .distinctBy { it.date },
        )
    }

    /**
     * Relative intensity: empty is 0, then four quartiles of [maxReps] (the biggest day in the
     * tracked range). The max day always reaches level 4, and thresholds adapt automatically to
     * the user's normal volume.
     */
    fun levelFor(reps: Int, maxReps: Int): Int {
        if (reps <= 0 || maxReps <= 0) return 0
        val ratio = reps.toFloat() / maxReps.toFloat()
        return when {
            ratio <= 0.25f -> 1
            ratio <= 0.50f -> 2
            ratio <= 0.75f -> 3
            else -> 4
        }
    }

    /** Workouts stored for [date], in chronological order; malformed dates are ignored. */
    fun workoutsForDay(workouts: List<Workout>, date: LocalDate): List<Workout> =
        workouts
            .filter { workout ->
                runCatching { LocalDate.parse(workout.localDate) }.getOrNull() == date
            }
            .sortedBy { it.startedAt }

    /** Badges pinned to [date], preserving their configured order. */
    fun badgesForDay(badges: List<HeatmapBadge>, date: LocalDate): List<HeatmapBadge> =
        badges.filter { it.date == date }

    private fun startOfWeek(date: LocalDate, weekStart: WeekStart): LocalDate {
        val current = date.dayOfWeek.value % 7
        val target = weekStart.dayOfWeek.value % 7
        val delta = (current - target + 7) % 7
        return date.minusDays(delta.toLong())
    }

    private fun currentStreak(
        workouts: List<Workout>,
        today: LocalDate,
        trackingSince: LocalDate?,
        frozenDates: Set<LocalDate>,
    ): Int {
        val activeDates = workouts.mapNotNull { workout ->
            runCatching { LocalDate.parse(workout.localDate) }.getOrNull()
        }.filter { it <= today && (trackingSince == null || !it.isBefore(trackingSince)) }.toHashSet()
        activeDates += frozenDates.filter { it <= today && (trackingSince == null || !it.isBefore(trackingSince)) }
        if (activeDates.isEmpty()) return 0
        var cursor = when {
            today in activeDates -> today
            today.minusDays(1) in activeDates -> today.minusDays(1)
            else -> return 0
        }
        var streak = 0
        while (cursor in activeDates) {
            streak += 1
            cursor = cursor.minusDays(1)
        }
        return streak
    }
}
