package com.wattsup.app.domain

import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementsTest {

    private val today = LocalDate.of(2026, 12, 20)

    private fun epoch(date: LocalDate, hour: Int = 12, minute: Int = 0): Long =
        date.atTime(hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun workout(
        id: String,
        date: LocalDate,
        reps: Int,
        sets: List<Int> = listOf(reps),
        durationMs: Long = 60_000L,
        hour: Int = 12,
        minute: Int = 0,
    ): Workout = Workout(
        id = id,
        startedAt = epoch(date, hour, minute) - durationMs,
        completedAt = epoch(date, hour, minute),
        localDate = date.toString(),
        reps = reps,
        sets = sets,
        durationMs = durationMs,
        restMs = 0L,
    )

    private fun badge(summary: AchievementSummary, id: String): AchievementBadge =
        summary.badges.first { it.id == id }

    private fun progressive(summary: AchievementSummary, id: String): ProgressiveAchievement =
        summary.progressives.first { it.id == id }

    @Test
    fun streakProgressFreezeRestorationAndHighTiers() {
        val start = LocalDate.of(2026, 12, 1)
        val workouts = (0 until 10)
            .filter { it != 3 }
            .map { offset -> workout("w$offset", start.plusDays(offset.toLong()), 10) }
        val freeze = StreakFreeze(
            id = "f1",
            startDate = start.plusDays(3),
            endDate = start.plusDays(3),
            reason = "sick",
        )
        val withFreeze = AchievementCalculator.compute(
            workouts = workouts,
            freezes = listOf(freeze),
            trackingSince = start,
            today = start.plusDays(9),
            weekStart = WeekStart.SUNDAY,
            zoneId = ZoneOffset.UTC,
        )
        assertEquals(10, withFreeze.currentStreak)
        assertEquals(10, withFreeze.bestStreak)
        val streak = progressive(withFreeze, "streak")
        assertEquals(10, streak.currentValue)
        assertEquals(10, streak.personalBest)
        assertEquals(listOf(true, true, false, false, false, false, false), streak.checkpoints.map { it.achieved })
        assertEquals(14, streak.nextThreshold)
        assertEquals(10f / 14f, streak.progressToNext, 0.0001f)
        assertEquals("fortnight", streak.nextTitle)
        assertTrue(StreakCalculator.missedDayGaps(workouts, listOf(freeze), start, start.plusDays(9)).isEmpty())
        val gap = StreakCalculator.missedDayGaps(workouts, emptyList(), start, start.plusDays(9)).single()
        assertEquals(start.plusDays(3), gap.startDate)
        assertEquals(1, gap.days)
        val withoutFreeze = AchievementCalculator.compute(
            workouts = workouts,
            trackingSince = start,
            today = start.plusDays(9),
            zoneId = ZoneOffset.UTC,
        )
        assertEquals(6, withoutFreeze.currentStreak)
        assertEquals(6, withoutFreeze.bestStreak)

        val longStart = today.minusDays(499)
        val longWorkouts = (0 until 500).map { offset ->
            workout("l$offset", longStart.plusDays(offset.toLong()), 5)
        }
        val longSummary = AchievementCalculator.compute(
            workouts = longWorkouts,
            trackingSince = longStart,
            today = today,
            zoneId = ZoneOffset.UTC,
        )
        assertEquals(500, longSummary.currentStreak)
        val unlockByKey = longSummary.unlocks.associateBy { it.key }
        assertNotNull(unlockByKey["streak:100"])
        assertNotNull(unlockByKey["streak:250"])
        assertNotNull(unlockByKey["streak:500"])
        assertEquals(longStart.plusDays(99), unlockByKey.getValue("streak:100").date)
        assertEquals(longStart.plusDays(499), unlockByKey.getValue("streak:500").date)
        assertTrue(unlockByKey.getValue("streak:500").major)
    }

    @Test
    fun dailyAndLifetimeProgressiveCheckpointsAndDates() {
        val day1 = today.minusDays(2)
        val day2 = today.minusDays(1)
        val workouts = listOf(
            workout("a", day1, reps = 30, sets = listOf(10, 20)),
            workout("b", day2, reps = 120, sets = listOf(40, 40, 40)),
        )
        val summary = AchievementCalculator.compute(
            workouts = workouts,
            trackingSince = day1,
            today = today,
            zoneId = ZoneOffset.UTC,
        )
        val daily = progressive(summary, "daily_reps")
        assertEquals(0, daily.currentValue)
        assertEquals(120, daily.personalBest)
        assertEquals(listOf(true, true, true, true, false), daily.checkpoints.map { it.achieved })
        assertEquals(200, daily.nextThreshold)
        assertEquals(0.6f, daily.progressToNext, 0.0001f)
        assertEquals("double century", daily.nextTitle)
        val daily100 = summary.unlocks.first { it.key == "daily_reps:100" }
        assertEquals(day2, daily100.date)
        assertTrue(daily100.major)

        val lifetime = progressive(summary, "lifetime_reps")
        assertEquals(150, lifetime.currentValue)
        assertEquals(150, lifetime.personalBest)
        assertEquals(listOf(true, false, false, false, false), lifetime.checkpoints.map { it.achieved })
        assertEquals(500, lifetime.nextThreshold)
        assertEquals(0.3f, lifetime.progressToNext, 0.0001f)
        assertEquals(day2, summary.unlocks.first { it.key == "lifetime_reps:100" }.date)
        assertFalse(summary.unlocks.any { it.key == "lifetime_reps:500" })
    }

    @Test
    fun repeatableRecordsAndComebackCounts() {
        val day1 = LocalDate.of(2026, 1, 1)
        val day2 = LocalDate.of(2026, 1, 10) // 8 days off: back at it
        val day3 = LocalDate.of(2026, 2, 15) // 35 days off: back at it + comeback
        val workouts = listOf(
            workout("a", day1, reps = 10),
            workout("b", day1, reps = 5),
            workout("c", day2, reps = 12),
            workout("d", day3, reps = 20, hour = 10),
            workout("e", day3, reps = 1, hour = 11),
        )
        val summary = AchievementCalculator.compute(
            workouts = workouts,
            trackingSince = day1,
            today = today,
            zoneId = ZoneOffset.UTC,
        )
        val pb = badge(summary, "personal_best")
        assertTrue(pb.repeatable)
        assertEquals(3, pb.count) // 10, 12, 20
        assertEquals(listOf(day1, day2, day3), pb.unlockDates)
        val bestDay = badge(summary, "best_day")
        assertEquals(2, bestDay.count) // day1 total 15, day3 total 21
        assertEquals(listOf(day1, day3), bestDay.unlockDates)
        val backAtIt = badge(summary, "back_at_it")
        assertEquals(2, backAtIt.count) // day2 and day3 (after 30+ days also qualifies)
        val comeback = badge(summary, "comeback")
        assertEquals(1, comeback.count)
        assertEquals(day3, comeback.firstDate)
        assertEquals(2, badge(summary, "double_day").count)
        assertEquals(day1, badge(summary, "double_day").firstDate)
        assertTrue(badge(summary, "triple_session").unlocked.not())
    }

    @Test
    fun setQualityHiddenFlagsAndCounts() {
        val day1 = today.minusDays(3)
        val day2 = today.minusDays(2)
        val day3 = today.minusDays(1)
        val workouts = listOf(
            workout("split", day1, reps = 16, sets = listOf(8, 8), durationMs = 360_000L),
            workout("climb", day2, reps = 22, sets = listOf(5, 7, 10)),
            workout("twenty", day3, reps = 30, sets = listOf(5, 5, 20)),
        )
        val summary = AchievementCalculator.compute(
            workouts = workouts,
            trackingSince = day1,
            today = today,
            zoneId = ZoneOffset.UTC,
        )
        assertTrue(badge(summary, "even_split").hidden)
        assertTrue(badge(summary, "climbing").hidden)
        assertFalse(badge(summary, "strong_finish").hidden)
        assertEquals(day1, badge(summary, "even_split").firstDate)
        assertEquals(day2, badge(summary, "climbing").firstDate)
        assertEquals(day2, badge(summary, "strong_finish").firstDate)
        assertEquals(day3, badge(summary, "strong_finish").latestDate)
        assertEquals(2, badge(summary, "strong_finish").count)
        assertEquals(2, badge(summary, "three_rounds").count)
        assertEquals(day2, badge(summary, "set_of_ten").firstDate)
        assertEquals(day3, badge(summary, "set_of_twenty").firstDate)
        assertEquals(1, badge(summary, "long_haul").count)
    }

    @Test
    fun timeCalendarAndWeekendHiddenAchievements() {
        val leap = LocalDate.of(2024, 2, 29)
        val newYear = LocalDate.of(2026, 1, 1)
        val duskDate = LocalDate.of(2026, 6, 10)
        val sat = LocalDate.of(2026, 12, 19)
        val sun = today
        val tracking = LocalDate.of(2025, 12, 20)
        val workouts = listOf(
            workout("leap", leap, 10, hour = 6, minute = 30),
            workout("ny", newYear, 10, hour = 23),
            workout("dawn", duskDate, 5, hour = 7, minute = 30),
            workout("dusk", duskDate, 5, hour = 20, minute = 30),
            workout("sat", sat, 10),
            workout("sun", sun, 10),
            workout("anniv", sun, 5, hour = 9),
        )
        val summary = AchievementCalculator.compute(
            workouts = workouts,
            trackingSince = tracking,
            today = today,
            weekStart = WeekStart.SUNDAY,
            zoneId = ZoneOffset.UTC,
        )
        assertEquals(leap, badge(summary, "leap_day").firstDate)
        assertTrue(badge(summary, "leap_day").hidden)
        assertEquals(leap, badge(summary, "early_bird").firstDate)
        assertTrue(badge(summary, "night_owl").hidden)
        assertEquals(newYear, badge(summary, "night_owl").firstDate)
        assertEquals(newYear, badge(summary, "fresh_start").firstDate)
        assertEquals(duskDate, badge(summary, "dawn_and_dusk").firstDate)
        assertTrue(badge(summary, "weekend_double").hidden)
        assertEquals(sun, badge(summary, "weekend_double").firstDate)
        assertTrue(badge(summary, "anniversary").hidden)
        assertEquals(sun, badge(summary, "anniversary").firstDate)
        assertEquals(2, badge(summary, "double_day").count) // sat? no; sun has 2 workouts, dusk date has 2
    }

    @Test
    fun weekMonthAndSharedContributionBadges() {
        val start = LocalDate.of(2026, 11, 30) // Monday
        val week = (0 until 7).map { start.plusDays(it.toLong()) }
        val monthWorkouts = (1..20).map { day ->
            workout("m$day", LocalDate.of(2026, 12, day), 10)
        }
        val shared = (0 until 12).map { LocalDate.of(2026, 1, 1).plusDays(it.toLong()) }
        val summary = AchievementCalculator.compute(
            workouts = week.map { workout("w$it", it, 5) } + monthWorkouts,
            trackingSince = start,
            today = today,
            weekStart = WeekStart.MONDAY,
            zoneId = ZoneOffset.UTC,
            sharedWorkoutDates = shared,
        )
        // Dec 1-20 fills the Monday weeks Nov 30-Dec 6, Dec 7-13 and Dec 14-20.
        assertEquals(3, badge(summary, "full_week").count)
        assertEquals(3, badge(summary, "five_day_week").count)
        assertEquals(week[4], badge(summary, "five_day_week").firstDate)
        assertEquals(week[6], badge(summary, "full_week").firstDate)
        assertEquals(1, badge(summary, "month_of_movement").count)
        assertEquals(LocalDate.of(2026, 12, 20), badge(summary, "month_of_movement").firstDate)
        assertTrue(badge(summary, "world_push").unlocked)
        assertEquals(shared.first(), badge(summary, "world_push").firstDate)
        assertEquals(1, badge(summary, "regular_contributor").count)
        assertEquals(shared[9], badge(summary, "regular_contributor").firstDate)
    }

    @Test
    fun unseenFilteringAndProfileDefaults() {
        val workouts = listOf(
            workout("a", today.minusDays(2), 10),
            workout("b", today.minusDays(1), 20),
        )
        val summary = AchievementCalculator.compute(
            workouts = workouts,
            trackingSince = today.minusDays(2),
            today = today,
            zoneId = ZoneOffset.UTC,
        )
        val allKeys = summary.unlocks.map { it.key }.toSet()
        assertTrue(AchievementCalculator.newUnlocks(summary, allKeys).isEmpty())
        val fresh = AchievementCalculator.newUnlocks(summary, emptySet())
        assertTrue(fresh.isNotEmpty())
        assertTrue(fresh.any { it.key == "lifetime_reps:100" || it.key == "daily_reps:10" })

        val random = Random(1)
        assertEquals("Sam", ProfileDefaults.resolveName(" Sam ", random))
        assertTrue(ProfileDefaults.resolveName("", Random(0)) in ProfileDefaults.names)
        assertTrue(ProfileDefaults.names.none { it == "Chad" || it == "Native Pusher" })
        assertTrue(ProfileDefaults.isLegacyGeneratedName("Native Pusher"))
        assertFalse(ProfileDefaults.isLegacyGeneratedName("Alex"))
        assertEquals(ProfileDefaults.MAX_NAME_LENGTH, ProfileDefaults.resolveName("x".repeat(50), random).length)
        val badges = summary.heatmapBadges()
        assertTrue(badges.isNotEmpty())
        assertTrue(badges.none { it.label == "day one" })
        assertEquals(badges.map { it.date }.distinct().size, badges.size)
        assertTrue(badges.any { it.date == today.minusDays(2) })
        assertTrue(badges.any { it.date == today.minusDays(1) })
        assertTrue(badges.all { it.description.isNotBlank() })
    }

    @Test
    fun earnedEntriesSortBeforeLockedAndCarryAssociatedSessions() {
        val day1 = today.minusDays(4)
        val day2 = today.minusDays(2)
        val day3 = today.minusDays(1)
        val workouts = listOf(
            workout("a", day1, reps = 10, sets = listOf(10)),
            workout("b", day2, reps = 12, sets = listOf(12)),
            workout("c", day3, reps = 120, sets = listOf(120)),
            workout("d", day3, reps = 3, sets = listOf(3)),
        )
        val summary = AchievementCalculator.compute(
            workouts = workouts,
            trackingSince = day1,
            today = today,
            zoneId = ZoneOffset.UTC,
        )

        val unlocked = summary.entries.map { it.unlocked }
        // Once a locked entry appears, no earned entry may follow it.
        assertTrue(unlocked.dropWhile { it }.none { it })
        assertTrue(summary.entries.first().unlocked)
        assertTrue(summary.entries.any { !it.unlocked })

        // Single-time badge points at the exact session.
        val firstRep = badge(summary, "first_rep")
        assertEquals(listOf("a"), firstRep.sessions.map { it.workoutId })
        assertEquals(day1, firstRep.sessions.single().date)

        // Repeatable badge keeps every producing session in newest-first order.
        val personalBest = badge(summary, "personal_best")
        assertEquals(listOf("c", "b", "a"), personalBest.sessions.map { it.workoutId })
        assertEquals(day3, personalBest.sessions.first().date)
        assertEquals(3, personalBest.count)

        // Double-day occurrence carries both sessions from that date.
        val doubleDay = badge(summary, "double_day")
        assertEquals(listOf("d", "c"), doubleDay.sessions.map { it.workoutId })

        // Progressive streak keeps the session where the consecutive-day checkpoint landed.
        val streak = progressive(summary, "streak")
        assertEquals(listOf("d"), streak.sessions.map { it.workoutId })
        assertEquals(day3, streak.sessions.single().date)
        assertTrue("back-to-back" in streak.sessions.single().milestone)

        val daily = progressive(summary, "daily_reps")
        assertEquals(listOf("c", "a"), daily.sessions.map { it.workoutId })
        assertEquals(
            setOf("quarter century", "fifty club", "hundred club"),
            daily.sessions.first().milestone.split(" · ").toSet(),
        )
        assertEquals("double digits", daily.sessions.last().milestone)

        val lifetime = progressive(summary, "lifetime_reps")
        assertEquals(listOf("c"), lifetime.sessions.map { it.workoutId })
    }

    @Test
    fun sessionAchievementsListMilestonesAndBadgesForThatWorkout() {
        val day = today.minusDays(1)
        val solo = workout("solo", day, reps = 30, sets = listOf(10, 20))
        val summary = AchievementCalculator.compute(
            workouts = listOf(solo),
            trackingSince = day,
            today = today,
            weekStart = WeekStart.SUNDAY,
            zoneId = ZoneOffset.UTC,
        )
        val earned = summary.achievementsForSession("solo")
        val labels = earned.map { it.label }.toSet()
        assertTrue("day one" in labels)
        assertTrue("first rep" in labels)
        assertTrue("set of twenty" in labels)
        assertTrue("double digits" in labels)
        assertTrue("quarter century" in labels)
        assertTrue("personal best" in labels)
        assertEquals("25+ reps in one day", earned.first { it.label == "quarter century" }.description)
        assertTrue(earned.first { it.label == "set of twenty" }.major)
        assertTrue(summary.achievementsForSession("missing").isEmpty())

        val dayBadges = summary.heatmapBadgesOn(day)
        assertTrue(dayBadges.map { it.label }.containsAll(listOf("day one", "first rep", "set of twenty", "quarter century")))
        assertEquals("25+ reps in one day", dayBadges.first { it.label == "quarter century" }.description)
    }

    @Test
    fun dayOneAppearsOnceAndLinksToTheFirstSession() {
        val day1 = today.minusDays(3)
        val day2 = today.minusDays(2)
        val workouts = listOf(
            workout("a", day1, 10),
            workout("b", day1, 5),
            workout("c", day2, 10),
        )
        val summary = AchievementCalculator.compute(
            workouts = workouts,
            trackingSince = day1,
            today = today,
            weekStart = WeekStart.SUNDAY,
            zoneId = ZoneOffset.UTC,
        )
        assertEquals(1, summary.entries.count { it.id == "day_one" })
        assertEquals(1, summary.badges.count { it.id == "day_one" })
        assertEquals(1, summary.unlocks.count { it.achievementId == "day_one" })
        val dayOne = badge(summary, "day_one")
        assertEquals(listOf("a"), dayOne.sessions.map { it.workoutId })
        val heatmap = HeatmapCalculator.compute(
            workouts = workouts,
            today = today,
            weekStart = WeekStart.SUNDAY,
            trackingSince = day1,
            scrollableHistory = true,
            extraBadges = summary.heatmapBadges(),
        )
        assertEquals(1, heatmap.badges.count { it.label == "day one" })
    }

    @Test
    fun streakProgressiveSessionsListEachMilestoneDate() {
        val start = today.minusDays(6)
        val workouts = (0..6).map { offset ->
            workout("s$offset", start.plusDays(offset.toLong()), 5)
        }
        val summary = AchievementCalculator.compute(
            workouts = workouts,
            trackingSince = start,
            today = today,
            zoneId = ZoneOffset.UTC,
        )
        val streak = progressive(summary, "streak")
        assertEquals(listOf("s6", "s1"), streak.sessions.map { it.workoutId })
        assertEquals(start.plusDays(6), streak.sessions.first().date)
        assertTrue("seven straight" in streak.sessions.first().milestone)
        assertTrue("back-to-back" in streak.sessions.last().milestone)
    }
}
