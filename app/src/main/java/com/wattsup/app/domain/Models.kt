package com.wattsup.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.WeekFields
import java.util.Locale

enum class ThemeMode(val storageValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun from(value: String?): ThemeMode = entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

/**
 * Sensitivity presets for the face-distance state machine. Ratios are relative to the calibrated
 * top-position baseline; see PLAN.md §4.3.
 */
enum class Sensitivity(
    val storageValue: String,
    val label: String,
    val downRatio: Float,
    val upRatio: Float,
    val confirmFrames: Int,
    val confirmMinMs: Long,
    val cooldownMs: Long,
) {
    RELAXED("relaxed", "relaxed", 1.06f, 1.015f, 2, 60L, 380L),
    BALANCED("balanced", "balanced", 1.12f, 1.035f, 2, 70L, 450L),
    STRICT("strict", "strict", 1.20f, 1.06f, 3, 100L, 520L);

    companion object {
        fun from(value: String?): Sensitivity = entries.firstOrNull { it.storageValue == value } ?: BALANCED
    }
}

/** User-selected first day of the week for the Home strip, History bars and calendar. */
enum class WeekStart(val storageValue: String, val label: String, val dayOfWeek: DayOfWeek) {
    SUNDAY("sunday", "sunday", DayOfWeek.SUNDAY),
    MONDAY("monday", "monday", DayOfWeek.MONDAY);

    companion object {
        fun from(value: String?): WeekStart =
            entries.firstOrNull { it.storageValue == value } ?: SUNDAY

        /** First-run default that matches the device locale (Sunday in en-US, Monday in en-GB). */
        fun forLocale(locale: Locale = Locale.getDefault()): WeekStart =
            if (WeekFields.of(locale).firstDayOfWeek == DayOfWeek.MONDAY) MONDAY else SUNDAY
    }
}

data class Settings(
    val onboarded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val sensitivity: Sensitivity = Sensitivity.BALANCED,
    val weekStart: WeekStart = WeekStart.SUNDAY,
    val hapticsEnabled: Boolean = true,
    val remindersEnabled: Boolean = false,
    val reminderMinutes: Int = 7 * 60,
    val globalOptIn: Boolean = false,
    val deviceId: String = "",
    val serverUrl: String = "",
    val sharedReps: Int = 0,
    /** ISO local date when tracking began. Calendar months/days before this are hidden. */
    val trackingSince: String = "",
    val cachedGlobalTotal: Long? = null,
    val cachedGlobalToday: Long? = null,
    val cachedGlobalWorkoutsToday: Long? = null,
    val cachedGlobalAt: Long? = null,
    /** Temporary detector review overlay (BuildConfig.DETECTOR_REVIEW). */
    val reviewOverlayEnabled: Boolean = false,
    /** Temporary telemetry recording for workout detector sessions. */
    val telemetryRecordingEnabled: Boolean = false,
    val profileName: String = "",
    /** Internal filename for a user-picked profile picture; blank means monogram fallback. */
    val profilePhoto: String = "",
    /** Local dates of workouts whose contributions were accepted by the global counter. */
    val sharedWorkoutDates: List<LocalDate> = emptyList(),
    /** Unlock keys already shown/celebrated so historical badges are not replayed. */
    val achievementSeenKeys: Set<String> = emptySet(),
)

/** A user-chosen no-workout day range that preserves streak continuity. */
data class StreakFreeze(
    val id: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val reason: String = "",
    val createdAt: Long = 0L,
) {
    val days: Int get() = if (endDate.isBefore(startDate)) 0 else (endDate.toEpochDay() - startDate.toEpochDay() + 1).toInt()
}

data class Workout(
    val id: String,
    val startedAt: Long,
    val completedAt: Long,
    val localDate: String,
    val reps: Int,
    val sets: List<Int>,
    val durationMs: Long,
    val restMs: Long,
) {
    val avgRepMs: Long get() = if (reps > 0) durationMs / reps else 0L
    val bestSet: Int get() = sets.maxOrNull() ?: 0
}

enum class GoogleDriveAction { BACKUP, RESTORE }

/** Display details for the restore-from-Drive confirmation dialog. */
data class GoogleDriveRestorePreview(
    val modifiedAtMs: Long?,
    val workoutCount: Int,
    val totalReps: Int,
    val trackingSince: LocalDate,
)

data class GoogleDriveState(
    /** Non-null while authorizing or talking to Google Drive. */
    val busy: GoogleDriveAction? = null,
    /** Non-null while waiting for the user to confirm replacing local history. */
    val restorePreview: GoogleDriveRestorePreview? = null,
)

data class DayMark(
    val date: LocalDate,
    val letter: String,
    val reps: Int,
    val isToday: Boolean,
    val isFuture: Boolean,
    val isDone: Boolean,
)

data class DayBar(
    val date: LocalDate,
    val letter: String,
    val reps: Int,
    val isToday: Boolean,
)

data class WorkoutGroup(
    val date: LocalDate,
    val label: String,
    val workouts: List<Workout>,
)

data class DashboardData(
    val todayReps: Int = 0,
    val weekReps: Int = 0,
    val monthReps: Int = 0,
    val allTimeReps: Int = 0,
    val streak: Int = 0,
    val weekDays: List<DayMark> = emptyList(),
    val last7Days: List<DayBar> = emptyList(),
    val groups: List<WorkoutGroup> = emptyList(),
    val workouts: List<Workout> = emptyList(),
    val activeDays: Int = 0,
)

enum class ConnectionState { CONNECTING, LIVE, OFFLINE }

data class GlobalSnapshot(
    val total: Long,
    val today: Long,
    val workoutsToday: Long,
    val updatedAt: Long,
)

data class GlobalUiState(
    val connection: ConnectionState = ConnectionState.CONNECTING,
    val snapshot: GlobalSnapshot? = null,
    val lastUpdatedAt: Long? = null,
)

data class ActiveWorkout(
    val id: String,
    val startedAt: Long,
    val setNumber: Int = 1,
    val currentReps: Int = 0,
    val completedSets: List<Int> = emptyList(),
    val paused: Boolean = false,
    val resting: Boolean = false,
    /** True during the get-ready countdown before the first rep can be counted. */
    val preparing: Boolean = false,
    val prepareRemainingMs: Long = 0L,
    val elapsedMs: Long = 0L,
    val restRemainingMs: Long = 0L,
    val restMs: Long = 0L,
    val repPulse: Int = 0,
) {
    val totalReps: Int get() = completedSets.sum() + currentReps
    val bestSet: Int get() = (completedSets + currentReps).maxOrNull() ?: 0
    val canFinishSet: Boolean get() = currentReps > 0 && !paused && !resting && !preparing
}

data class CalendarDay(
    val date: LocalDate,
    val dayOfMonth: Int,
    val reps: Int,
    val isToday: Boolean,
    val isFuture: Boolean,
    val isBeforeTracking: Boolean,
    val isStartDate: Boolean,
    val isActive: Boolean,
)

/** Seven cells per row. Null cells pad the first Monday/Sunday and the end of the month. */
data class CalendarWeek(val days: List<CalendarDay?>)

data class MonthCalendar(
    val month: YearMonth,
    val weeks: List<CalendarWeek>,
    val weekdayLetters: List<String>,
    val totalReps: Int,
    val activeDays: Int,
    val bestStreak: Int,
    val trackingSince: LocalDate,
    val today: LocalDate,
    val canGoOlder: Boolean,
    val canGoNewer: Boolean,
)

data class WorkoutSummary(
    val workout: Workout,
    val isPersonalBest: Boolean,
)

enum class ProfileTab(val label: String) {
    ACHIEVEMENTS("achievements"),
    HISTORY("history"),
    PROGRESS("progress"),
}

sealed interface Screen {
    data object Onboarding : Screen
    data object Home : Screen
    data object Workout : Screen
    data class Summary(val workoutId: String) : Screen
    data class History(val initialTab: ProfileTab = ProfileTab.ACHIEVEMENTS) : Screen
    data class HistoryDetail(val workoutId: String) : Screen
    data object Settings : Screen
}
