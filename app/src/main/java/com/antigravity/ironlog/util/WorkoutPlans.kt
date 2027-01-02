package com.antigravity.ironlog.util

import com.antigravity.ironlog.blocks.targetInfo
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutTemplateWithExercises
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.TemplateExerciseDraft
import com.antigravity.ironlog.data.model.TemplateSetPlan

object WorkoutPlans {
    fun accept(row: ExerciseSetEntity, previous: ExerciseSetEntity) =
        row.copy(weightKg = previous.weightKg, reps = previous.reps, targetReps = previous.reps)

    // The DAO supplies newest sessions first. Keep programmed roles separate.
    fun replace(rows: List<ExerciseSetEntity>, name: String, muscle: String,
                history: List<ExerciseSetEntity>): List<ExerciseSetEntity> {
        require(rows.none { it.isCompleted })
        val slots = mutableMapOf<Int, Int>()
        return rows.sortedBy { it.setNumber }.map { row ->
            val role = row.tags and LiftingMath.COMPARISON
            val candidates = history.filter { it.isCompleted && it.exerciseName.equals(name, true) &&
                it.tags and LiftingMath.COMPARISON == role && it.reps > 0 &&
                it.weightKg.isFinite() && !OutlierFilter.isExtremeFirstSetTypo(it) }
            val latest = candidates.takeWhile { it.workoutId == candidates.first().workoutId }
            val index = slots[role] ?: 0
            slots[role] = index + 1
            val target = latest.getOrNull(index) ?: latest.lastOrNull()
            val program=row.targetInfo()
            val load=target?.weightKg ?: 0.0
            val replacement=program?.copy(
                text=program.text.split(" · ").filterIndexed { i,text ->
                    i==0 || text.endsWith(" reps") || text.endsWith(" RIR") || text.startsWith("Rest ") || text in listOf("Pump","Deload")
                }.joinToString(" · "),
                variation=name,plannedKg=load,originalKg=load,reference=null,percent=null,test=false,
                suggestion=null,offerReps=null,stepKg=null,startKg=null,detail="",edited=false)
            row.copy(intent = null, blockTarget=replacement?.encode(), exerciseName = name, muscleGroup = muscle, weightKg = target?.weightKg ?: 0.0,
                reps = program?.plannedReps ?: target?.reps ?: row.reps, targetReps = program?.plannedReps ?: target?.reps, rpe = null, tags = role,
                notes = if(program!=null)row.notes else "", manualTarget = program!=null,
                originalExercise = row.originalExercise ?: row.exerciseName,
                originalMuscle = row.originalMuscle ?: row.muscleGroup)
        }
    }

    private fun plans(sets: List<ExerciseSetEntity>) =
        sets.sortedWith(compareBy({ it.setNumber }, { it.id })).map { TemplateSetPlan(it.prescription ?: 0, it.weightKg, it.isWarmup, if(it.isWarmup)0 else it.tags and LiftingMath.COMPARISON) }

    // Skipped sets aren't performances. A partially completed session still supersedes an older one.
    fun history(workouts: List<WorkoutWithSets>): Map<String, List<TemplateSetPlan>> = buildMap {
        workouts.filter { it.workout.finishedAtEpochMs != null }
            .sortedWith(compareByDescending<WorkoutWithSets> { it.workout.finishedAtEpochMs }.thenByDescending { it.workout.id })
            .forEach { workout ->
                workout.completedSets.filter { it.durationSeconds==0 && it.prescription!=null }.groupBy { it.exerciseName.lowercase() }.forEach { (key, sets) ->
                    if (key !in this) put(key, plans(sets))
                }
            }
    }

    fun draft(name: String, group: MuscleGroup, sets: List<TemplateSetPlan>): TemplateExerciseDraft =
        if (sets.isEmpty()) TemplateDefaultsHelper.buildDefaultDraft(name, group)
        else TemplateExerciseDraft(name, group, sets.size, sets.last().reps, sets.maxOf { it.weightKg }, sets)

    // Keep unchecked targets in the plan. Completion, PR flags and RPE belong to the log.
    fun drafts(workout: WorkoutWithSets, source: WorkoutTemplateWithExercises? = null) =
        workout.sets
        .sortedWith(compareBy({ it.exerciseOrder }, { it.id }))
        .groupBy { it.exerciseOrder to (if (source != null) it.originalExercise ?: it.exerciseName else it.exerciseName) }
        .values.map { rows ->
            val first = rows.first()
            // Session-only replacements must never write the substitute's targets onto the original lift.
            val original = rows.firstNotNullOfOrNull { it.originalExercise }?.let { name ->
                source?.exercises?.firstOrNull { it.exerciseName == name }
            }
            if (original != null) {
                val targets = TemplateDefaultsHelper.decodeSetPlans(original.setPlanSpec, original.defaultSets,
                    original.defaultReps, original.defaultWeightKg)
                draft(original.exerciseName, MuscleGroup.fromNameOrDefault(original.muscleGroup), targets)
                    .copy(notes = original.notes, linkGroup = original.linkGroup)
            } else {
                draft(first.exerciseName, MuscleGroup.fromNameOrDefault(first.muscleGroup), plans(rows))
                    .copy(linkGroup = first.supersetGroupId, notes = source?.exercises?.firstOrNull { it.exerciseName == first.exerciseName }?.notes.orEmpty())
            }
        }

    fun changed(workout: WorkoutWithSets, template: WorkoutTemplateWithExercises): Boolean {
        if (workout.workout.sourceTemplateId != template.template.id) return false
        if (workout.workout.name != template.template.title) return true
        val targets = template.exercises.sortedBy { it.orderIndex }
        val actual = drafts(workout, template)
        return actual.size != targets.size || actual.indices.any { i ->
            val target = targets[i]
            val row = actual[i]
            row.linkGroup != target.linkGroup || row.name != target.exerciseName || row.notes != target.notes ||
                row.muscleGroup != MuscleGroup.fromNameOrDefault(target.muscleGroup) ||
                row.setPlans != TemplateDefaultsHelper.decodeSetPlans(
                    target.setPlanSpec, target.defaultSets, target.defaultReps, target.defaultWeightKg
                )
        }
    }
}
