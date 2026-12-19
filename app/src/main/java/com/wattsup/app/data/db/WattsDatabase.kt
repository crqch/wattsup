package com.wattsup.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [WorkoutEntity::class, PendingContributionEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class WattsDatabase : RoomDatabase() {
    abstract fun workoutDao(): WorkoutDao
    abstract fun pendingDao(): PendingContributionDao
}
