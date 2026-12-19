package com.wattsup.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workouts ORDER BY completedAt DESC")
    fun observeAll(): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workouts WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): WorkoutEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(workout: WorkoutEntity)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM workouts")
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
