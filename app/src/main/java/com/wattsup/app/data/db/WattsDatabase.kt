package com.wattsup.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [WorkoutEntity::class, PendingContributionEntity::class, StreakFreezeEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class WattsDatabase : RoomDatabase() {
    abstract fun workoutDao(): WorkoutDao
    abstract fun pendingDao(): PendingContributionDao
    abstract fun streakFreezeDao(): StreakFreezeDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `streak_freezes` (" +
                        "`id` TEXT NOT NULL, `startDate` TEXT NOT NULL, `endDate` TEXT NOT NULL, " +
                        "`reason` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
            }
        }
    }
}
