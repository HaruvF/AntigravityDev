package com.antigravity.ironlog.data.backup

import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.WeightUnit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Serializable
data class BackupPayload(
    val version: Int = 1,
    val exportedAtEpochMs: Long,
    val workouts: List<BackupWorkout>
)

@Serializable
data class BackupWorkout(
    val name: String,
    val notes: String = "",
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long? = null,
    val durationSeconds: Long = 0,
    val sets: List<BackupSet>
)

@Serializable
data class BackupSet(
    val exerciseName: String,
    val muscleGroup: String,
    val setNumber: Int,
    val reps: Int,
    val weightKg: Double,
    val isCompleted: Boolean,
    val completedAtEpochMs: Long? = null
)

object BackupManager {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun exportToJson(
        workouts: List<WorkoutWithSets>,
        nowEpochMs: Long = System.currentTimeMillis()
    ): String {
        val payload = BackupPayload(
            version = 1,
            exportedAtEpochMs = nowEpochMs,
            workouts = workouts.map { w ->
                BackupWorkout(
                    name = w.workout.name,
                    notes = w.workout.notes,
                    startedAtEpochMs = w.workout.startedAtEpochMs,
                    finishedAtEpochMs = w.workout.finishedAtEpochMs,
                    durationSeconds = w.workout.durationSeconds,
                    sets = w.sets.sortedBy { it.setNumber }.map { s ->
                        BackupSet(
                            exerciseName = s.exerciseName,
                            muscleGroup = s.muscleGroup,
                            setNumber = s.setNumber,
                            reps = s.reps,
                            weightKg = s.weightKg,
                            isCompleted = s.isCompleted,
                            completedAtEpochMs = s.completedAtEpochMs
                        )
                    }
                )
            }
        )
        return json.encodeToString(payload)
    }

    fun importFromJson(rawJson: String): Result<List<WorkoutWithSets>> = runCatching {
        val payload = json.decodeFromString<BackupPayload>(rawJson)
        require(payload.version >= 1) { "Unsupported backup version: ${payload.version}" }
        payload.workouts.map { bw ->
            val workoutEntity = WorkoutEntity(
                name = bw.name.ifBlank { "Workout" },
                notes = bw.notes,
                startedAtEpochMs = bw.startedAtEpochMs,
                finishedAtEpochMs = bw.finishedAtEpochMs,
                durationSeconds = bw.durationSeconds
            )
            val setEntities = bw.sets.map { bs ->
                ExerciseSetEntity(
                    workoutId = 0,
                    exerciseName = bs.exerciseName,
                    muscleGroup = bs.muscleGroup,
                    setNumber = bs.setNumber,
                    reps = bs.reps.coerceAtLeast(0),
                    weightKg = bs.weightKg.coerceAtLeast(0.0),
                    isCompleted = bs.isCompleted,
                    completedAtEpochMs = bs.completedAtEpochMs
                )
            }
            WorkoutWithSets(workout = workoutEntity, sets = setEntities)
        }
    }

    fun exportToCsv(
        workouts: List<WorkoutWithSets>,
        weightUnit: WeightUnit = WeightUnit.KG,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("workout_name,date,duration_min,exercise,muscle_group,set_number,reps,weight,unit,completed,rpe,tags,superset,notes,target_reps,session_id,start_ms,end_ms,seconds")
        for (item in workouts.sortedByDescending { it.workout.startedAtEpochMs }) {
            val formattedDate = dateFormatter.format(
                Instant.ofEpochMilli(item.workout.startedAtEpochMs).atZone(zoneId)
            )
            val durationMin = (item.workout.durationSeconds / 60.0 * 10.0).roundToInt() / 10.0
            val sets = item.sets.sortedWith(compareBy<ExerciseSetEntity> { it.exerciseName }.thenBy { it.setNumber })
            if (sets.isEmpty()) {
                sb.appendLine(
                    listOf(
                        escapeCsv(item.workout.name),
                        escapeCsv(formattedDate),
                        durationMin.toString(),
                        "",
                        "",
                        "",
                        "",
                        "",
                        weightUnit.symbol,
                        "", "", "", "", ""
                    ).joinToString(",")
                )
            } else {
                for (set in sets) {
                    val convertedWeight = (weightUnit.fromKg(set.weightKg) * 10.0).roundToInt() / 10.0
                    sb.appendLine(
                        listOf(
                            escapeCsv(item.workout.name),
                            escapeCsv(formattedDate),
                            durationMin.toString(),
                            escapeCsv(set.exerciseName),
                            escapeCsv(set.muscleGroup),
                            set.setNumber.toString(),
                            set.reps.toString(),
                            convertedWeight.toString(),
                            weightUnit.symbol,
                            set.isCompleted.toString(),
                            set.rpe?.toString().orEmpty(), set.tags.toString(),
                            escapeCsv(set.supersetGroupId.orEmpty()), escapeCsv(set.notes), set.targetReps?.toString().orEmpty(),
                            item.workout.exchangeId?.let(::escapeCsv) ?: "android-${item.workout.id}-${item.workout.startedAtEpochMs}",item.workout.startedAtEpochMs.toString(),
                            item.workout.finishedAtEpochMs?.toString().orEmpty(),set.durationSeconds.toString()
                        ).joinToString(",")
                    )
                }
            }
        }
        return sb.toString()
    }

    internal fun escapeCsv(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
