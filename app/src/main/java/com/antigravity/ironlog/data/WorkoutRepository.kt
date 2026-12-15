package com.antigravity.ironlog.data

import android.content.Context
import com.antigravity.ironlog.data.backup.BackupManager
import com.antigravity.ironlog.data.backup.CsvWorkoutImporter
import com.antigravity.ironlog.data.local.BodyMeasurementEntity
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.ExerciseDbLoader
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.ScheduledWorkoutEntity
import com.antigravity.ironlog.data.local.TemplateExerciseEntity
import com.antigravity.ironlog.data.local.WeightLogEntity
import com.antigravity.ironlog.data.local.WorkoutDao
import com.antigravity.ironlog.data.local.WorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutTemplateEntity
import com.antigravity.ironlog.data.local.WorkoutTemplateWithExercises
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.SampleWorkoutPack
import com.antigravity.ironlog.data.model.TemplateExerciseDraft
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.util.BodyMetricsCalculator
import com.antigravity.ironlog.util.ExerciseDeduplicator
import com.antigravity.ironlog.util.PrEvaluator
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
    val scheduledWorkouts: Flow<List<ScheduledWorkoutEntity>> = dao.observeScheduledWorkouts()

    suspend fun ensureSeeded() {
        val bundled = ExerciseDbLoader.loadBundledExercises(context)
        if (bundled.isNotEmpty()) {
            val existing = dao.getExerciseCatalogOnce()
            if (existing.isEmpty()) {
                dao.insertCatalogExercises(bundled)
            } else {
                val existingKeys = existing.map { ExerciseDeduplicator.canonicalKey(it.name) }.toHashSet()
                val missing = bundled.filter { ex ->
                    val k = ExerciseDeduplicator.canonicalKey(ex.name)
                    k.isNotEmpty() && existingKeys.add(k)
                }
                if (missing.isNotEmpty()) {
                    dao.insertCatalogExercises(missing)
                }
            }
        }
        // Remove any legacy "imported" equipment tags by inferring real equipment
        val currentCatalog = dao.getExerciseCatalogOnce()
        currentCatalog
            .filter { it.equipment.contains("import", ignoreCase = true) }
            .forEach { entry ->
                dao.updateCatalogEquipment(entry.id, inferEquipmentFromName(entry.name))
            }
        dao.clearImportedEquipmentTags()
        seedDefaultTemplatesIfMissing()
        deduplicateExerciseDatabase()
        backfillHistoricalPrFlagsIfNeeded()
    }

    private fun inferEquipmentFromName(name: String): String {
        val n = name.lowercase(Locale.US)
        return when {
            n.contains("cable") || n.contains("pulldown") || n.contains("pushdown") -> "cable"
            n.contains("dumbbell") || n.contains("db ") -> "dumbbell"
            n.contains("barbell") || n.contains("bench press") || n.contains("deadlift") || n.contains("squat") -> "barbell"
            n.contains("kettlebell") -> "kettlebell"
            n.contains("ez-bar") || n.contains("ez bar") || n.contains("e-z") -> "e-z curl bar"
            n.contains("machine") || n.contains("smith") || n.contains("pec deck") || n.contains("leg press") || n.contains("hack") -> "machine"
            n.contains("band") -> "bands"
            n.contains("pull-up") || n.contains("chin-up") || n.contains("push-up") || n.contains("plank") || n.contains("dip") -> "body only"
            else -> "strength"
        }
    }

    private suspend fun backfillHistoricalPrFlagsIfNeeded() {
        val prefs = context.getSharedPreferences("rpe11_seed_flags", Context.MODE_PRIVATE)
        if (prefs.getBoolean("pr_history_backfilled_v1", false)) return
        val allCompleted = dao.getAllWorkoutsOnce().filter { it.workout.finishedAtEpochMs != null }
        if (allCompleted.isNotEmpty() && dao.getPrSetCount() == 0) {
            val catalogLookup = dao.getExerciseCatalogOnce().associateBy { it.name.lowercase(Locale.US) }
            val prIds = PrEvaluator.computeChronologicalPrSetIds(allCompleted, catalogLookup)
            prIds.forEach { setId -> dao.updateSetPr(setId, true) }
        }
        prefs.edit().putBoolean("pr_history_backfilled_v1", true).apply()
    }

    suspend fun scheduleTemplateForDate(dateIso: String, templateId: Long) {
        dao.upsertScheduledWorkout(ScheduledWorkoutEntity(dateIso = dateIso, templateId = templateId))
    }

    suspend fun scheduleMultipleDates(entries: List<ScheduledWorkoutEntity>) {
        if (entries.isNotEmpty()) {
            dao.upsertScheduledWorkouts(entries)
        }
    }

    suspend fun clearScheduledDate(dateIso: String) {
        dao.deleteScheduledWorkout(dateIso)
    }

    suspend fun updateSetRpe(setId: Long, rpe: Double) {
        dao.updateSetRpe(setId, rpe)
    }

    suspend fun hasPerformedExercise(exerciseName: String): Boolean {
        return dao.getCompletedHistoryCountForExercise(exerciseName) > 0
    }

    /**
     * Merges any duplicate exercises across the catalog, workout history, and templates
     * (e.g. "Deadlift (Barbell)" -> "Barbell Deadlift", "Squats - With Bands" -> "Squat with Bands")
     * without losing any logged sets or templates.
     */
    suspend fun deduplicateExerciseDatabase() {
        val catalog = dao.getExerciseCatalogOnce()
        if (catalog.isEmpty()) return

        // 1. Merge duplicate rows inside exercise_catalog
        val dupGroups = ExerciseDeduplicator.findDuplicateGroups(catalog)
        for ((winner, duplicates) in dupGroups) {
            for (dup in duplicates) {
                if (!dup.name.equals(winner.name, ignoreCase = true)) {
                    dao.renameExerciseInSets(dup.name, winner.name)
                    dao.renameExerciseInTemplates(dup.name, winner.name)
                }
                dao.deleteCatalogExerciseById(dup.id)
            }
        }

        // 2. Canonicalize any remaining set or template exercise names against the cleaned catalog
        val cleanedCatalog = if (dupGroups.isNotEmpty()) dao.getExerciseCatalogOnce() else catalog
        for (rawName in dao.getDistinctSetExerciseNames()) {
            val canonical = ExerciseDeduplicator.resolveCanonicalName(rawName, cleanedCatalog)
            if (canonical != rawName) {
                dao.renameExerciseInSets(rawName, canonical)
            }
        }
        for (rawName in dao.getDistinctTemplateExerciseNames()) {
            val canonical = ExerciseDeduplicator.resolveCanonicalName(rawName, cleanedCatalog)
            if (canonical != rawName) {
                dao.renameExerciseInTemplates(rawName, canonical)
            }
        }
    }

    suspend fun syncExerciseDatabaseFromInternet(): Result<Int> {
        return ExerciseDbLoader.fetchOnlineExercises().map { fetched ->
            if (fetched.isNotEmpty()) {
                val existing = dao.getExerciseCatalogOnce()
                val existingKeys = existing.map { ExerciseDeduplicator.canonicalKey(it.name) }.toHashSet()
                val uniqueFetched = mutableListOf<ExerciseCatalogEntity>()
                for (item in fetched) {
                    val key = ExerciseDeduplicator.canonicalKey(item.name)
                    if (key.isNotEmpty() && existingKeys.add(key)) {
                        uniqueFetched.add(item)
                    }
                }
                if (uniqueFetched.isNotEmpty()) {
                    dao.insertCatalogExercises(uniqueFetched)
                }
                deduplicateExerciseDatabase()
                uniqueFetched.size
            } else {
                0
            }
        }
    }

    suspend fun addCustomExercise(name: String, muscleGroup: MuscleGroup) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val existingCatalog = dao.getExerciseCatalogOnce()
        val resolved = ExerciseDeduplicator.resolveCanonicalName(trimmed, existingCatalog)
        // If an equivalent exercise already exists in the catalog, don't create a duplicate
        if (existingCatalog.any { it.name.equals(resolved, ignoreCase = true) }) {
            return
        }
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
                val plans = ex.resolvedSetPlans()
                TemplateExerciseEntity(
                    templateId = 0,
                    orderIndex = idx,
                    exerciseName = ex.name,
                    muscleGroup = ex.muscleGroup.name,
                    defaultSets = plans.size.coerceIn(1, 12),
                    defaultReps = plans.last().reps.coerceIn(1, 100),
                    defaultWeightKg = plans.maxOf { it.weightKg }.coerceAtLeast(0.0),
                    setPlanSpec = com.antigravity.ironlog.util.TemplateDefaultsHelper.encodeSetPlans(plans)
                )
            }
        )
    }

    suspend fun updateTemplate(
        templateId: Long,
        title: String,
        subtitle: String,
        exercises: List<TemplateExerciseDraft>,
        folderName: String = ""
    ) {
        val cleanTitle = title.trim().ifEmpty { "Custom Workout" }
        val cleanSub = subtitle.trim().ifEmpty {
            exercises.map { it.muscleGroup.displayName }.distinct().joinToString(" • ").ifEmpty { "Custom Routine" }
        }
        exercises.forEach { ex ->
            addCustomExercise(ex.name, ex.muscleGroup)
        }
        dao.updateTemplateWithExercises(
            templateId = templateId,
            title = cleanTitle,
            subtitle = cleanSub,
            folderName = folderName.trim(),
            exercises = exercises.mapIndexed { idx, ex ->
                val plans = ex.resolvedSetPlans()
                TemplateExerciseEntity(
                    templateId = templateId,
                    orderIndex = idx,
                    exerciseName = ex.name,
                    muscleGroup = ex.muscleGroup.name,
                    defaultSets = plans.size.coerceIn(1, 12),
                    defaultReps = plans.last().reps.coerceIn(1, 100),
                    defaultWeightKg = plans.maxOf { it.weightKg }.coerceAtLeast(0.0),
                    setPlanSpec = com.antigravity.ironlog.util.TemplateDefaultsHelper.encodeSetPlans(plans)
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
                startedAtEpochMs = now,
                sourceTemplateId = null
            )
        )
        val sets = buildList {
            exercises.forEachIndexed { exIdx, ex ->
                val performedBefore = hasPerformedExercise(ex.name)
                val initWeight = if (performedBefore) ex.defaultWeightKg else 0.0
                val initReps = if (performedBefore) ex.defaultReps else 12
                for (setNum in 1..ex.defaultSets.coerceIn(1, 10)) {
                    add(
                        ExerciseSetEntity(
                            workoutId = workoutId,
                            exerciseName = ex.name,
                            muscleGroup = ex.muscleGroup.name,
                            setNumber = setNum,
                            reps = initReps,
                            weightKg = initWeight,
                            exerciseOrder = exIdx,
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

    suspend fun deleteTemplateExercise(exerciseId: Long) {
        dao.deleteTemplateExerciseById(exerciseId)
    }

    suspend fun startEmptyWorkout(name: String = "Quick Session"): Long {
        return dao.insertWorkout(
            WorkoutEntity(
                name = name.trim().ifEmpty { "Quick Session" },
                startedAtEpochMs = System.currentTimeMillis(),
                sourceTemplateId = null
            )
        )
    }

    suspend fun startFromTemplate(template: WorkoutTemplateWithExercises): Long {
        val now = System.currentTimeMillis()
        val workoutId = dao.insertWorkout(
            WorkoutEntity(
                name = template.template.title,
                startedAtEpochMs = now,
                sourceTemplateId = template.template.id
            )
        )
        val sets = buildList {
            template.exercises.sortedBy { it.orderIndex }.forEachIndexed { exIdx, ex ->
                val performedBefore = hasPerformedExercise(ex.exerciseName)
                val hasCustomSetPlan = ex.setPlanSpec.isNotBlank()
                val plans = com.antigravity.ironlog.util.TemplateDefaultsHelper.decodeSetPlans(
                    spec = ex.setPlanSpec,
                    fallbackSets = ex.defaultSets,
                    fallbackReps = ex.defaultReps,
                    fallbackWeightKg = ex.defaultWeightKg
                )
                plans.forEachIndexed { idx, plan ->
                    val initWeight = when {
                        hasCustomSetPlan -> plan.weightKg
                        performedBefore -> plan.weightKg
                        else -> 0.0
                    }
                    val initReps = when {
                        hasCustomSetPlan -> plan.reps
                        performedBefore -> plan.reps
                        else -> 12
                    }
                    add(
                        ExerciseSetEntity(
                            workoutId = workoutId,
                            exerciseName = ex.exerciseName,
                            muscleGroup = ex.muscleGroup,
                            setNumber = idx + 1,
                            reps = initReps,
                            weightKg = initWeight,
                            exerciseOrder = exIdx,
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
                startedAtEpochMs = now,
                sourceTemplateId = source.workout.sourceTemplateId
            )
        )
        val orderByName = source.sets
            .groupBy { it.exerciseName }
            .keys
            .withIndex()
            .associate { it.value to it.index }
        val copiedSets = source.sets.map { s ->
            ExerciseSetEntity(
                workoutId = workoutId,
                exerciseName = s.exerciseName,
                muscleGroup = s.muscleGroup,
                setNumber = s.setNumber,
                reps = s.reps,
                weightKg = s.weightKg,
                durationSeconds = s.durationSeconds,
                notes = s.notes,
                exerciseOrder = orderByName[s.exerciseName] ?: s.exerciseOrder,
                isCompleted = false,
                completedAtEpochMs = null,
                isPr = false
            )
        }
        dao.insertSets(copiedSets)
        return workoutId
    }

    suspend fun saveWorkoutAsTemplate(
        source: WorkoutWithSets,
        customTitle: String? = null,
        folderName: String = ""
    ): Long {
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
            title = customTitle?.trim()?.takeIf { it.isNotEmpty() } ?: source.workout.name,
            subtitle = "Saved from Workout",
            exercises = drafts,
            folderName = folderName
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
        val order = if (lastSet != null) {
            lastSet.exerciseOrder
        } else {
            val allSets = dao.getSetsForWorkout(workoutId)
            val distinctCount = allSets.map { it.exerciseName }.distinct().size
            maxOf((allSets.maxOfOrNull { it.exerciseOrder } ?: -1) + 1, distinctCount)
        }
        val (resolvedWeight, resolvedReps) = if (lastSet != null) {
            lastSet.weightKg to lastSet.reps
        } else {
            val performedBefore = hasPerformedExercise(exerciseName)
            if (performedBefore) defaultWeightKg to defaultReps else 0.0 to 12
        }
        dao.insertSet(
            ExerciseSetEntity(
                workoutId = workoutId,
                exerciseName = exerciseName,
                muscleGroup = muscleGroup.name,
                setNumber = nextSetNumber,
                reps = resolvedReps,
                weightKg = resolvedWeight,
                notes = lastSet?.notes.orEmpty(),
                exerciseOrder = order,
                isCompleted = false
            )
        )
    }

    suspend fun moveExerciseInWorkout(workoutId: Long, exerciseName: String, delta: Int) {
        val allSets = dao.getSetsForWorkout(workoutId)
        val orderedNames = allSets
            .groupBy { it.exerciseName }
            .entries
            .sortedWith(
                compareBy<Map.Entry<String, List<ExerciseSetEntity>>> { entry ->
                    entry.value.minOf { it.exerciseOrder }
                }.thenBy { entry ->
                    entry.value.minOf { it.id }
                }
            )
            .map { it.key }
            .toMutableList()

        val currentIdx = orderedNames.indexOf(exerciseName)
        if (currentIdx == -1) return
        val targetIdx = (currentIdx + delta).coerceIn(0, orderedNames.lastIndex)
        if (targetIdx == currentIdx) return

        val moved = orderedNames.removeAt(currentIdx)
        orderedNames.add(targetIdx, moved)

        orderedNames.forEachIndexed { idx, name ->
            dao.updateExerciseOrder(workoutId, name, idx)
        }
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
        val inheritedOrder = existing.firstOrNull()?.exerciseOrder ?: 0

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
                                exerciseOrder = inheritedOrder,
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
                                exerciseOrder = inheritedOrder,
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
        val catalogList = dao.getExerciseCatalogOnce()
        val catalog = catalogList.associateBy { it.name.lowercase(Locale.US) }

        return CsvWorkoutImporter.parse(rawCsv, catalogLookup = catalog).map { parsed ->
            val existingTimestamps = dao.getAllWorkoutStartTimestamps().toHashSet()
            val newWorkouts = parsed.workouts
                .filter { it.workout.startedAtEpochMs !in existingTimestamps }
                .map { w ->
                    w.copy(
                        sets = w.sets.map { s ->
                            val canonical = ExerciseDeduplicator.resolveCanonicalName(s.exerciseName, catalogList)
                            if (canonical != s.exerciseName) s.copy(exerciseName = canonical) else s
                        }
                    )
                }

            val existingKeys = catalogList.map { ExerciseDeduplicator.canonicalKey(it.name) }.toHashSet()
            val newCatalogItems = parsed.discoveredExercises.mapNotNull { (rawName, group) ->
                val canonical = ExerciseDeduplicator.resolveCanonicalName(rawName, catalogList)
                val key = ExerciseDeduplicator.canonicalKey(canonical)
                if (key.isEmpty() || !existingKeys.add(key)) {
                    null
                } else {
                    ExerciseCatalogEntity(
                        name = canonical,
                        muscleGroup = group.name,
                        equipment = inferEquipmentFromName(canonical),
                        category = if (group == MuscleGroup.CARDIO) "cardio" else "strength",
                        metValue = BodyMetricsCalculator.inferExerciseMet(canonical, group),
                        isCompound = group in setOf(MuscleGroup.LEGS, MuscleGroup.BACK, MuscleGroup.CHEST),
                        isCustom = false
                    )
                }
            }
            if (newCatalogItems.isNotEmpty()) {
                dao.insertCatalogExercises(newCatalogItems)
            }
            val insertedWorkouts = if (newWorkouts.isNotEmpty()) {
                dao.insertWorkoutsWithSets(newWorkouts)
            } else {
                0
            }
            deduplicateExerciseDatabase()
            if (insertedWorkouts > 0) {
                val allCompleted = dao.getAllWorkoutsOnce().filter { it.workout.finishedAtEpochMs != null }
                val latestCatalog = dao.getExerciseCatalogOnce().associateBy { it.name.lowercase(Locale.US) }
                val prIds = PrEvaluator.computeChronologicalPrSetIds(allCompleted, latestCatalog)
                prIds.forEach { setId -> dao.updateSetPr(setId, true) }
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
            deduplicateExerciseDatabase()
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
        val prefs = context.getSharedPreferences("rpe11_seed_flags", Context.MODE_PRIVATE)
        if (prefs.getBoolean("presets_v14_seeded", false)) return

        val presets = listOf(
            // --- POWERLIFTING (High Weight / Low Rep) ---
            PresetTemplateSpec(
                title = "Heavy Bench Power Day",
                subtitle = "Powerlifting • 5×3–5 Bench • Triceps",
                folder = "Powerlifting",
                exercises = listOf(
                    TemplateExerciseDraft("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, 5, 3, 85.0),
                    TemplateExerciseDraft("Close-Grip Barbell Bench Press", MuscleGroup.ARMS, 4, 5, 70.0),
                    TemplateExerciseDraft("Barbell Incline Bench Press - Medium Grip", MuscleGroup.CHEST, 3, 6, 65.0),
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
        prefs.edit().putBoolean("presets_v14_seeded", true).apply()
    }

    suspend fun seedSampleWorkouts(pack: SampleWorkoutPack = SampleWorkoutPack.HYPERTROPHY) {
        val now = ZonedDateTime.now()
        val sessions: List<Pair<Triple<Long, String, Long>, List<Triple<String, MuscleGroup, List<Pair<Double, Int>>>>>> =
            when (pack) {
                SampleWorkoutPack.HYPERTROPHY -> listOf(
                    Triple(0L, "Hypertrophy Push", 56L) to listOf(
                        Triple("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, listOf(70.0 to 10, 72.5 to 10, 72.5 to 9, 70.0 to 10)),
                        Triple("Incline Dumbbell Press", MuscleGroup.CHEST, listOf(25.0 to 12, 27.5 to 10, 27.5 to 10)),
                        Triple("Cable Crossover", MuscleGroup.CHEST, listOf(17.5 to 14, 17.5 to 13, 17.5 to 12)),
                        Triple("Side Lateral Raise", MuscleGroup.SHOULDERS, listOf(10.0 to 15, 10.0 to 15, 12.5 to 12)),
                        Triple("Triceps Pushdown", MuscleGroup.ARMS, listOf(30.0 to 12, 32.5 to 12, 32.5 to 11))
                    ),
                    Triple(2L, "Hypertrophy Pull", 54L) to listOf(
                        Triple("Wide-Grip Lat Pulldown", MuscleGroup.BACK, listOf(60.0 to 12, 65.0 to 10, 65.0 to 10, 65.0 to 9)),
                        Triple("Seated Cable Rows", MuscleGroup.BACK, listOf(65.0 to 12, 70.0 to 10, 70.0 to 10)),
                        Triple("One-Arm Dumbbell Row", MuscleGroup.BACK, listOf(30.0 to 12, 32.5 to 10, 32.5 to 10)),
                        Triple("Face Pull", MuscleGroup.SHOULDERS, listOf(25.0 to 15, 27.5 to 15, 27.5 to 15)),
                        Triple("Barbell Curl", MuscleGroup.ARMS, listOf(32.5 to 10, 35.0 to 10, 35.0 to 9))
                    ),
                    Triple(4L, "Hypertrophy Legs", 62L) to listOf(
                        Triple("Barbell Squat", MuscleGroup.LEGS, listOf(90.0 to 8, 95.0 to 8, 95.0 to 8, 95.0 to 8)),
                        Triple("Leg Press", MuscleGroup.LEGS, listOf(160.0 to 12, 170.0 to 12, 170.0 to 12)),
                        Triple("Romanian Deadlift", MuscleGroup.LEGS, listOf(80.0 to 10, 85.0 to 10, 85.0 to 10)),
                        Triple("Seated Leg Curl", MuscleGroup.LEGS, listOf(50.0 to 12, 55.0 to 12, 55.0 to 11)),
                        Triple("Standing Calf Raises", MuscleGroup.LEGS, listOf(60.0 to 15, 65.0 to 15, 65.0 to 14))
                    )
                )

                SampleWorkoutPack.POWERLIFTING -> listOf(
                    Triple(0L, "Powerlifting Squat Day", 68L) to listOf(
                        Triple("Barbell Squat", MuscleGroup.LEGS, listOf(115.0 to 5, 125.0 to 3, 130.0 to 3, 130.0 to 3, 120.0 to 5)),
                        Triple("Front Barbell Squat", MuscleGroup.LEGS, listOf(80.0 to 5, 85.0 to 5, 85.0 to 5)),
                        Triple("Romanian Deadlift", MuscleGroup.LEGS, listOf(100.0 to 6, 105.0 to 6, 105.0 to 6)),
                        Triple("Hanging Leg Raise", MuscleGroup.CORE, listOf(0.0 to 12, 0.0 to 12, 0.0 to 12))
                    ),
                    Triple(2L, "Powerlifting Bench Day", 64L) to listOf(
                        Triple("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, listOf(85.0 to 5, 92.5 to 3, 95.0 to 3, 95.0 to 3, 85.0 to 5)),
                        Triple("Close-Grip Barbell Bench Press", MuscleGroup.ARMS, listOf(75.0 to 5, 77.5 to 5, 77.5 to 5)),
                        Triple("Barbell Incline Bench Press - Medium Grip", MuscleGroup.CHEST, listOf(70.0 to 6, 72.5 to 6, 72.5 to 6)),
                        Triple("Triceps Pushdown", MuscleGroup.ARMS, listOf(35.0 to 10, 35.0 to 10, 35.0 to 10))
                    ),
                    Triple(5L, "Powerlifting Deadlift Day", 70L) to listOf(
                        Triple("Barbell Deadlift", MuscleGroup.BACK, listOf(140.0 to 3, 150.0 to 3, 155.0 to 3, 155.0 to 3, 140.0 to 5)),
                        Triple("Bent Over Barbell Row", MuscleGroup.BACK, listOf(80.0 to 6, 85.0 to 6, 85.0 to 6)),
                        Triple("Pullups", MuscleGroup.BACK, listOf(0.0 to 8, 0.0 to 8, 0.0 to 7)),
                        Triple("Barbell Shrug", MuscleGroup.BACK, listOf(100.0 to 10, 105.0 to 10, 105.0 to 10))
                    )
                )

                SampleWorkoutPack.UPPER_LOWER -> listOf(
                    Triple(0L, "Upper Power", 55L) to listOf(
                        Triple("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, listOf(80.0 to 6, 82.5 to 6, 82.5 to 6)),
                        Triple("Bent Over Barbell Row", MuscleGroup.BACK, listOf(75.0 to 8, 77.5 to 8, 77.5 to 8)),
                        Triple("Standing Military Press", MuscleGroup.SHOULDERS, listOf(45.0 to 6, 47.5 to 6, 47.5 to 6)),
                        Triple("Wide-Grip Lat Pulldown", MuscleGroup.BACK, listOf(62.5 to 10, 65.0 to 10, 65.0 to 10))
                    ),
                    Triple(2L, "Lower Power", 58L) to listOf(
                        Triple("Barbell Squat", MuscleGroup.LEGS, listOf(105.0 to 5, 110.0 to 5, 110.0 to 5)),
                        Triple("Romanian Deadlift", MuscleGroup.LEGS, listOf(90.0 to 8, 95.0 to 8, 95.0 to 8)),
                        Triple("Leg Press", MuscleGroup.LEGS, listOf(160.0 to 10, 170.0 to 10, 170.0 to 10)),
                        Triple("Seated Leg Curl", MuscleGroup.LEGS, listOf(52.5 to 12, 55.0 to 12, 55.0 to 12))
                    ),
                    Triple(4L, "Upper Hypertrophy", 52L) to listOf(
                        Triple("Incline Dumbbell Press", MuscleGroup.CHEST, listOf(27.5 to 10, 27.5 to 10, 27.5 to 10)),
                        Triple("Seated Cable Rows", MuscleGroup.BACK, listOf(67.5 to 10, 70.0 to 10, 70.0 to 10)),
                        Triple("Side Lateral Raise", MuscleGroup.SHOULDERS, listOf(10.0 to 15, 12.5 to 12, 12.5 to 12)),
                        Triple("EZ-Bar Curl", MuscleGroup.ARMS, listOf(32.5 to 10, 32.5 to 10, 32.5 to 10)),
                        Triple("Triceps Pushdown", MuscleGroup.ARMS, listOf(30.0 to 12, 32.5 to 12, 32.5 to 12))
                    )
                )

                SampleWorkoutPack.FULL_BODY -> listOf(
                    Triple(0L, "Full Body A", 54L) to listOf(
                        Triple("Barbell Squat", MuscleGroup.LEGS, listOf(95.0 to 6, 100.0 to 6, 100.0 to 6)),
                        Triple("Barbell Bench Press - Medium Grip", MuscleGroup.CHEST, listOf(75.0 to 8, 77.5 to 8, 77.5 to 8)),
                        Triple("Bent Over Barbell Row", MuscleGroup.BACK, listOf(70.0 to 8, 72.5 to 8, 72.5 to 8)),
                        Triple("Plank", MuscleGroup.CORE, listOf(0.0 to 60, 0.0 to 60, 0.0 to 60))
                    ),
                    Triple(3L, "Full Body B", 56L) to listOf(
                        Triple("Barbell Deadlift", MuscleGroup.BACK, listOf(125.0 to 5, 130.0 to 5, 130.0 to 5)),
                        Triple("Standing Military Press", MuscleGroup.SHOULDERS, listOf(42.5 to 8, 45.0 to 8, 45.0 to 8)),
                        Triple("Pullups", MuscleGroup.BACK, listOf(0.0 to 8, 0.0 to 8, 0.0 to 8)),
                        Triple("Dumbbell Lunges", MuscleGroup.LEGS, listOf(20.0 to 10, 22.5 to 10, 22.5 to 10))
                    ),
                    Triple(5L, "Full Body C", 52L) to listOf(
                        Triple("Front Barbell Squat", MuscleGroup.LEGS, listOf(75.0 to 6, 80.0 to 6, 80.0 to 6)),
                        Triple("Incline Dumbbell Press", MuscleGroup.CHEST, listOf(25.0 to 10, 27.5 to 10, 27.5 to 10)),
                        Triple("Seated Cable Rows", MuscleGroup.BACK, listOf(65.0 to 10, 67.5 to 10, 67.5 to 10)),
                        Triple("Hanging Leg Raise", MuscleGroup.CORE, listOf(0.0 to 12, 0.0 to 12, 0.0 to 12))
                    )
                )

                SampleWorkoutPack.ARMS_AND_DELTS -> listOf(
                    Triple(0L, "3D Shoulders & Arms", 48L) to listOf(
                        Triple("Standing Military Press", MuscleGroup.SHOULDERS, listOf(45.0 to 8, 47.5 to 8, 47.5 to 8)),
                        Triple("Side Lateral Raise", MuscleGroup.SHOULDERS, listOf(10.0 to 15, 12.5 to 14, 12.5 to 13, 12.5 to 12)),
                        Triple("Face Pull", MuscleGroup.SHOULDERS, listOf(25.0 to 15, 27.5 to 15, 27.5 to 15)),
                        Triple("EZ-Bar Curl", MuscleGroup.ARMS, listOf(32.5 to 10, 35.0 to 10, 35.0 to 9)),
                        Triple("Hammer Curls", MuscleGroup.ARMS, listOf(15.0 to 12, 17.5 to 12, 17.5 to 10)),
                        Triple("Lying Triceps Press", MuscleGroup.ARMS, listOf(30.0 to 10, 32.5 to 10, 32.5 to 10)),
                        Triple("Triceps Pushdown", MuscleGroup.ARMS, listOf(30.0 to 15, 32.5 to 14, 32.5 to 12))
                    ),
                    Triple(3L, "Upper Pump & Gun Show", 50L) to listOf(
                        Triple("Close-Grip Barbell Bench Press", MuscleGroup.ARMS, listOf(70.0 to 8, 72.5 to 8, 72.5 to 8)),
                        Triple("Chin-Up", MuscleGroup.BACK, listOf(0.0 to 10, 0.0 to 9, 0.0 to 8)),
                        Triple("Dumbbell Bicep Curl", MuscleGroup.ARMS, listOf(15.0 to 12, 15.0 to 12, 15.0 to 12)),
                        Triple("Dips - Triceps Version", MuscleGroup.ARMS, listOf(0.0 to 12, 0.0 to 12, 0.0 to 12))
                    )
                )
            }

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
            val sets = entries.flatMapIndexed { exIdx, (exName, group, specs) ->
                specs.mapIndexed { idx, (w, r) ->
                    ExerciseSetEntity(
                        workoutId = workoutId,
                        exerciseName = exName,
                        muscleGroup = group.name,
                        setNumber = idx + 1,
                        reps = r,
                        weightKg = w,
                        exerciseOrder = exIdx,
                        isCompleted = true,
                        completedAtEpochMs = startMs + durSec * 1000L
                    )
                }
            }
            dao.insertSets(sets)
        }
    }
}
