package com.antigravity.ironlog.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WorkoutEntity::class,
        ExerciseSetEntity::class,
        ExerciseCatalogEntity::class,
        WorkoutTemplateEntity::class,
        TemplateExerciseEntity::class,
        BodyMeasurementEntity::class,
        WeightLogEntity::class,
        ScheduledWorkoutEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class IronLogDatabase : RoomDatabase() {
    abstract fun workoutDao(): WorkoutDao

    companion object {
        @Volatile
        private var INSTANCE: IronLogDatabase? = null

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE workout_templates ADD COLUMN folderName TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE exercise_sets ADD COLUMN notes TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE exercise_sets ADD COLUMN exerciseOrder INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE workouts ADD COLUMN sourceTemplateId INTEGER DEFAULT NULL"
                )
                db.execSQL(
                    "ALTER TABLE exercise_sets ADD COLUMN isPr INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `scheduled_workouts` (`dateIso` TEXT NOT NULL, `templateId` INTEGER NOT NULL, PRIMARY KEY(`dateIso`))"
                )
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE template_exercises ADD COLUMN setPlanSpec TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        fun getInstance(context: Context): IronLogDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    IronLogDatabase::class.java,
                    "ironlog.db"
                )
                    .addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
