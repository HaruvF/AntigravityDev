package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.WeightUnit

data class ShareRow(val title: String, val load: String, val detail: String)

object ShareSummary {
    fun rows(session: WorkoutWithSets, unit: WeightUnit): List<ShareRow> {
        val working = session.completedSets.sortedWith(compareBy({ it.exerciseOrder }, { it.setNumber }))
        return working.groupBy { it.exerciseName }.flatMap { (name, sets) ->
            val top = sets.filter { it.tags and LiftingMath.TOP != 0 }
                .ifEmpty { listOf(sets.maxWith(compareBy<ExerciseSetEntity> { it.weightKg }.thenBy { it.reps })) }
            sets.filter { it in top || it.isPr }.map { set ->
                val labels = buildList {
                    if (set in top) add("Top set")
                    if (set.isPr && set.prMask == 0) add("PR")
                    addAll(StrengthAnalytics.badges(set.prMask, set.reps))
                    if (set.prDelta > 0) add("+${unit.format(set.prDelta)} e1RM")
                }
                val weight = if (set.weightKg == 0.0) "BW" else unit.format(set.weightKg)
                ShareRow(name, if(set.durationSeconds>0) StatsCalculator.formatDuration(set.durationSeconds.toLong()) else "$weight × ${set.reps}", labels.joinToString("  ·  "))
            }
        }
    }

    fun rotation(session: WorkoutWithSets, history: List<WorkoutWithSets>, length: Int): String {
        if (session.workout.sourceTemplateId == null) return "Free session"
        val index = history.count { it.workout.finishedAtEpochMs != null && it.workout.sourceTemplateId != null &&
            (it.workout.startedAtEpochMs < session.workout.startedAtEpochMs ||
                (it.workout.startedAtEpochMs == session.workout.startedAtEpochMs && it.workout.id < session.workout.id)) }
        val span = length.coerceAtLeast(1)
        return "Cycle ${index / span + 1}  ·  Day ${index % span + 1}"
    }
}
