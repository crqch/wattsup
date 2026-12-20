package com.wattsup.app.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.random.Random
import java.util.Locale
import java.util.TreeMap
import java.util.TreeSet

/** Motivating fallback names and avatars when onboarding profile setup is skipped. */
object ProfileDefaults {
    val names = listOf(
        "Native Pusher",
        "Chad",
        "Rep Machine",
        "Tempo Titan",
        "Plank Pilot",
        "Push-up Prodigy",
        "Floor General",
        "Volt Vandal",
        "Iron Will",
        "Steady Eddie",
    )
    val avatars = listOf("💪", "🦍", "⚡", "🔥", "👑", "🚀", "🐸", "🦉")

    fun generateName(random: Random = Random.Default): String = names[random.nextInt(names.size)]

    fun generateAvatar(random: Random = Random.Default): String = avatars[random.nextInt(avatars.size)]

    fun resolveName(input: String, random: Random = Random.Default): String =
        input.trim().take(MAX_NAME_LENGTH).ifBlank { generateName(random) }

    fun resolveAvatar(input: String, random: Random = Random.Default): String =
        input.trim().take(8).ifBlank { generateAvatar(random) }

    const val MAX_NAME_LENGTH = 24
}

data class MissedDayGap(
    val startDate: LocalDate,
    val endDate: LocalDate,
) {
    val days: Int get() = (endDate.toEpochDay() - startDate.toEpochDay() + 1).toInt().coerceAtLeast(1)
}

/**
 * Streak arithmetic shared by Dashboard, Home heatmap, profile and achievements. Frozen dates are
 * treated as effective active days for streak continuity only; they never add reps or active days.
 */
object StreakCalculator {

    private const val MAX_FREEZE_DAYS = 3_660

    fun frozenDates(freezes: List<StreakFreeze>): Set<LocalDate> {
        if (freezes.isEmpty()) return emptySet()
        val out = HashSet<LocalDate>()
        freezes.forEach { freeze ->
            if (freeze.endDate.isBefore(freeze.startDate)) return@forEach
            var date = freeze.startDate
            var guard = 0
            while (!date.isAfter(freeze.endDate) && guard < MAX_FREEZE_DAYS) {
                out.add(date)
                date = date.plusDays(1)
                guard += 1
            }
        }
        return out
    }

    fun effectiveActiveDates(
        workouts: List<Workout>,
        freezes: List<StreakFreeze>,
        trackingSince: LocalDate?,
        today: LocalDate,
    ): TreeSet<LocalDate> {
        val effectiveSince = trackingSince?.let { if (it.isAfter(today)) today else it }
        val dates = TreeSet<LocalDate>()
        workouts.forEach { workout ->
            if (workout.reps <= 0) return@forEach
            val date = parseDate(workout.localDate) ?: return@forEach
            if (date.isAfter(today)) return@forEach
            if (effectiveSince != null && date.isBefore(effectiveSince)) return@forEach
            dates.add(date)
        }
        frozenDates(freezes).forEach { date ->
            if (date.isAfter(today)) return@forEach
            if (effectiveSince != null && date.isBefore(effectiveSince)) return@forEach
            dates.add(date)
        }
        return dates
    }

