package com.diing.helper.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CourseEntity::class,
        PeriodTimeEntity::class,
        SemesterEntity::class,
        TodoEntity::class,
        WorkoutDayEntity::class,
        ExerciseEntity::class,
        WorkoutRecordEntity::class,
        WorkoutPlanEntity::class,
        WorkoutPlanExerciseEntity::class,
        MemoEntity::class,
        StarEntity::class,
        AlbumSectionEntity::class,
        PhotoEntity::class,
        FileSectionEntity::class,
        DocFileEntity::class,
        ConflictPrefEntity::class,
        PasswordEntryEntity::class,
        LoginMemoryEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun courseDao(): CourseDao
    abstract fun settingsDao(): SettingsDao
    abstract fun planDao(): PlanDao
    abstract fun materialDao(): MaterialDao
    abstract fun passwordDao(): PasswordDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workout_plan` (
                        `dateEpochDay` INTEGER NOT NULL,
                        `bodyParts` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`dateEpochDay`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workout_plan_exercise` (
                        `id` TEXT NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `sets` INTEGER NOT NULL,
                        `reps` INTEGER NOT NULL,
                        `weight` REAL NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_workout_plan_exercise_dateEpochDay` " +
                        "ON `workout_plan_exercise` (`dateEpochDay`)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `password_entry` (
                        `id` TEXT NOT NULL,
                        `siteName` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `domain` TEXT NOT NULL,
                        `account` TEXT NOT NULL,
                        `passwordCipher` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_password_entry_domain_account` " +
                        "ON `password_entry` (`domain`, `account`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `login_memory` (
                        `scene` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `siteName` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `domain` TEXT NOT NULL,
                        `account` TEXT NOT NULL,
                        `passwordEntryId` TEXT,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`scene`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "app.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .fallbackToDestructiveMigration()
                .build()
    }
}
