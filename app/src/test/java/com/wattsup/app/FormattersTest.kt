package com.wattsup.app

import com.wattsup.app.domain.Workout
import com.wattsup.app.util.formatAvgRep
import com.wattsup.app.util.formatClockTime
import com.wattsup.app.util.formatCompactCount
import com.wattsup.app.util.formatCount
import com.wattsup.app.util.formatCountdown
import com.wattsup.app.util.formatDuration
import com.wattsup.app.util.formatHistoryGroupLabel
import com.wattsup.app.util.formatRelativeUpdate
import com.wattsup.app.util.formatShortDuration
import com.wattsup.app.util.formatTimer
import com.wattsup.app.util.shareWorkoutText
import com.wattsup.app.util.weekdayLetter
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    @Test
    fun countsUseGroupingAndCompactNotationWhereAsked() {
        assertEquals("0", formatCount(0))
        assertEquals("506", formatCount(506))
        assertEquals("1,240", formatCount(1240))
        assertEquals("9,727,929", formatCount(9_727_929))
        assertEquals("9,999", formatCompactCount(9_999))
        assertEquals("12.4k", formatCompactCount(12_400))
        assertEquals("100k", formatCompactCount(99_999))
        assertEquals("124k", formatCompactCount(124_000))
        assertEquals("1.2m", formatCompactCount(1_240_000))
        assertEquals("2m", formatCompactCount(2_000_000))
    }

    @Test
    fun durationsCoverSecondsMinutesHoursAndRollovers() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:06", formatDuration(6_380))
        assertEquals("1:32", formatDuration(92_000))
        assertEquals("59:59", formatDuration(3_599_000))
        assertEquals("1:00:00", formatDuration(3_600_000))
        assertEquals("1:02:03", formatDuration(3_723_000))

        assertEquals("00:00", formatTimer(0))
        assertEquals("00:42", formatTimer(42_000))
        assertEquals("01:32", formatTimer(92_000))
        assertEquals("1:02:03", formatTimer(3_723_000))

        assertEquals("0:00", formatCountdown(0))
        assertEquals("0:28", formatCountdown(27_200))
        assertEquals("0:29", formatCountdown(28_001))
        assertEquals("0:30", formatCountdown(30_000))
        assertEquals("1:00", formatCountdown(59_999))
    }

    @Test
    fun shortDurationsAndAverageRepFormats() {
        assertEquals("38s", formatShortDuration(38_000))
        assertEquals("1m", formatShortDuration(60_000))
        assertEquals("1m 32s", formatShortDuration(92_000))
        assertEquals("1h", formatShortDuration(3_600_000))
        assertEquals("1h 2m", formatShortDuration(3_725_000))

        assertEquals("0.00s", formatAvgRep(0))
        assertEquals("0.38s", formatAvgRep(380))
        assertEquals("0.72s", formatAvgRep(720))
        assertEquals("9.99s", formatAvgRep(9_990))
        assertEquals("10.0s", formatAvgRep(10_000))
        assertEquals("12.3s", formatAvgRep(12_340))
    }

    @Test
    fun clockTimeRespectsTwelveAndTwentyFourHourPreferences() {
        assertEquals("7:00 AM", formatClockTime(7 * 60, is24Hour = false))
        assertEquals("12:00 AM", formatClockTime(0, is24Hour = false))
        assertEquals("12:00 PM", formatClockTime(12 * 60, is24Hour = false))
        assertEquals("11:59 PM", formatClockTime(23 * 60 + 59, is24Hour = false))
        assertEquals("7:00 AM", formatClockTime(24 * 60 + 420, is24Hour = false))
        assertEquals("07:00", formatClockTime(7 * 60, is24Hour = true))
        assertEquals("00:00", formatClockTime(0, is24Hour = true))
        assertEquals("23:59", formatClockTime(23 * 60 + 59, is24Hour = true))
    }

    @Test
    fun weekdayLettersAndHistoryLabelsAreLocaleAware() {
        val wednesday = LocalDate.of(2026, 12, 16)
        assertEquals("W", weekdayLetter(wednesday, Locale.US))
        assertEquals("F", weekdayLetter(LocalDate.of(2026, 12, 18), Locale.US))

        val today = LocalDate.of(2026, 12, 18)
        assertEquals("TODAY", formatHistoryGroupLabel(today, today, Locale.US))
        assertEquals("YESTERDAY", formatHistoryGroupLabel(today.minusDays(1), today, Locale.US))
        assertEquals("WED · DEC 16", formatHistoryGroupLabel(wednesday, today, Locale.US))
        assertEquals("DEC 31, 2025", formatHistoryGroupLabel(LocalDate.of(2025, 12, 31), LocalDate.of(2026, 1, 2), Locale.US))
    }

    @Test
    fun relativeUpdateLabelsCoverAllBuckets() {
        val now = 1_000_000_000_000L
        assertEquals("NEVER", formatRelativeUpdate(null, now))
        assertEquals("JUST NOW", formatRelativeUpdate(now - 2_000, now))
        assertEquals("42S AGO", formatRelativeUpdate(now - 42_000, now))
        assertEquals("5M AGO", formatRelativeUpdate(now - 5 * 60_000, now))
        assertEquals("2H AGO", formatRelativeUpdate(now - 2 * 3_600_000, now))
        assertEquals("2D AGO", formatRelativeUpdate(now - 2 * 86_400_000, now))
    }

    @Test
    fun shareTextIsSingularAwareAndConcise() {
        val many = Workout(
            id = "a",
            startedAt = 0,
            completedAt = 92_000,
            localDate = "2026-12-18",
            reps = 28,
            sets = listOf(10, 8, 10),
            durationMs = 92_000,
            restMs = 0,
        )
        assertEquals(
            "I just knocked out 28 push-ups in 3 sets, 1:32 active time. watts up.",
            shareWorkoutText(many),
        )
        val single = many.copy(reps = 1, sets = listOf(1), durationMs = 38_000)
        assertEquals(
            "I just knocked out 1 push-up in 1 set, 0:38 active time. watts up.",
            shareWorkoutText(single),
        )
    }
}