    fun currentStreak(dates: Set<LocalDate>, today: LocalDate = LocalDate.now()): Int {
        val yesterday = today.minusDays(1)
        val anchor = when {
            today in dates -> today
            yesterday in dates -> yesterday
            else -> return 0
        }
        var streak = 0
        var cursor = anchor
        while (cursor in dates) {
            streak += 1
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun bestStreak(dates: Iterable<LocalDate>): Int {
        val sorted = dates.sorted()
        if (sorted.isEmpty()) return 0
        var best = 1
        var current = 1
        for (index in 1 until sorted.size) {
            if (sorted[index] == sorted[index - 1].plusDays(1)) {
                current += 1
                if (current > best) best = current
            } else {
                current = 1
            }
        }
        return best
    }

    /** Date of the first run that reached each streak threshold. */
    fun streakUnlockDates(dates: Iterable<LocalDate>, thresholds: List<Int>): Map<Int, LocalDate> {
        val result = TreeMap<Int, LocalDate>()
        var previous: LocalDate? = null
        var run = 0
        for (date in dates.sorted()) {
            run = if (previous != null && date == previous.plusDays(1)) run + 1 else 1
            thresholds.forEach { threshold ->
                if (threshold !in result && run >= threshold) result[threshold] = date
            }
            previous = date
        }
        return result
    }

    /**
     * Unfrozen gaps after the first effective streak day: gaps between active/frozen days plus a
     * trailing gap up to yesterday (so a broken current streak can be restored). Newest first.
     */
    fun missedDayGaps(
        workouts: List<Workout>,
        freezes: List<StreakFreeze>,
        trackingSince: LocalDate?,
        today: LocalDate,
    ): List<MissedDayGap> {
        val effective = effectiveActiveDates(workouts, freezes, trackingSince, today)
        if (effective.isEmpty()) return emptyList()
        val sorted = effective.toList()
        val gaps = ArrayList<MissedDayGap>()
        for (index in 1 until sorted.size) {
            val previous = sorted[index - 1]
            val current = sorted[index]
            if (ChronoUnit.DAYS.between(previous, current) > 1L) {
                gaps += MissedDayGap(previous.plusDays(1), current.minusDays(1))
            }
        }
        val yesterday = today.minusDays(1)
        val last = sorted.last()
        if (last.isBefore(yesterday)) {
            gaps += MissedDayGap(last.plusDays(1), yesterday)
        }
        return gaps.sortedByDescending { it.startDate }
    }

    private fun parseDate(value: String): LocalDate? = runCatching { LocalDate.parse(value) }.getOrNull()
}

data class AchievementTier(
    val threshold: Int,
    val emoji: String,
    val title: String,
    val major: Boolean = false,
)

data class AchievementCheckpoint(
    val threshold: Int,
    val achieved: Boolean,
    val emoji: String,
    val title: String,
    val major: Boolean,
    val unlockDate: LocalDate?,
)

data class ProgressiveAchievement(
    val id: String,
    val title: String,
    val emoji: String,
    val description: String,
    val unit: String,
    /** Current live value: current streak days, today's reps, or total reps. */
    val currentValue: Int,
    /** All-time best used for checkpoint attainment: best streak, best day, or total reps. */
    val personalBest: Int,
    val checkpoints: List<AchievementCheckpoint>,
    val nextThreshold: Int?,
    val progressToNext: Float,
) {
    val achievedCount: Int get() = checkpoints.count { it.achieved }
    val nextTitle: String? get() = checkpoints.firstOrNull { !it.achieved }?.title
}

data class AchievementBadge(
    val id: String,
    val label: String,
    val description: String,
    val emoji: String,
    val hidden: Boolean,
    val repeatable: Boolean,
    val major: Boolean,
    val unlocked: Boolean,
    val count: Int,
    val unlockDates: List<LocalDate>,
) {
    val firstDate: LocalDate? get() = unlockDates.minOrNull()
    val latestDate: LocalDate? get() = unlockDates.maxOrNull()
}

sealed interface AchievementListEntry {
    val id: String

    data class Progressive(val achievement: ProgressiveAchievement) : AchievementListEntry {
        override val id: String get() = achievement.id
    }

    data class Badge(val achievement: AchievementBadge) : AchievementListEntry {
        override val id: String get() = achievement.id
    }
}

data class AchievementUnlock(
    val key: String,
    val achievementId: String,
    val label: String,
    val description: String,
    val emoji: String,
    val date: LocalDate,
    val repeatable: Boolean = false,
    val major: Boolean = false,
    val threshold: Int? = null,
    val unit: String? = null,
)

/** One celebration card; additional unlocks earned in the same workout are listed underneath. */
data class AchievementCelebration(
    val primary: AchievementUnlock,
    val additional: List<AchievementUnlock> = emptyList(),
) {
    val animationKey: String get() = (listOf(primary) + additional).joinToString("|") { it.key }
}

data class AchievementSummary(
    val progressives: List<ProgressiveAchievement>,
    val badges: List<AchievementBadge>,
    val entries: List<AchievementListEntry>,
    val unlocks: List<AchievementUnlock>,
    val currentStreak: Int,
    val bestStreak: Int,
    val totalReps: Int,
    val bestDayReps: Int,
    val activeDays: Int,
    val checkpointsEarned: Int,
    val checkpointsTotal: Int,
    val badgesEarned: Int,
    val badgesTotal: Int,
) {
    val earnedTotal: Int get() = checkpointsEarned + badgesEarned
    val total: Int get() = checkpointsTotal + badgesTotal

    /** One highest-priority unlock badge per date for the heatmap (day one is added separately). */
    fun heatmapBadges(): List<HeatmapBadge> {
        val bestByDate = LinkedHashMap<LocalDate, AchievementUnlock>()
        unlocks
            .filter { it.achievementId != "day_one" }
            .forEach { unlock ->
                val current = bestByDate[unlock.date]
                if (current == null || priority(unlock) >= priority(current)) {
                    bestByDate[unlock.date] = unlock
                }
            }
        return bestByDate.values.map { unlock ->
            HeatmapBadge(
                date = unlock.date,
                emoji = unlock.emoji,
                rotationDegrees = -18f + (kotlin.math.abs(unlock.achievementId.hashCode()) % 29).toFloat(),
                label = unlock.label,
            )
        }
    }

    private fun priority(unlock: AchievementUnlock): Int = when {
        unlock.threshold != null && unlock.major -> 100
        unlock.threshold != null -> 80
        unlock.major -> 70
        unlock.achievementId in setOf("personal_best", "best_day", "comeback", "century_days") -> 60
        unlock.achievementId in setOf("set_of_ten", "set_of_twenty", "even_split", "climbing") -> 50
        unlock.achievementId == "world_push" || unlock.achievementId == "regular_contributor" -> 45
        unlock.achievementId in setOf("early_bird", "night_owl", "dawn_and_dusk") -> 20
        else -> 35
    }
}

object AchievementCalculator {

    val STREAK_TIERS = listOf(
        AchievementTier(2, "✌️", "back-to-back"),
        AchievementTier(7, "📅", "seven straight"),
        AchievementTier(14, "🌙", "fortnight"),
        AchievementTier(30, "🗓️", "thirty straight"),
        AchievementTier(100, "🔥", "hundred days", major = true),
        AchievementTier(250, "🏆", "two-fifty", major = true),
        AchievementTier(500, "👑", "five hundred", major = true),
    )

    val DAILY_REP_TIERS = listOf(
        AchievementTier(10, "🔟", "double digits"),
        AchievementTier(25, "🪙", "quarter century"),
        AchievementTier(50, "💪", "fifty club"),
        AchievementTier(100, "💯", "hundred club", major = true),
        AchievementTier(200, "🌋", "double century", major = true),
    )

    val LIFETIME_REP_TIERS = listOf(
        AchievementTier(100, "🏅", "first hundred"),
        AchievementTier(500, "🌗", "five hundred"),
        AchievementTier(1_000, "🥇", "thousand club"),
        AchievementTier(5_000, "🚀", "five thousand", major = true),
        AchievementTier(10_000, "👑", "ten thousand", major = true),
    )

    private data class BadgeSpec(
        val id: String,
        val label: String,
        val description: String,
        val emoji: String,
        val hidden: Boolean = false,
        val repeatable: Boolean = false,
        val major: Boolean = false,
    )

    private val BADGE_SPECS = listOf(
        BadgeSpec("day_one", "day one", "the first day of your tracking journey", "🐣"),
        BadgeSpec("first_rep", "first rep", "your first logged push-up", "✅"),
        BadgeSpec("back_at_it", "back at it", "came back after 7+ days off", "🔁", repeatable = true),
        BadgeSpec("comeback", "comeback", "came back after 30+ days away", "🌱", repeatable = true),
        BadgeSpec("double_day", "double day", "logged two workouts in one day", "🌗", repeatable = true),
        BadgeSpec("triple_session", "triple session", "logged three workouts in one day", "🎩", repeatable = true),
        BadgeSpec("set_of_ten", "set of ten", "completed a single set of 10+ reps", "🏋️"),
        BadgeSpec("set_of_twenty", "set of twenty", "completed a single set of 20+ reps", "🔥", major = true),
        BadgeSpec("three_rounds", "three rounds", "finished a workout with 3+ sets", "🧱", repeatable = true),
        BadgeSpec("strong_finish", "strong finish", "finished with your biggest set", "🚀", repeatable = true),
        BadgeSpec("even_split", "even split", "matched every set in a workout", "⚖️", hidden = true, repeatable = true),
        BadgeSpec("climbing", "climbing", "built three sets strictly upward", "🪜", hidden = true, repeatable = true),
        BadgeSpec("long_haul", "long haul", "5+ active minutes in one workout", "⏱️", repeatable = true),
        BadgeSpec("ten_minute_club", "ten-minute club", "10+ active minutes in one workout", "🧘", repeatable = true, major = true),
        BadgeSpec("five_day_week", "five-day week", "worked out on 5+ days in one week", "🖐️", repeatable = true),
        BadgeSpec("full_week", "full week", "worked out every day of a calendar week", "⭐", repeatable = true),
        BadgeSpec("month_of_movement", "month of movement", "worked out on 20+ days in a month", "🏔️", repeatable = true),
        BadgeSpec("century_days", "century days", "100 lifetime active days", "🗺️", major = true),
        BadgeSpec("personal_best", "personal best", "set a new single-workout record", "🏆", repeatable = true),
        BadgeSpec("best_day", "best day yet", "set a new best single-day total", "📈", repeatable = true),
        BadgeSpec("early_bird", "early bird", "worked out before 7:00 am", "🌅", hidden = true, repeatable = true),
        BadgeSpec("night_owl", "night owl", "worked out at or after 10:00 pm", "🦉", hidden = true, repeatable = true),
        BadgeSpec("dawn_and_dusk", "dawn and dusk", "worked out at both ends of one day", "🌄", hidden = true, repeatable = true),
        BadgeSpec("weekend_double", "weekend double", "worked out on Saturday and Sunday", "🛋️", hidden = true, repeatable = true),
        BadgeSpec("leap_day", "leap day", "worked out on February 29", "🐸", hidden = true, repeatable = true),
        BadgeSpec("fresh_start", "fresh start", "worked out on January 1", "🎆", hidden = true, repeatable = true),
        BadgeSpec("anniversary", "anniversary", "worked out on your tracking anniversary", "🎂", hidden = true, repeatable = true),
        BadgeSpec("world_push", "world push", "shared your first workout with the world", "🌍"),
        BadgeSpec("regular_contributor", "regular contributor", "shared 10 workouts with the world", "🤝", repeatable = true),
    )

    private val BADGE_BY_ID = BADGE_SPECS.associateBy { it.id }

    fun compute(
        workouts: List<Workout>,
        freezes: List<StreakFreeze> = emptyList(),
        trackingSince: LocalDate? = null,
        today: LocalDate = LocalDate.now(),
        weekStart: WeekStart = WeekStart.SUNDAY,
        zoneId: ZoneId = ZoneId.systemDefault(),
        sharedWorkoutDates: List<LocalDate> = emptyList(),
    ): AchievementSummary {
        val parsed = workouts.mapNotNull { workout ->
            val date = parseDate(workout.localDate) ?: return@mapNotNull null
            if (workout.reps <= 0 || date.isAfter(today)) return@mapNotNull null
            ParsedWorkout(workout, date)
        }
        val workoutsByDate = parsed.groupBy { it.date }
        val repsByDate = workoutsByDate.mapValues { (_, list) -> list.sumOf { it.workout.reps } }
        val activeDates = TreeSet<LocalDate>().apply { addAll(repsByDate.keys) }
        val effectiveTracking = trackingSince?.let { if (it.isAfter(today)) today else it }
        val effectiveDates = StreakCalculator.effectiveActiveDates(
            workouts = parsed.map { it.workout },
            freezes = freezes,
            trackingSince = effectiveTracking,
            today = today,
        )
        val currentStreak = StreakCalculator.currentStreak(effectiveDates, today)
        val bestStreak = StreakCalculator.bestStreak(effectiveDates)
        val totalReps = repsByDate.values.sum()
        val bestDayReps = repsByDate.values.maxOrNull() ?: 0
        val todayReps = repsByDate[today] ?: 0
        val unlocks = ArrayList<AchievementUnlock>()

        val streakDates = StreakCalculator.streakUnlockDates(effectiveDates, STREAK_TIERS.map { it.threshold })
        val streakCheckpoints = checkpoints(STREAK_TIERS, bestStreak, streakDates)
        val streakNext = nextThreshold(STREAK_TIERS, bestStreak)
        val streakProgressive = ProgressiveAchievement(
            id = "streak",
            title = "streak",
            emoji = "🔥",
            description = "days in a row with a workout or a streak freeze.",
            unit = "days",
            currentValue = currentStreak,
            personalBest = bestStreak,
            checkpoints = streakCheckpoints,
            nextThreshold = streakNext?.threshold,
            progressToNext = progress(bestStreak, streakNext),
        )
        STREAK_TIERS.forEach { tier ->
            val date = streakDates[tier.threshold] ?: return@forEach
            unlocks += AchievementUnlock(
                key = "streak:${tier.threshold}",
                achievementId = "streak",
                label = tier.title,
                description = "${formatNumber(tier.threshold)}-day streak",
                emoji = tier.emoji,
                date = date,
                major = tier.major,
                threshold = tier.threshold,
                unit = "days",
            )

        }

        val dailyDates = HashMap<Int, LocalDate>()
        DAILY_REP_TIERS.forEach { tier ->
            activeDates.firstOrNull { (repsByDate[it] ?: 0) >= tier.threshold }?.let { dailyDates[tier.threshold] = it }
        }
        val dailyCheckpoints = checkpoints(DAILY_REP_TIERS, bestDayReps, dailyDates)
        val dailyNext = nextThreshold(DAILY_REP_TIERS, bestDayReps)
        val dailyProgressive = ProgressiveAchievement(
            id = "daily_reps",
            title = "reps in a day",
            emoji = "🔟",
            description = "your best single-day push-up total.",
            unit = "reps",
            currentValue = todayReps,
            personalBest = bestDayReps,
            checkpoints = dailyCheckpoints,
            nextThreshold = dailyNext?.threshold,
            progressToNext = progress(bestDayReps, dailyNext),
        )
        DAILY_REP_TIERS.forEach { tier ->
            val date = dailyDates[tier.threshold] ?: return@forEach
            unlocks += AchievementUnlock(
                key = "daily_reps:${tier.threshold}",
                achievementId = "daily_reps",
                label = tier.title,
                description = "${formatNumber(tier.threshold)}+ reps in one day",
                emoji = tier.emoji,
                date = date,
                major = tier.major,
                threshold = tier.threshold,
                unit = "reps",
            )
        }

        val lifetimeDates = HashMap<Int, LocalDate>()
        var cumulative = 0
        parsed
            .sortedWith(compareBy({ it.workout.startedAt }, { it.workout.completedAt }, { it.workout.id }))
            .forEach { item ->
                val previous = cumulative
                cumulative += item.workout.reps
                LIFETIME_REP_TIERS.forEach { tier ->
                    if (tier.threshold > previous && tier.threshold <= cumulative &&
                        tier.threshold !in lifetimeDates
                    ) {
                        lifetimeDates[tier.threshold] = item.date
                    }
                }
            }
        val lifetimeCheckpoints = checkpoints(LIFETIME_REP_TIERS, totalReps, lifetimeDates)
        val lifetimeNext = nextThreshold(LIFETIME_REP_TIERS, totalReps)
        val lifetimeProgressive = ProgressiveAchievement(
            id = "lifetime_reps",
            title = "lifetime reps",
            emoji = "🏅",
            description = "every push-up you have ever logged.",
            unit = "reps",
            currentValue = totalReps,
            personalBest = totalReps,
            checkpoints = lifetimeCheckpoints,
            nextThreshold = lifetimeNext?.threshold,
            progressToNext = progress(totalReps, lifetimeNext),
        )
        LIFETIME_REP_TIERS.forEach { tier ->
            val date = lifetimeDates[tier.threshold] ?: return@forEach
            unlocks += AchievementUnlock(
                key = "lifetime_reps:${tier.threshold}",
                achievementId = "lifetime_reps",
                label = tier.title,
                description = "${formatNumber(tier.threshold)} lifetime reps",
                emoji = tier.emoji,
                date = date,
                major = tier.major,
                threshold = tier.threshold,
                unit = "reps",
            )
        }

        val events = buildBadgeEvents(
            parsed = parsed,
            activeDates = activeDates,
            repsByDate = repsByDate,
            workoutsByDate = workoutsByDate,
            effectiveTracking = effectiveTracking,
            today = today,
            weekStart = weekStart,
            zoneId = zoneId,
            sharedWorkoutDates = sharedWorkoutDates,
        )

        val badges = BADGE_SPECS.map { spec ->
            val dates = events[spec.id].orEmpty().sorted()
            if (spec.repeatable) {
                dates.forEachIndexed { index, date ->
                    unlocks += AchievementUnlock(
                        key = "badge:${spec.id}:${index + 1}",
                        achievementId = spec.id,
                        label = spec.label,
                        description = spec.description,
                        emoji = spec.emoji,
                        date = date,
                        repeatable = true,
                        major = spec.major,
                    )
                }
            } else {
                val date = dates.firstOrNull()
                if (date != null) {
                    unlocks += AchievementUnlock(
                        key = "badge:${spec.id}",
                        achievementId = spec.id,
                        label = spec.label,
                        description = spec.description,
                        emoji = spec.emoji,
                        date = date,
                        major = spec.major,
                    )
                }
            }
            AchievementBadge(
                id = spec.id,
                label = spec.label,
                description = spec.description,
                emoji = spec.emoji,
                hidden = spec.hidden,
                repeatable = spec.repeatable,
                major = spec.major,
                unlocked = dates.isNotEmpty(),
                count = dates.size,
                unlockDates = dates,
            )
        }

        val progressives = listOf(streakProgressive, dailyProgressive, lifetimeProgressive)
        val visibleBadges = badges.filter { !it.hidden }
        val hiddenBadges = badges.filter { it.hidden }
        val entries = progressives.map { AchievementListEntry.Progressive(it) } +
            visibleBadges.map { AchievementListEntry.Badge(it) } +
            hiddenBadges.map { AchievementListEntry.Badge(it) }
        return AchievementSummary(
            progressives = progressives,
            badges = badges,
            entries = entries,
            unlocks = unlocks.sortedWith(compareBy({ it.date }, { it.key })),
            currentStreak = currentStreak,
            bestStreak = bestStreak,
            totalReps = totalReps,
            bestDayReps = bestDayReps,
            activeDays = activeDates.size,
            checkpointsEarned = progressives.sumOf { it.achievedCount },
            checkpointsTotal = progressives.sumOf { it.checkpoints.size },
            badgesEarned = badges.count { it.unlocked },
            badgesTotal = badges.size,
        )
    }

    fun newUnlocks(summary: AchievementSummary, seenKeys: Set<String>): List<AchievementUnlock> =
        summary.unlocks
            .filter { it.key !in seenKeys }
            .sortedWith(compareBy({ it.major }, { it.date }, { it.key }))

    private fun checkpoints(
        tiers: List<AchievementTier>,
        value: Int,
        dates: Map<Int, LocalDate>,
    ): List<AchievementCheckpoint> = tiers.map { tier ->
        AchievementCheckpoint(
            threshold = tier.threshold,
            achieved = value >= tier.threshold,
            emoji = tier.emoji,
            title = tier.title,
            major = tier.major,
            unlockDate = dates[tier.threshold],
        )
    }

    private fun nextThreshold(tiers: List<AchievementTier>, value: Int): AchievementTier? =
        tiers.firstOrNull { it.threshold > value }

    private fun progress(value: Int, next: AchievementTier?): Float {
        if (next == null) return 1f
        if (next.threshold <= 0) return 1f
        return (value.toFloat() / next.threshold.toFloat()).coerceIn(0f, 1f)
    }

    private fun parseDate(value: String): LocalDate? = runCatching { LocalDate.parse(value) }.getOrNull()

    private fun formatNumber(value: Int): String = String.format(Locale.US, "%,d", value)

    private data class ParsedWorkout(val workout: Workout, val date: LocalDate)

    private fun buildBadgeEvents(
        parsed: List<ParsedWorkout>,
        activeDates: TreeSet<LocalDate>,
        repsByDate: Map<LocalDate, Int>,
        workoutsByDate: Map<LocalDate, List<ParsedWorkout>>,
        effectiveTracking: LocalDate?,
        today: LocalDate,
        weekStart: WeekStart,
        zoneId: ZoneId,
        sharedWorkoutDates: List<LocalDate>,
    ): Map<String, List<LocalDate>> {
        val events = HashMap<String, MutableList<LocalDate>>()
        fun add(id: String, date: LocalDate) {
            events.getOrPut(id) { ArrayList() }.add(date)
        }
        val sortedWorkouts = parsed.sortedWith(
            compareBy({ it.workout.startedAt }, { it.workout.completedAt }, { it.workout.id }),
        )
        val firstDay = effectiveTracking ?: activeDates.firstOrNull()
        if (firstDay != null && !firstDay.isAfter(today)) add("day_one", firstDay)
        sortedWorkouts.firstOrNull()?.let { add("first_rep", it.date) }

        val sortedActive = activeDates.toList()
        for (index in 1 until sortedActive.size) {
            val previous = sortedActive[index - 1]
            val current = sortedActive[index]
            val daysBetween = ChronoUnit.DAYS.between(previous, current)
            if (daysBetween >= 8L) add("back_at_it", current)
            if (daysBetween >= 31L) add("comeback", current)
        }
        workoutsByDate.forEach { (date, list) ->
            if (list.size >= 2) add("double_day", date)
            if (list.size >= 3) add("triple_session", date)
        }

        sortedWorkouts.forEach { item ->
            val workout = item.workout
            val sets = workout.sets.filter { it > 0 }
            if (sets.any { it >= 10 }) add("set_of_ten", item.date)
            if (sets.any { it >= 20 }) add("set_of_twenty", item.date)
            if (sets.size >= 3) add("three_rounds", item.date)
            if (sets.size >= 2 && sets.last() > sets.dropLast(1).maxOrNull().orZero()) {
                add("strong_finish", item.date)
            }
            if (sets.size >= 2 && sets.distinct().size == 1 && sets.first() > 0) {
                add("even_split", item.date)
            }
            if (sets.size >= 3 && sets.zipWithNext().all { (a, b) -> b > a }) {
                add("climbing", item.date)
            }
            if (workout.durationMs >= 300_000L) add("long_haul", item.date)
            if (workout.durationMs >= 600_000L) add("ten_minute_club", item.date)
            if (workout.reps > 0) Unit
        }
        // set_of_ten / set_of_twenty are one-time firsts; keep only the earliest date.
        listOf("set_of_ten", "set_of_twenty").forEach { id ->
            events[id]?.let { dates -> events[id] = arrayListOf(dates.min()) }
        }

        var bestWorkoutReps = 0
        sortedWorkouts.forEach { item ->
            val reps = item.workout.reps
            if (reps > bestWorkoutReps) {
                add("personal_best", item.date)
                bestWorkoutReps = reps
            }
        }
        var bestDay = 0
        sortedActive.forEach { date ->
            val reps = repsByDate[date] ?: 0
            if (reps > bestDay) {
                add("best_day", date)
                bestDay = reps
            }
        }

        val weekGroups = sortedActive.groupBy { startOfWeek(it, weekStart) }
        weekGroups.forEach { (weekStartDate, dates) ->
            if (effectiveTracking != null && weekStartDate.isBefore(effectiveTracking)) return@forEach
            if (dates.size >= 5) add("five_day_week", dates[4])
            if (dates.size >= 7) add("full_week", dates[6])
        }
        val monthGroups = sortedActive.groupBy { YearMonth.from(it) }
        monthGroups.forEach { (_, dates) ->
            if (dates.size >= 20) add("month_of_movement", dates[19])
        }
        if (sortedActive.size >= 100) add("century_days", sortedActive[99])

        workoutsByDate.forEach { (date, list) ->
            val times = list.map { Instant.ofEpochMilli(it.workout.completedAt).atZone(zoneId).toLocalTime() }
            if (times.any { it.hour < 7 }) add("early_bird", date)
            if (times.any { it.hour >= 22 }) add("night_owl", date)
            if (times.any { it.hour < 8 } && times.any { it.hour >= 20 }) add("dawn_and_dusk", date)
        }

        val weekends = HashSet<LocalDate>()
        sortedActive.forEach { date ->
            val dow = date.dayOfWeek
            if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
                weekends.add(
                    if (dow == DayOfWeek.SATURDAY) date else date.minusDays(1),
                )
            }
        }
        weekends.forEach { saturday ->
            val sunday = saturday.plusDays(1)
            if (saturday in activeDates && sunday in activeDates) add("weekend_double", sunday)
        }

        sortedActive.forEach { date ->
            if (date.monthValue == 2 && date.dayOfMonth == 29) add("leap_day", date)
            if (date.monthValue == 1 && date.dayOfMonth == 1) add("fresh_start", date)
        }
        if (effectiveTracking != null) {
            for (year in 1..100) {
                val anniversary = runCatching { effectiveTracking.plusYears(year.toLong()) }.getOrNull() ?: continue
                if (anniversary.isAfter(today)) break
                if (anniversary in activeDates) add("anniversary", anniversary)
            }
        }

        val shared = sharedWorkoutDates.sorted()
        if (shared.isNotEmpty()) add("world_push", shared.first())
        var index = 9
        while (index < shared.size) {
            add("regular_contributor", shared[index])
            index += 10
        }
        return events
    }

    private fun Int?.orZero(): Int = this ?: 0

    private fun startOfWeek(date: LocalDate, weekStart: WeekStart): LocalDate {
        val startDay = weekStart.dayOfWeek
        return date.with(TemporalAdjusters.previousOrSame(startDay))
    }
}
