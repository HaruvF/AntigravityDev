package com.antigravity.ironlog.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

// A versioned immutable blueprint and dated plan, never a completed workout.
@Entity(tableName = "training_blocks")
data class BlockRecord(@PrimaryKey val id:String, val status:String, val payload:String)

@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val notes: String = "",
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long? = null,
    val durationSeconds: Long = 0,
    val sourceTemplateId: Long? = null,
    val restEndsAt: Long? = null,
    val restTotal: Int = 0,
    val restPaused: Int = 0,
    val restAnchor: Long? = null,
    val excludedMs: Long? = null,
    val exchangeId: String? = null
)

@Entity(
    tableName = "exercise_sets",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["workoutId"]), Index(value = ["exerciseName", "isCompleted"])]
)
data class ExerciseSetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val workoutId: Long,
    val exerciseName: String,
    val muscleGroup: String,
    val setNumber: Int,
    val reps: Int,
    val weightKg: Double,
    val durationSeconds: Int = 0,
    val rpe: Double? = null,
    val notes: String = "",
    val exerciseOrder: Int = 0,
    val isCompleted: Boolean = false,
    val completedAtEpochMs: Long? = null,
    val isPr: Boolean = false,
    val tags: Int = 0,
    val supersetGroupId: String? = null,
    val originalExercise: String? = null,
    val originalMuscle: String? = null,
    val prMask: Int = 0,
    val prDelta: Double = 0.0,
    // Original prescription, never inferred retroactively from a mutable template.
    val targetReps: Int? = null,
    // Null means a legacy row whose edit history is unknown. Never overwrite it.
    val manualTarget: Boolean? = false,
    val intent: String? = null,
    val blockTarget: String? = null
) {
    val prescription: Int? get() = targetReps?.takeIf { it > 0 } ?: reps.takeIf { it > 0 }
    val validAttempt: Boolean get() = reps > 0 || durationSeconds > 0 || tags and 32 != 0
    val missedTarget: Boolean get() = reps <= 0 || (targetReps != null && reps < targetReps)
    val isWarmup: Boolean get() = tags and 1 != 0
}

@Entity(tableName = "equipment")
data class Equipment(
    @PrimaryKey val id: Int = 1,
    val barKg: Double = 20.0,
    val plates: String = "25:4,20:8,15:2,10:4,5:4,2.5:2,1.25:2",
    val incrementKg: Double = 2.5,
    val formula: String = "Auto",
    val cycleLength: Int = 3,
    val female: Boolean = false,
    val equipped: Boolean = false
)

@Entity(tableName = "scheduled_workouts")
data class ScheduledWorkoutEntity(
    @PrimaryKey
    val dateIso: String, // "YYYY-MM-DD"
    val templateId: Long
)

@Entity(
    tableName = "exercise_catalog",
    indices = [Index(value = ["name"], unique = true)]
)
data class ExerciseCatalogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val muscleGroup: String,
    val primaryMuscle: String = "",
    val secondaryMuscles: String = "",
    val equipment: String = "bodyweight",
    val category: String = "strength",
    val metValue: Double = 5.0,
    val isCompound: Boolean = true,
    val instructions: String = "",
    val isCustom: Boolean = false
)

@Entity(tableName = "workout_templates")
data class WorkoutTemplateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val subtitle: String = "",
    val folderName: String = "",
    val isCustom: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "template_exercises",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutTemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["templateId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["templateId"])]
)
data class TemplateExerciseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val templateId: Long,
    val orderIndex: Int,
    val exerciseName: String,
    val muscleGroup: String,
    val defaultSets: Int = 3,
    val defaultReps: Int = 10,
    val defaultWeightKg: Double = 20.0,
    val setPlanSpec: String = "",
    val linkGroup: String? = null,
    val notes: String = ""
)

@Entity(tableName = "body_measurements")
data class BodyMeasurementEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val recordedAtEpochMs: Long = System.currentTimeMillis(),
    val weightKg: Double,
    val heightCm: Double,
    val waistCm: Double,
    val neckCm: Double,
    val hipCm: Double? = null,
    val age: Int = 28,
    val isFemale: Boolean = false,
    val estimatedBodyFatPct: Double,
    val leanBodyMassKg: Double
)

@Entity(tableName = "weight_logs")
data class WeightLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val recordedAtEpochMs: Long = System.currentTimeMillis(),
    val weightKg: Double,
    val note: String = ""
)

data class WorkoutWithSets(
    @Embedded val workout: WorkoutEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "workoutId"
    )
    val sets: List<ExerciseSetEntity>
) {
    val performedSetCount: Int
        get() = sets.count { it.isCompleted }

    // Working sets only, for volume, PRs and training analytics.
    val completedSets: List<ExerciseSetEntity>
        get() = sets.filter { it.isCompleted && !it.isWarmup }

    val totalVolumeKg: Double
        get() = completedSets.sumOf { it.weightKg * it.reps }

    val exerciseCount: Int
        get() = sets.map { it.exerciseName }.distinct().size
}

data class WorkoutTemplateWithExercises(
    @Embedded val template: WorkoutTemplateEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "templateId"
    )
    val exercises: List<TemplateExerciseEntity>
)
