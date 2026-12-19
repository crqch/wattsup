package com.wattsup.app.data

import com.wattsup.app.data.db.PendingContributionDao
import com.wattsup.app.data.db.PendingContributionEntity
import com.wattsup.app.data.db.WorkoutDao
import com.wattsup.app.data.db.toDomain
import com.wattsup.app.data.db.toEntity
import com.wattsup.app.domain.Workout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Single gateway to local workout storage and the outbound contribution queue. Repositories are
 * the only place that knows about both tables, which keeps the privacy rules easy to audit:
 *  - saving while opted in atomically queues exactly one contribution for the finished workout;
 *  - deleting a workout also removes its unsent queue row;
 *  - clearing history removes both workouts and all unsent queue rows.
 */
class WorkoutRepository(
    private val workoutDao: WorkoutDao,
    private val pendingDao: PendingContributionDao,
) {
    val workouts: Flow<List<Workout>> = workoutDao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun saveWorkout(workout: Workout, queueContribution: Boolean) {
        workoutDao.upsert(workout.toEntity())
        if (queueContribution && workout.reps > 0) {
            pendingDao.upsert(
                PendingContributionEntity(
                    workoutId = workout.id,
                    reps = workout.reps.coerceIn(1, MAX_REPS_PER_WORKOUT),
                    completedAt = workout.completedAt,
                ),
            )
        }
    }

    suspend fun deleteWorkout(workoutId: String) {
        workoutDao.deleteById(workoutId)
        pendingDao.deleteByWorkoutId(workoutId)
    }

    suspend fun clearHistory() {
        workoutDao.clear()
        pendingDao.clear()
    }

    /**
     * Replaces local history with imported workouts. Any unsent contribution rows from the old
     * history are cleared; imported workouts are never queued for the global counter.
     */
    suspend fun replaceAll(workouts: List<Workout>) {
        workoutDao.replaceAll(workouts.map { it.toEntity() })
        pendingDao.clear()
    }

    suspend fun findWorkout(workoutId: String): Workout? = workoutDao.findById(workoutId)?.toDomain()

    suspend fun pendingContributions(): List<PendingContributionEntity> = pendingDao.getAll()

    suspend fun pendingCount(): Int = pendingDao.count()

    suspend fun removePendingContribution(workoutId: String) = pendingDao.deleteByWorkoutId(workoutId)

    suspend fun clearPendingContributions() = pendingDao.clear()

    companion object {
        const val MAX_REPS_PER_WORKOUT = 2000
    }
}
