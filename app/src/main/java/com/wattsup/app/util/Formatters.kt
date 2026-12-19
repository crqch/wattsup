package com.wattsup.app.util

import com.wattsup.app.domain.Workout
import java.text.DateFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Full grouped integer, e.g. 9727929 -> "9,727,929". */
fun formatCount(value: Number): String = String.format(Locale.US, "%,d", value.toLong())

/**
 * Compact-ish number for tight stat columns and day bars: full grouping below 100k, then
 * "124k" / "1.2m" above. Hero numbers always use [formatCount] instead.
 */
fun formatCompactCount(value: Number): String {
    val n = value.toLong()
    return when {
        n >= 1_000_000 -> trimZero(String.format(Locale.US, "%.1f", n / 1_000_000.0)) + "m"
        n >= 10_000 -> trimZero(String.format(Locale.US, "%.1f", n / 1_000.0)) + "k"
        else -> formatCount(n)
    }
}

private fun trimZero(text: String): String = if (text.endsWith(".0")) text.dropLast(2) else text

/** Active workout clock in "m:ss" (or "h:mm:ss" past an hour), e.g. 92000 -> "1:32". */
fun formatDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

/** Timer chip clock in "mm:ss", rolling over to "h:mm:ss" past an hour. */
fun formatTimer(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/** Rest countdown rounded up so "0:01" is never shown with time left on the clock. */
fun formatCountdown(ms: Long): String {
    val totalSeconds = ceil(ms.coerceAtLeast(0L) / 1000.0).toLong()
    return String.format(Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}

/** Compact duration for history pills, e.g. 92000 -> "1m 32s", 38000 -> "38s". */
fun formatShortDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return when {
        hours > 0 -> if (minutes > 0) "${hours}h ${minutes}m" else "${hours}h"
        minutes > 0 -> if (seconds > 0) "${minutes}m ${seconds}s" else "${minutes}m"
        else -> "${seconds}s"
    }
}

/** Seconds per rep to two decimals, e.g. 720 -> "0.72s"; zero reps formats as "0.00s". */
fun formatAvgRep(ms: Long): String {
    if (ms <= 0L) return "0.00s"
    val seconds = ms / 1000.0
    return if (seconds >= 10.0) {
        String.format(Locale.US, "%.1fs", seconds)
    } else {
        String.format(Locale.US, "%.2fs", seconds)
    }
}

/** 24h-independent clock label for the reminder row, e.g. 420 -> "7:00 AM" (or "07:00"). */
fun formatClockTime(minutesOfDay: Int, is24Hour: Boolean): String {
    val normalized = ((minutesOfDay % 1440) + 1440) % 1440
    val hour = normalized / 60
    val minute = normalized % 60
    return if (is24Hour) {
        String.format(Locale.US, "%02d:%02d", hour, minute)
    } else {
        val suffix = if (hour < 12) "AM" else "PM"
        val h12 = when {
            hour % 12 == 0 -> 12
            else -> hour % 12
        }
        String.format(Locale.US, "%d:%02d %s", h12, minute, suffix)
    }
}

/** Single-letter weekday label (locale-aware, uppercase), e.g. "S", "M", "T". */
fun weekdayLetter(date: LocalDate, locale: Locale = Locale.US): String {
    val symbols = DateFormatSymbols.getInstance(locale)
    // DateFormatSymbols follows Calendar numbering: Sunday = 1, Monday = 2, … Saturday = 7.
    // java.time's DayOfWeek.value uses ISO numbering: Monday = 1, … Sunday = 7.
    val calendarIndex = (date.dayOfWeek.value % 7) + 1
    val short = symbols.shortWeekdays[calendarIndex]
    return short.take(1).uppercase(locale)
}

/** Group header for History, e.g. "TODAY", "YESTERDAY", "TUE · DEC 16", "DEC 16, 2025". */
fun formatHistoryGroupLabel(date: LocalDate, today: LocalDate, locale: Locale = Locale.US): String {
    val yesterday = today.minusDays(1)
    return when {
        date == today -> "TODAY"
        date == yesterday -> "YESTERDAY"
        date.year == today.year -> DateTimeFormatter.ofPattern("EEE · MMM d", locale)
            .format(date)
            .uppercase(locale)
        else -> DateTimeFormatter.ofPattern("MMM d, yyyy", locale)
            .format(date)
            .uppercase(locale)
    }
}

/** e.g. "TUE, DEC 16 · 4:17 PM" for the Summary header. */
fun formatCompactDateTime(epochMs: Long, locale: Locale = Locale.US, is24Hour: Boolean = false): String {
    val zone = ZoneId.systemDefault()
    val zoned = Instant.ofEpochMilli(epochMs).atZone(zone)
    val datePart = DateTimeFormatter.ofPattern("EEE, MMM d", locale).format(zoned).uppercase(locale)
    val timePart = if (is24Hour) {
        DateTimeFormatter.ofPattern("HH:mm", locale).format(zoned)
    } else {
        DateTimeFormatter.ofPattern("h:mm a", locale).format(zoned).uppercase(locale)
    }
    return "$datePart · $timePart"
}

/** e.g. "tuesday, dec 16 · 4:17 pm" for History detail. */
fun formatLongDateTime(epochMs: Long, locale: Locale = Locale.US, is24Hour: Boolean = false): String {
    val zone = ZoneId.systemDefault()
    val zoned = Instant.ofEpochMilli(epochMs).atZone(zone)
    val datePart = DateTimeFormatter.ofPattern("EEEE, MMM d", locale).format(zoned).lowercase(locale)
    val timePart = if (is24Hour) {
        DateTimeFormatter.ofPattern("HH:mm", locale).format(zoned)
    } else {
        DateTimeFormatter.ofPattern("h:mm a", locale).format(zoned).lowercase(locale)
    }
    return "$datePart · $timePart"
}

fun formatRelativeUpdate(lastUpdatedAt: Long?, nowMs: Long): String {
    if (lastUpdatedAt == null) return "NEVER"
    val seconds = ((nowMs - lastUpdatedAt).coerceAtLeast(0L) / 1000L)
    return when {
        seconds < 5 -> "JUST NOW"
        seconds < 60 -> "${seconds}S AGO"
        seconds < 3600 -> "${seconds / 60}M AGO"
        seconds < 86_400 -> "${seconds / 3600}H AGO"
        else -> "${seconds / 86_400}D AGO"
    }
}

/** Plain-text result used with the Android Sharesheet. */
fun shareWorkoutText(workout: Workout): String {
    val reps = workout.reps
    val pushUps = if (reps == 1) "push-up" else "push-ups"
    val setCount = workout.sets.size
    val sets = if (setCount == 1) "set" else "sets"
    return "I just knocked out $reps $pushUps in $setCount $sets, ${formatDuration(workout.durationMs)} active time. watts up."
}

fun formatPercent(part: Int, total: Int): Int {
    if (total <= 0) return 0
    return ((part.toDouble() / total.toDouble()) * 100.0).roundToInt()
}

fun formatTimeOfDay(minutesOfDay: Int): String {
    val normalized = ((minutesOfDay % 1440) + 1440) % 1440
    return String.format(Locale.US, "%02d:%02d", normalized / 60, normalized % 60)
}
