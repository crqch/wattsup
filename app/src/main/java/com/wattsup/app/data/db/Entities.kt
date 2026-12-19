package com.wattsup.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.wattsup.app.domain.Workout

@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey val id: String,
    val startedAt: Long,
    val completedAt: Long,
    val localDate: String,
    val reps: Int,
    val setsCsv: String,
    val durationMs: Long,
    val restMs: Long,
)

/**
 * A finished workout waiting to be delivered to the global counter. Rows exist only while the
 * user has opted in; turning opt-in off or clearing local history removes them. The primary key is
 * the workout UUID, which is also the server's idempotency key.
 */
@Entity(tableName = "pending_contributions")
data class PendingContributionEntity(
    @PrimaryKey val workoutId: String,
    val reps: Int,
    val completedAt: Long,
)

fun WorkoutEntity.toDomain(): Workout = Workout(
    id = id,
    startedAt = startedAt,
    completedAt = completedAt,
    localDate = localDate,
    reps = reps,
    sets = setsCsv.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it > 0 },
    durationMs = durationMs,
    restMs = restMs,
)

fun Workout.toEntity(): WorkoutEntity = WorkoutEntity(
    id = id,
    startedAt = startedAt,
    completedAt = completedAt,
    localDate = localDate,
    reps = reps,
    setsCsv = sets.joinToString(","),
    durationMs = durationMs,
    restMs = restMs,
)
