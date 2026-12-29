package com.antigravity.ironlog.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BlockRecord::class, Equipment::class,
        WorkoutEntity::class,
        ExerciseSetEntity::class,
        ExerciseCatalogEntity::class,
        WorkoutTemplateEntity::class,
        TemplateExerciseEntity::class,
        BodyMeasurementEntity::class,
        WeightLogEntity::class,
        ScheduledWorkoutEntity::class
    ],
    version = 16,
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

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE template_exercises ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercise_sets ADD COLUMN tags INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE exercise_sets ADD COLUMN supersetGroupId TEXT")
                db.execSQL("ALTER TABLE exercise_sets ADD COLUMN originalExercise TEXT")
                db.execSQL("ALTER TABLE exercise_sets ADD COLUMN originalMuscle TEXT")
                db.execSQL("ALTER TABLE workouts ADD COLUMN restEndsAt INTEGER")
                db.execSQL("ALTER TABLE workouts ADD COLUMN restTotal INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workouts ADD COLUMN restPaused INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workouts ADD COLUMN restAnchor INTEGER")
                db.execSQL("""CREATE TABLE IF NOT EXISTS equipment (
                    id INTEGER NOT NULL PRIMARY KEY, barKg REAL NOT NULL, plates TEXT NOT NULL,
                    incrementKg REAL NOT NULL, formula TEXT NOT NULL, cycleLength INTEGER NOT NULL,
                    female INTEGER NOT NULL, equipped INTEGER NOT NULL)""")
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercise_sets ADD COLUMN prMask INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE exercise_sets ADD COLUMN prDelta REAL NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_exercise_sets_exerciseName_isCompleted ON exercise_sets(exerciseName,isCompleted)")
            }
        }

        internal val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercise_sets ADD COLUMN targetReps INTEGER")
            }
        }

        internal val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercise_sets ADD COLUMN manualTarget INTEGER")
            }
        }

        internal val additions = mapOf("workouts" to listOf("excludedMs","exchangeId"),
            "exercise_sets" to listOf("intent"), "template_exercises" to listOf("linkGroup"))
        internal val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                additions.forEach { (table, fields) -> fields.forEach { field ->
                    val type = if (field == "excludedMs") "INTEGER" else "TEXT"
                    db.execSQL("ALTER TABLE $table ADD COLUMN $field $type")
                } }
            }
        }

        internal val MIGRATION_15_16 = object : Migration(15,16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercise_sets ADD COLUMN blockTarget TEXT")
                db.execSQL("CREATE TABLE IF NOT EXISTS training_blocks (id TEXT NOT NULL PRIMARY KEY, status TEXT NOT NULL, payload TEXT NOT NULL)")
            }
        }

        fun getInstance(context: Context): IronLogDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    IronLogDatabase::class.java,
                    "ironlog.db"
                )
                    .addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
