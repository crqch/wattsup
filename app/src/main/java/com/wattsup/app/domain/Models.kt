package com.wattsup.app.domain

import java.time.LocalDate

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
    val cooldownMs: Long,
) {
    RELAXED("relaxed", "relaxed", 1.06f, 1.015f, 2, 380L),
    BALANCED("balanced", "balanced", 1.12f, 1.035f, 3, 450L),
    STRICT("strict", "strict", 1.20f, 1.06f, 4, 520L);

    companion object {
        fun from(value: String?): Sensitivity = entries.firstOrNull { it.storageValue == value } ?: BALANCED
    }
}

data class Settings(
    val onboarded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val sensitivity: Sensitivity = Sensitivity.BALANCED,
    val remindersEnabled: Boolean = false,
    val reminderMinutes: Int = 7 * 60,
    val globalOptIn: Boolean = false,
    val deviceId: String = "",
    val serverUrl: String = "",
    val sharedReps: Int = 0,
    val cachedGlobalTotal: Long? = null,
    val cachedGlobalToday: Long? = null,
    val cachedGlobalWorkoutsToday: Long? = null,
    val cachedGlobalAt: Long? = null,
)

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
    val elapsedMs: Long = 0L,
    val restRemainingMs: Long = 0L,
    val restMs: Long = 0L,
    val repPulse: Int = 0,
) {
    val totalReps: Int get() = completedSets.sum() + currentReps
    val bestSet: Int get() = (completedSets + currentReps).maxOrNull() ?: 0
    val canFinishSet: Boolean get() = currentReps > 0 && !paused && !resting
}

data class WorkoutSummary(
    val workout: Workout,
    val isPersonalBest: Boolean,
)

sealed interface Screen {
    data object Onboarding : Screen
    data object Home : Screen
    data object Workout : Screen
    data class Summary(val workoutId: String) : Screen
    data object History : Screen
    data class HistoryDetail(val workoutId: String) : Screen
    data object Settings : Screen
}
