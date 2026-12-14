package com.antigravity.ironlog.data

import android.content.Context
import com.antigravity.ironlog.data.backup.BackupManager
import com.antigravity.ironlog.data.backup.CsvWorkoutImporter
import com.antigravity.ironlog.data.local.BodyMeasurementEntity
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.ExerciseDbLoader
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.TemplateExerciseEntity
import com.antigravity.ironlog.data.local.WeightLogEntity
import com.antigravity.ironlog.data.local.WorkoutDao
import com.antigravity.ironlog.data.local.WorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutTemplateEntity
import com.antigravity.ironlog.data.local.WorkoutTemplateWithExercises
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.TemplateExerciseDraft
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.util.BodyMetricsCalculator
import kotlinx.coroutines.flow.Flow
import java.time.ZonedDateTime
import java.util.Locale

class WorkoutRepository(
    private val context: Context,
    private val dao: WorkoutDao
) {

    val activeWorkout: Flow<WorkoutWithSets?> = dao.observeActiveWorkout()
    val completedWorkouts: Flow<List<WorkoutWithSets>> = dao.observeCompletedWorkouts()
    val exerciseCatalog: Flow<List<ExerciseCatalogEntity>> = dao.observeExerciseCatalog()
    val workoutTemplates: Flow<List<WorkoutTemplateWithExercises>> = dao.observeTemplates()
    val bodyMeasurements: Flow<List<BodyMeasurementEntity>> = dao.observeBodyMeasurements()
    val weightLogs: Flow<List<WeightLogEntity>> = dao.observeWeightLogs()

    suspend fun ensureSeeded() {
        if (dao.getCatalogCount() < 100) {
            val bundled = ExerciseDbLoader.loadBundledExercises(context)
            if (bundled.isNotEmpty()) {
                dao.insertCatalogExercises(bundled)
            }
        }
        dao.normalizeImportedEquipment()
        seedDefaultTemplatesIfMissing()
    }

    suspend fun syncExerciseDatabaseFromInternet(): Result<Int> {
        return ExerciseDbLoader.fetchOnlineExercises().map { fetched ->
            if (fetched.isNotEmpty()) {
                dao.insertCatalogExercises(fetched)
            }
            fetched.size
        }
    }

    suspend fun addCustomExercise(name: String, muscleGroup: MuscleGroup) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) {
            dao.upsertCatalogExercise(
                ExerciseCatalogEntity(
                    name = trimmed,
                    muscleGroup = muscleGroup.name,
                    equipment = "custom",
                    category = "strength",
                    metValue = BodyMetricsCalculator.inferExerciseMet(trimmed, muscleGroup),
                    isCompound = muscleGroup in setOf(MuscleGroup.LEGS, MuscleGroup.BACK, MuscleGroup.CHEST),
                    isCustom = true
                )
            )
        }
    }

    suspend fun createCustomTemplate(
        title: String,
        subtitle: String,
        exercises: List<TemplateExerciseDraft>,
        folderName: String = ""
    ): Long {
        val cleanTitle = title.trim().ifEmpty { "Custom Workout" }
        val cleanSub = subtitle.trim().ifEmpty {
            exercises.map { it.muscleGroup.displayName }.distinct().joinToString(" • ").ifEmpty { "Custom Routine" }
        }
        // Ensure any custom exercise names are also saved in the catalog
        exercises.forEach { ex ->
            addCustomExercise(ex.name, ex.muscleGroup)
        }
        return dao.createTemplateWithExercises(
            template = WorkoutTemplateEntity(
                title = cleanTitle,
                subtitle = cleanSub,
                folderName = folderName.trim(),
                isCustom = true
            ),
            exercises = exercises.mapIndexed { idx, ex ->
                TemplateExerciseEntity(
                    templateId = 0,
                    orderIndex = idx,
                    exerciseName = ex.name,
                    muscleGroup = ex.muscleGroup.name,
                    defaultSets = ex.defaultSets.coerceIn(1, 12),
                    defaultReps = ex.defaultReps.coerceIn(1, 100),
                    defaultWeightKg = ex.defaultWeightKg.coerceAtLeast(0.0)
                )
            }
        )
    }

    suspend fun moveTemplateToFolder(templateId: Long, folderName: String) {
        dao.updateTemplateFolder(templateId, folderName.trim())
    }

    suspend fun clearTemplateFolder(folderName: String) {
        dao.clearTemplateFolder(folderName.trim())
    }

    suspend fun startWorkoutFromDraft(
        title: String,
        exercises: List<TemplateExerciseDraft>
    ): Long {
        val now = System.currentTimeMillis()
        val workoutId = dao.insertWorkout(
            WorkoutEntity(
                name = title.trim().ifEmpty { "Coach Workout" },
                startedAtEpochMs = now
            )
        )
        val sets = buildList {
            exercises.forEach { ex ->
                for (setNum in 1..ex.defaultSets.coerceIn(1, 10)) {
                    add(
                        ExerciseSetEntity(
                            workoutId = workoutId,
                            exerciseName = ex.name,
                            muscleGroup = ex.muscleGroup.name,
                            setNumber = setNum,
                            reps = ex.defaultReps,
                            weightKg = ex.defaultWeightKg,
                            isCompleted = false
                        )
                    )
                }
            }
        }
        if (sets.isNotEmpty()) {
            dao.insertSets(sets)
        }
        return workoutId
    }

    suspend fun deleteTemplate(templateId: Long) {
        dao.deleteTemplateById(templateId)
    }

    suspend fun startEmptyWorkout(name: String = "Quick Session"): Long {
        return dao.insertWorkout(
            WorkoutEntity(
                name = name.trim().ifEmpty { "Quick Session" },
                startedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun startFromTemplate(template: WorkoutTemplateWithExercises): Long {
        val now = System.currentTimeMillis()
        val workoutId = dao.insertWorkout(
            WorkoutEntity(
                name = template.template.title,
                startedAtEpochMs = now
            )
        )
        val sets = buildList {
            template.exercises.sortedBy { it.orderIndex }.forEach { ex ->
                for (setNum in 1..ex.defaultSets) {
                    add(
                        ExerciseSetEntity(
                            workoutId = workoutId,
                            exerciseName = ex.exerciseName,
                            muscleGroup = ex.muscleGroup,
                            setNumber = setNum,
                            reps = ex.defaultReps,
                            weightKg = ex.defaultWeightKg,
                            isCompleted = false
                        )
                    )
                }
            }
        }
        if (sets.isNotEmpty()) {
            dao.insertSets(sets)
        }
        return workoutId
    }

    suspend fun repeatWorkout(source: WorkoutWithSets): Long {
        val now = System.currentTimeMillis()
        val workoutId = dao.insertWorkout(
            WorkoutEntity(
                name = source.workout.name,
                startedAtEpochMs = now
            )
        )
        val copiedSets = source.sets.map { s ->
            ExerciseSetEntity(
                workoutId = workoutId,
                exerciseName = s.exerciseName,
                muscleGroup = s.muscleGroup,
                setNumber = s.setNumber,
                reps = s.reps,
                weightKg = s.weightKg,
                durationSeconds = s.durationSeconds,
                isCompleted = false,
                completedAtEpochMs = null
            )
        }
        dao.insertSets(copiedSets)
        return workoutId
    }

    suspend fun saveWorkoutAsTemplate(source: WorkoutWithSets): Long {
        val drafts = source.sets
            .groupBy { it.exerciseName }
            .map { (name, sets) ->
                val group = MuscleGroup.fromNameOrDefault(sets.first().muscleGroup)
                val topWeight = sets.maxOfOrNull { it.weightKg } ?: 0.0
                val avgReps = sets.map { it.reps }.average().toInt().coerceAtLeast(1)
                TemplateExerciseDraft(
                    name = name,
                    muscleGroup = group,
                    defaultSets = sets.size.coerceIn(1, 10),
                    defaultReps = avgReps,
                    defaultWeightKg = topWeight
                )
            }
        return createCustomTemplate(
            title = source.workout.name,
            subtitle = "Saved from History",
            exercises = drafts
        )
    }

    suspend fun renameWorkout(workout: WorkoutEntity, newName: String) {
        dao.updateWorkout(workout.copy(name = newName.trim().ifEmpty { workout.name }))
    }

    suspend fun finishWorkout(workout: WorkoutEntity) {
        val now = System.currentTimeMillis()
        val elapsedSec = ((now - workout.startedAtEpochMs) / 1000L).coerceAtLeast(1L)
        dao.updateWorkout(
            workout.copy(
                finishedAtEpochMs = now,
                durationSeconds = elapsedSec
            )
        )
    }

    suspend fun discardWorkout(workoutId: Long) {
        dao.deleteWorkoutById(workoutId)
    }

    suspend fun addExerciseToWorkout(
        workoutId: Long,
        exerciseName: String,
        muscleGroup: MuscleGroup,
        defaultWeightKg: Double = 20.0,
        defaultReps: Int = 10
    ) {
        val existing = dao.getSetsForExercise(workoutId, exerciseName)
        val nextSetNumber = (existing.maxOfOrNull { it.setNumber } ?: 0) + 1
        val lastSet = existing.lastOrNull()
        dao.insertSet(
            ExerciseSetEntity(
                workoutId = workoutId,
                exerciseName = exerciseName,
                muscleGroup = muscleGroup.name,
                setNumber = nextSetNumber,
                reps = lastSet?.reps ?: defaultReps,
                weightKg = lastSet?.weightKg ?: defaultWeightKg,
                notes = lastSet?.notes.orEmpty(),
                isCompleted = false
            )
        )
    }

    suspend fun updateExerciseNote(workoutId: Long, exerciseName: String, note: String) {
        dao.updateExerciseNotes(workoutId, exerciseName, note.trim())
    }

    suspend fun applyOverloadSuggestionToActive(
        workoutId: Long,
        suggestion: com.antigravity.ironlog.util.OverloadSuggestion
    ) {
        val existing = dao.getSetsForExercise(workoutId, suggestion.exerciseName)
            .sortedBy { it.setNumber }
        val pending = existing.filter { !it.isCompleted }
        val inheritedNote = existing.firstOrNull { it.notes.isNotBlank() }?.notes.orEmpty()

        when (suggestion.actionType) {
            com.antigravity.ironlog.util.SuggestionActionType.TOP_SET_BACKOFF -> {
                val backOffWeight = suggestion.backOffWeightKg ?: suggestion.suggestedWeightKg
                val backOffReps = suggestion.backOffReps ?: (suggestion.suggestedReps + 2)

                if (pending.isNotEmpty()) {
                    // First pending set gets the heavy top set; all remaining pending sets get the back-off load/reps
                    pending.forEachIndexed { idx, set ->
                        val weight = if (idx == 0) suggestion.suggestedWeightKg else backOffWeight
                        val reps = if (idx == 0) suggestion.suggestedReps else backOffReps
                        dao.updateSet(set.copy(weightKg = weight, reps = reps))
                    }
                    // Ensure there is at least 1 back-off set if only 1 pending set existed
                    val targetCount = suggestion.suggestedSets.coerceAtLeast(2)
                    var nextNum = (existing.maxOfOrNull { it.setNumber } ?: 0) + 1
                    val toAdd = (targetCount - existing.size).coerceAtLeast(if (pending.size == 1) 1 else 0)
                    repeat(toAdd) {
                        dao.insertSet(
                            ExerciseSetEntity(
                                workoutId = workoutId,
                                exerciseName = suggestion.exerciseName,
                                muscleGroup = suggestion.muscleGroup.name,
                                setNumber = nextNum++,
                                reps = backOffReps,
                                weightKg = backOffWeight,
                                notes = inheritedNote,
                                isCompleted = false
                            )
                        )
                    }
                } else {
                    val targetCount = suggestion.suggestedSets.coerceAtLeast(2)
                    var nextNum = (existing.maxOfOrNull { it.setNumber } ?: 0) + 1
                    for (idx in 0 until targetCount) {
                        dao.insertSet(
                            ExerciseSetEntity(
                                workoutId = workoutId,
                                exerciseName = suggestion.exerciseName,
                                muscleGroup = suggestion.muscleGroup.name,
                                setNumber = nextNum++,
                                reps = if (idx == 0) suggestion.suggestedReps else backOffReps,
                                weightKg = if (idx == 0) suggestion.suggestedWeightKg else backOffWeight,
                                notes = inheritedNote,
                                isCompleted = false
                            )
                        )
                    }
                }
            }

            com.antigravity.ironlog.util.SuggestionActionType.AMRAP_FINISHER -> {
                val baseReps = suggestion.lastAvgReps.coerceAtLeast(1)
                if (pending.isNotEmpty()) {
                    pending.forEachIndexed { idx, set ->
                        val isLast = idx == pending.lastIndex
                        dao.updateSet(
                            set.copy(
                                weightKg = suggestion.suggestedWeightKg,
                                reps = if (isLast) suggestion.suggestedReps else baseReps
                            )
                        )
                    }
                } else {
                    val nextNum = (existing.maxOfOrNull { it.setNumber } ?: 0) + 1
                    dao.insertSet(
                        ExerciseSetEntity(
                            workoutId = workoutId,
                            exerciseName = suggestion.exerciseName,
                            muscleGroup = suggestion.muscleGroup.name,
                            setNumber = nextNum,
                            reps = suggestion.suggestedReps,
                            weightKg = suggestion.suggestedWeightKg,
                            notes = inheritedNote,
                            isCompleted = false
                        )
                    )
                }
            }

            com.antigravity.ironlog.util.SuggestionActionType.ADD_SET -> {
                pending.forEach { set ->
                    dao.updateSet(set.copy(weightKg = suggestion.suggestedWeightKg, reps = suggestion.suggestedReps))
                }
                val targetCount = maxOf(suggestion.suggestedSets, existing.size + if (existing.size < suggestion.suggestedSets) 1 else 0)
                val missing = (targetCount - existing.size).coerceAtLeast(if (existing.isEmpty()) 1 else 0)
                var nextNum = (existing.maxOfOrNull { it.setNumber } ?: 0) + 1
                repeat(missing) {
                    dao.insertSet(
                        ExerciseSetEntity(
                            workoutId = workoutId,
                            exerciseName = suggestion.exerciseName,
                            muscleGroup = suggestion.muscleGroup.name,
                            setNumber = nextNum++,
                            reps = suggestion.suggestedReps,
                            weightKg = suggestion.suggestedWeightKg,
                            notes = inheritedNote,
                            isCompleted = false
                        )
                    )
                }
            }

            else -> {
                pending.forEach { set ->
                    dao.updateSet(set.copy(weightKg = suggestion.suggestedWeightKg, reps = suggestion.suggestedReps))
                }
                if (existing.isEmpty()) {
                    dao.insertSet(
                        ExerciseSetEntity(
                            workoutId = workoutId,
                            exerciseName = suggestion.exerciseName,
                            muscleGroup = suggestion.muscleGroup.name,
                            setNumber = 1,
                            reps = suggestion.suggestedReps,
                            weightKg = suggestion.suggestedWeightKg,
                            notes = inheritedNote,
                            isCompleted = false
                        )
                    )
                }
            }
        }
    }

    suspend fun updateSet(set: ExerciseSetEntity) {
        dao.updateSet(set)
    }

    suspend fun deleteSet(set: ExerciseSetEntity) {
        dao.deleteSetById(set.id)
        val remaining = dao.getSetsForExercise(set.workoutId, set.exerciseName)
        remaining.forEachIndexed { index, item ->
            val desiredNumber = index + 1
            if (item.setNumber != desiredNumber) {
                dao.updateSet(item.copy(setNumber = desiredNumber))
            }
        }
    }

    suspend fun removeExerciseFromWorkout(workoutId: Long, exerciseName: String) {
        dao.deleteExerciseFromWorkout(workoutId, exerciseName)
    }

    suspend fun saveBodyMeasurement(measurement: BodyMeasurementEntity): Long {
        dao.insertWeightLog(
            WeightLogEntity(
                recordedAtEpochMs = measurement.recordedAtEpochMs,
                weightKg = measurement.weightKg,
                note = "BF check-in (${measurement.estimatedBodyFatPct}%)"
            )
        )
        return dao.insertBodyMeasurement(measurement)
    }

    suspend fun saveManualBodyFat(measurement: BodyMeasurementEntity): Long {
        return dao.insertBodyMeasurement(measurement)
    }

    suspend fun deleteBodyMeasurement(id: Long) {
        dao.deleteBodyMeasurementById(id)
    }

    suspend fun logBodyWeight(weightKg: Double, note: String = ""): Long {
        return dao.insertWeightLog(
            WeightLogEntity(
                recordedAtEpochMs = System.currentTimeMillis(),
                weightKg = weightKg,
                note = note.trim()
            )
        )
    }

    suspend fun deleteWeightLog(id: Long) {
        dao.deleteWeightLogById(id)
    }

    suspend fun importWorkoutCsv(rawCsv: String): Result<Pair<Int, Int>> {
        val catalog = dao.getExerciseCatalogOnce()
            .associateBy { it.name.lowercase(Locale.US) }

        return CsvWorkoutImporter.parse(rawCsv, catalogLookup = catalog).map { parsed ->
            val existingTimestamps = dao.getAllWorkoutStartTimestamps().toHashSet()
            val newWorkouts = parsed.workouts.filter {
                it.workout.startedAtEpochMs !in existingTimestamps
            }
            // Add any exercises discovered in CSV into the local catalog
            val newCatalogItems = parsed.discoveredExercises.map { (name, group) ->
                ExerciseCatalogEntity(
                    name = name,
                    muscleGroup = group.name,
                    equipment = "imported",
                    category = if (group == MuscleGroup.CARDIO) "cardio" else "strength",
                    metValue = BodyMetricsCalculator.inferExerciseMet(name, group),
                    isCompound = group in setOf(MuscleGroup.LEGS, MuscleGroup.BACK, MuscleGroup.CHEST),
                    isCustom = false
                )
            }
            if (newCatalogItems.isNotEmpty()) {
                dao.insertCatalogExercises(newCatalogItems)
            }
            val insertedWorkouts = if (newWorkouts.isNotEmpty()) {
                dao.insertWorkoutsWithSets(newWorkouts)
            } else {
                0
            }
            val insertedSets = newWorkouts.sumOf { it.sets.size }
            insertedWorkouts to insertedSets
        }
    }

    suspend fun exportJson(): String {
        val all = dao.getAllWorkoutsOnce()
        return BackupManager.exportToJson(all)
    }

    suspend fun exportCsv(weightUnit: WeightUnit): String {
        val all = dao.getAllWorkoutsOnce().filter { it.workout.finishedAtEpochMs != null }
        return BackupManager.exportToCsv(all, weightUnit)
    }

    suspend fun importJson(rawJson: String): Result<Int> {
        return BackupManager.importFromJson(rawJson).map { workouts ->
            dao.replaceAllWorkouts(workouts)
            workouts.size
        }
    }

    private data class PresetTemplateSpec(
        val title: String,
        val subtitle: String,
        val folder: String,
        val exercises: List<TemplateExerciseDraft>
    )

    private suspend fun seedDefaultTemplatesIfMissing() {
        val presets = listOf(
            // --- POWERLIFTING (High Weight / Low Rep) ---
            PresetTemplateSpec(
                title = "Heavy Bench Power Day",
                subtitle = "Powerlifting • 5×3–5 Bench • Triceps",
                folder = "Powerlifting",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, 5, 3, 85.0),
                    TemplateExerciseDraft("Close-Grip Barbell Bench Press", MuscleGroup.ARMS, 4, 5, 70.0),
                    TemplateExerciseDraft("Incline Barbell Bench Press", MuscleGroup.CHEST, 3, 6, 65.0),
                    TemplateExerciseDraft("Dips - Chest Version", MuscleGroup.CHEST, 3, 8, 0.0),
                    TemplateExerciseDraft("Triceps Pushdown", MuscleGroup.ARMS, 3, 10, 30.0),
                    TemplateExerciseDraft("Face Pull", MuscleGroup.SHOULDERS, 3, 15, 25.0)
                )
            ),
            PresetTemplateSpec(
                title = "Heavy Squat Strength Day",
                subtitle = "Powerlifting • 5×3–5 Squat • Posterior Chain",
                folder = "Powerlifting",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Squat", MuscleGroup.LEGS, 5, 3, 110.0),
                    TemplateExerciseDraft("Front Barbell Squat", MuscleGroup.LEGS, 3, 5, 75.0),
                    TemplateExerciseDraft("Romanian Deadlift", MuscleGroup.LEGS, 4, 6, 90.0),
                    TemplateExerciseDraft("Dumbbell Lunges", MuscleGroup.LEGS, 3, 8, 22.5),
                    TemplateExerciseDraft("Hanging Leg Raise", MuscleGroup.CORE, 3, 12, 0.0)
                )
            ),
            PresetTemplateSpec(
                title = "Heavy Deadlift & Back Day",
                subtitle = "Powerlifting • 5×3 Deadlift • Thick Back",
                folder = "Powerlifting",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Deadlift", MuscleGroup.BACK, 5, 3, 140.0),
                    TemplateExerciseDraft("Bent Over Barbell Row", MuscleGroup.BACK, 4, 6, 75.0),
                    TemplateExerciseDraft("Pullups", MuscleGroup.BACK, 4, 6, 0.0),
                    TemplateExerciseDraft("Seated Cable Rows", MuscleGroup.BACK, 3, 8, 70.0),
                    TemplateExerciseDraft("Barbell Shrug", MuscleGroup.BACK, 3, 10, 90.0)
                )
            ),

            // --- HYPERTROPHY (High Volume Pump) ---
            PresetTemplateSpec(
                title = "High-Volume Chest Pump",
                subtitle = "Hypertrophy • 18 Sets Chest & Delts",
                folder = "Hypertrophy",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, 4, 10, 65.0),
                    TemplateExerciseDraft("Incline Dumbbell Press", MuscleGroup.CHEST, 4, 10, 25.0),
                    TemplateExerciseDraft("Cable Crossover", MuscleGroup.CHEST, 4, 12, 17.5),
                    TemplateExerciseDraft("Dips - Chest Version", MuscleGroup.CHEST, 3, 12, 0.0),
                    TemplateExerciseDraft("Butterfly", MuscleGroup.CHEST, 3, 15, 45.0)
                )
            ),
            PresetTemplateSpec(
                title = "High-Volume Back & Biceps",
                subtitle = "Hypertrophy • Lats • Traps • Arms",
                folder = "Hypertrophy",
                exercises = listOf(
                    TemplateExerciseDraft("Pullups", MuscleGroup.BACK, 4, 8, 0.0),
                    TemplateExerciseDraft("Wide-Grip Lat Pulldown", MuscleGroup.BACK, 4, 10, 60.0),
                    TemplateExerciseDraft("Seated Cable Rows", MuscleGroup.BACK, 4, 10, 65.0),
                    TemplateExerciseDraft("One-Arm Dumbbell Row", MuscleGroup.BACK, 3, 12, 30.0),
                    TemplateExerciseDraft("Barbell Curl", MuscleGroup.ARMS, 4, 10, 32.5),
                    TemplateExerciseDraft("Hammer Curls", MuscleGroup.ARMS, 3, 12, 15.0)
                )
            ),
            PresetTemplateSpec(
                title = "High-Volume Legs & Glutes",
                subtitle = "Hypertrophy • Quads • Glutes • Hams",
                folder = "Hypertrophy",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Squat", MuscleGroup.LEGS, 4, 8, 85.0),
                    TemplateExerciseDraft("Leg Press", MuscleGroup.LEGS, 4, 12, 150.0),
                    TemplateExerciseDraft("Romanian Deadlift", MuscleGroup.LEGS, 4, 10, 75.0),
                    TemplateExerciseDraft("Dumbbell Lunges", MuscleGroup.LEGS, 3, 12, 20.0),
                    TemplateExerciseDraft("Seated Leg Curl", MuscleGroup.LEGS, 4, 12, 50.0),
                    TemplateExerciseDraft("Standing Calf Raises", MuscleGroup.LEGS, 4, 15, 60.0)
                )
            ),
            PresetTemplateSpec(
                title = "Shoulders & Arms Blast",
                subtitle = "Hypertrophy • 3D Delts • Bi & Tri",
                folder = "Hypertrophy",
                exercises = listOf(
                    TemplateExerciseDraft("Standing Military Press", MuscleGroup.SHOULDERS, 4, 8, 45.0),
                    TemplateExerciseDraft("Side Lateral Raise", MuscleGroup.SHOULDERS, 4, 15, 10.0),
                    TemplateExerciseDraft("Face Pull", MuscleGroup.SHOULDERS, 4, 15, 25.0),
                    TemplateExerciseDraft("EZ-Bar Curl", MuscleGroup.ARMS, 3, 10, 30.0),
                    TemplateExerciseDraft("Lying Triceps Press", MuscleGroup.ARMS, 3, 10, 30.0),
                    TemplateExerciseDraft("Triceps Pushdown", MuscleGroup.ARMS, 3, 15, 25.0)
                )
            ),

            // --- CLASSIC SPLITS ---
            PresetTemplateSpec(
                title = "Push Protocol",
                subtitle = "Chest • Shoulders • Triceps",
                folder = "Classic Splits",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, 4, 8, 60.0),
                    TemplateExerciseDraft("Incline Dumbbell Press", MuscleGroup.CHEST, 3, 10, 22.5),
                    TemplateExerciseDraft("Standing Military Press", MuscleGroup.SHOULDERS, 3, 8, 40.0),
                    TemplateExerciseDraft("Side Lateral Raise", MuscleGroup.SHOULDERS, 3, 12, 10.0),
                    TemplateExerciseDraft("Triceps Pushdown", MuscleGroup.ARMS, 3, 12, 25.0)
                )
            ),
            PresetTemplateSpec(
                title = "Pull Protocol",
                subtitle = "Back • Rear Delts • Biceps",
                folder = "Classic Splits",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Deadlift", MuscleGroup.BACK, 3, 5, 100.0),
                    TemplateExerciseDraft("Wide-Grip Lat Pulldown", MuscleGroup.BACK, 4, 10, 55.0),
                    TemplateExerciseDraft("Seated Cable Rows", MuscleGroup.BACK, 3, 10, 60.0),
                    TemplateExerciseDraft("Face Pull", MuscleGroup.SHOULDERS, 3, 15, 25.0),
                    TemplateExerciseDraft("Dumbbell Bicep Curl", MuscleGroup.ARMS, 3, 12, 12.5)
                )
            ),
            PresetTemplateSpec(
                title = "Legs & Core Protocol",
                subtitle = "Quads • Glutes • Hams • Abs",
                folder = "Classic Splits",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Squat", MuscleGroup.LEGS, 4, 6, 80.0),
                    TemplateExerciseDraft("Romanian Deadlift", MuscleGroup.LEGS, 3, 10, 70.0),
                    TemplateExerciseDraft("Leg Press", MuscleGroup.LEGS, 3, 12, 120.0),
                    TemplateExerciseDraft("Seated Leg Curl", MuscleGroup.LEGS, 3, 12, 45.0),
                    TemplateExerciseDraft("Plank", MuscleGroup.CORE, 3, 60, 0.0)
                )
            ),
            PresetTemplateSpec(
                title = "Full Body Overdrive",
                subtitle = "Compound Essentials",
                folder = "Classic Splits",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Squat", MuscleGroup.LEGS, 3, 8, 70.0),
                    TemplateExerciseDraft("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, 3, 8, 60.0),
                    TemplateExerciseDraft("Bent Over Barbell Row", MuscleGroup.BACK, 3, 8, 60.0),
                    TemplateExerciseDraft("Standing Military Press", MuscleGroup.SHOULDERS, 3, 8, 40.0),
                    TemplateExerciseDraft("Hanging Leg Raise", MuscleGroup.CORE, 3, 12, 0.0)
                )
            )
        )

        val existingTitles = dao.getAllTemplateTitles().map { it.lowercase(Locale.US) }.toHashSet()
        for (preset in presets) {
            if (preset.title.lowercase(Locale.US) in existingTitles) {
                // Organize pre-existing default presets into their folder if currently uncategorized
                dao.assignFolderIfEmpty(preset.title, preset.folder)
                continue
            }
            dao.createTemplateWithExercises(
                template = WorkoutTemplateEntity(
                    title = preset.title,
                    subtitle = preset.subtitle,
                    folderName = preset.folder,
                    isCustom = false
                ),
                exercises = preset.exercises.mapIndexed { idx, ex ->
                    TemplateExerciseEntity(
                        templateId = 0,
                        orderIndex = idx,
                        exerciseName = ex.name,
                        muscleGroup = ex.muscleGroup.name,
                        defaultSets = ex.defaultSets,
                        defaultReps = ex.defaultReps,
                        defaultWeightKg = ex.defaultWeightKg
                    )
                }
            )
        }
    }

    suspend fun seedSampleWorkouts() {
        val now = ZonedDateTime.now()
        val sessions = listOf(
            Triple(0L, "Push Protocol", 52L) to listOf(
                Triple("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, listOf(65.0 to 8, 70.0 to 8, 70.0 to 10)),
                Triple("Standing Military Press", MuscleGroup.SHOULDERS, listOf(40.0 to 8, 42.5 to 8, 42.5 to 8)),
                Triple("Triceps Pushdown", MuscleGroup.ARMS, listOf(27.5 to 12, 30.0 to 12, 30.0 to 12))
            ),
            Triple(3L, "Legs & Core Protocol", 58L) to listOf(
                Triple("Barbell Squat", MuscleGroup.LEGS, listOf(90.0 to 6, 95.0 to 6, 100.0 to 6)),
                Triple("Romanian Deadlift", MuscleGroup.LEGS, listOf(75.0 to 10, 80.0 to 10, 80.0 to 10))
            ),
            Triple(6L, "Pull Protocol", 48L) to listOf(
                Triple("Barbell Deadlift", MuscleGroup.BACK, listOf(110.0 to 5, 120.0 to 5, 125.0 to 5)),
                Triple("Wide-Grip Lat Pulldown", MuscleGroup.BACK, listOf(60.0 to 10, 62.5 to 10, 65.0 to 10))
            )
        )
        for ((meta, entries) in sessions) {
            val (daysAgo, title, durationMin) = meta
            val startMs = now.minusDays(daysAgo).minusHours(1).toInstant().toEpochMilli()
            val durSec = durationMin * 60L
            val workoutId = dao.insertWorkout(
                WorkoutEntity(
                    name = title,
                    startedAtEpochMs = startMs,
                    finishedAtEpochMs = startMs + durSec * 1000L,
                    durationSeconds = durSec
                )
            )
            val sets = entries.flatMap { (exName, group, specs) ->
                specs.mapIndexed { idx, (w, r) ->
                    ExerciseSetEntity(
                        workoutId = workoutId,
                        exerciseName = exName,
                        muscleGroup = group.name,
                        setNumber = idx + 1,
                        reps = r,
                        weightKg = w,
                        isCompleted = true,
                        completedAtEpochMs = startMs + durSec * 1000L
                    )
                }
            }
            dao.insertSets(sets)
        }
    }
}
