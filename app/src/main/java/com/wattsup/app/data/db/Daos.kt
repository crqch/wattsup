package com.wattsup.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class WorkoutDao {
    @Query("SELECT * FROM workouts ORDER BY completedAt DESC")
    abstract fun observeAll(): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workouts ORDER BY completedAt DESC")
    abstract suspend fun getAll(): List<WorkoutEntity>

    @Query("SELECT * FROM workouts WHERE id = :id LIMIT 1")
    abstract suspend fun findById(id: String): WorkoutEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsert(workout: WorkoutEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertAll(workouts: List<WorkoutEntity>)

    @Query("DELETE FROM workouts WHERE id = :id")
    abstract suspend fun deleteById(id: String)

    @Query("DELETE FROM workouts")
    abstract suspend fun clear()

    /** Atomically replaces the entire local history (used by backup import). */
    @Transaction
    open suspend fun replaceAll(workouts: List<WorkoutEntity>) {
        clear()
        upsertAll(workouts)
    }
}

@Dao
interface StreakFreezeDao {
    @Query("SELECT * FROM streak_freezes ORDER BY startDate DESC, createdAt DESC")
    fun observeAll(): Flow<List<StreakFreezeEntity>>

    @Query("SELECT * FROM streak_freezes ORDER BY startDate DESC, createdAt DESC")
    suspend fun getAll(): List<StreakFreezeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: StreakFreezeEntity)

    @Query("DELETE FROM streak_freezes WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM streak_freezes")
    suspend fun clear()
}

@Dao
interface PendingContributionDao {
    @Query("SELECT * FROM pending_contributions ORDER BY completedAt ASC")
    suspend fun getAll(): List<PendingContributionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: PendingContributionEntity)

    @Query("DELETE FROM pending_contributions WHERE workoutId = :workoutId")
    suspend fun deleteByWorkoutId(workoutId: String)

    @Query("DELETE FROM pending_contributions")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM pending_contributions")
    suspend fun count(): Int
}
