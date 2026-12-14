package com.antigravity.ironlog.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WorkoutEntity::class,
        ExerciseSetEntity::class,
        ExerciseCatalogEntity::class,
        WorkoutTemplateEntity::class,
        TemplateExerciseEntity::class,
        BodyMeasurementEntity::class,
        WeightLogEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class IronLogDatabase : RoomDatabase() {
    abstract fun workoutDao(): WorkoutDao

    companion object {
        @Volatile
        private var INSTANCE: IronLogDatabase? = null

        fun getInstance(context: Context): IronLogDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    IronLogDatabase::class.java,
                    "ironlog.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
