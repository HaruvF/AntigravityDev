package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.WeightUnit
import kotlin.math.roundToInt

enum class SuggestionActionType(val badge: String) {
    INCREASE_WEIGHT("LOAD UP"),
    ADD_REPS("PUSH REPS"),
    ADD_SET("ADD SETS"),
    DELOAD_CHECK("LOCK IN")
}

data class OverloadSuggestion(
    val exerciseName: String,
    val muscleGroup: MuscleGroup,
    val actionType: SuggestionActionType,
    val headline: String,
    val rationale: String,
    val suggestedWeightKg: Double,
    val suggestedReps: Int,
    val suggestedSets: Int,
    val lastWeightKg: Double,
    val lastAvgReps: Int
)

object ProgressiveOverloadEngine {

    /**
     * Aggressive RPE 11 progressive overload coach.
     * Tells you directly what weight, reps, and sets you're attacking next session.
     */
    fun generateSuggestions(
        completedWorkouts: List<WorkoutWithSets>,
        catalogLookup: Map<String, ExerciseCatalogEntity> = emptyMap(),
        weightUnit: WeightUnit = WeightUnit.KG,
        limit: Int = 8
    ): List<OverloadSuggestion> {
        data class ExerciseSession(
            val startedAt: Long,
            val muscleGroup: MuscleGroup,
            val maxWeightKg: Double,
            val avgReps: Int,
            val maxReps: Int,
            val setCount: Int,
            val topEstimated1RM: Double
        )

        val sessionsByExercise = LinkedHashMap<String, MutableList<ExerciseSession>>()

        OutlierFilter.cleanWorkouts(completedWorkouts)
            .sortedByDescending { it.workout.startedAtEpochMs }
            .forEach { workout ->
                workout.completedSets
                    .filter { it.reps > 0 }
                    .groupBy { it.exerciseName }
                    .forEach { (exerciseName, sets) ->
                        val maxWeight = sets.maxOf { it.weightKg }
                        val avgReps = sets.map { it.reps }.average().roundToInt()
                        val maxReps = sets.maxOf { it.reps }
                        val cat = catalogLookup[exerciseName.lowercase()]
                        val formula = StatsCalculator.selectOneRepMaxFormula(exerciseName, cat)
                        val best1RM = sets.maxOf { StatsCalculator.calculateOneRepMaxKg(it.weightKg, it.reps, formula) }
                        val group = MuscleGroup.fromNameOrDefault(sets.first().muscleGroup)

                        sessionsByExercise.getOrPut(exerciseName) { mutableListOf() }.add(
                            ExerciseSession(
                                startedAt = workout.workout.startedAtEpochMs,
                                muscleGroup = group,
                                maxWeightKg = maxWeight,
                                avgReps = avgReps,
                                maxReps = maxReps,
                                setCount = sets.size,
                                topEstimated1RM = best1RM
                            )
                        )
                    }
            }

        val suggestions = mutableListOf<OverloadSuggestion>()

        for ((exerciseName, history) in sessionsByExercise) {
            val latest = history.firstOrNull() ?: continue
            val prev = history.getOrNull(1)
            val catalogEntry = catalogLookup[exerciseName.lowercase()]
            val isCompound = catalogEntry?.isCompound ?: (
                latest.muscleGroup in setOf(MuscleGroup.LEGS, MuscleGroup.BACK, MuscleGroup.CHEST)
                )
            val incrementKg = if (isCompound && latest.maxWeightKg >= 20.0) 2.5 else 1.25

            val suggestion = when {
                latest.maxWeightKg == 0.0 -> {
                    val targetReps = latest.avgReps + 2
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.ADD_REPS,
                        headline = "Next workout you're hitting $targetReps reps × ${latest.setCount} sets.",
                        rationale = "You averaged ${latest.avgReps} reps last time. Push past failure and claim +2 reps.",
                        suggestedWeightKg = 0.0,
                        suggestedReps = targetReps,
                        suggestedSets = latest.setCount,
                        lastWeightKg = 0.0,
                        lastAvgReps = latest.avgReps
                    )
                }

                prev != null && latest.topEstimated1RM < prev.topEstimated1RM * 0.90 -> {
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.DELOAD_CHECK,
                        headline = "Next workout hold ${weightUnit.format(latest.maxWeightKg)} × ${latest.avgReps} — own every rep.",
                        rationale = "Output dropped >10% last session. Eat, sleep, lock form tight, then smash it.",
                        suggestedWeightKg = latest.maxWeightKg,
                        suggestedReps = latest.avgReps,
                        suggestedSets = latest.setCount,
                        lastWeightKg = latest.maxWeightKg,
                        lastAvgReps = latest.avgReps
                    )
                }

                latest.avgReps >= 10 || (latest.maxReps >= 12 && latest.setCount >= 3) ||
                    (prev != null && latest.maxWeightKg == prev.maxWeightKg && latest.avgReps >= 8) -> {
                    val nextWeight = roundToPlateStep(latest.maxWeightKg + incrementKg)
                    val targetReps = (latest.avgReps - 2).coerceIn(6, 10)
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.INCREASE_WEIGHT,
                        headline = "Next workout you're hitting ${weightUnit.format(nextWeight)} × $targetReps. No excuses.",
                        rationale = "You already crushed ${weightUnit.format(latest.maxWeightKg)} for ${latest.avgReps} reps — slap +${weightUnit.format(incrementKg)} on and move it.",
                        suggestedWeightKg = nextWeight,
                        suggestedReps = targetReps,
                        suggestedSets = latest.setCount,
                        lastWeightKg = latest.maxWeightKg,
                        lastAvgReps = latest.avgReps
                    )
                }

                latest.setCount <= 2 -> {
                    val nextSets = latest.setCount + 1
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.ADD_SET,
                        headline = "Next workout you're hitting $nextSets full sets at ${weightUnit.format(latest.maxWeightKg)} × ${latest.avgReps}.",
                        rationale = "${latest.setCount} sets isn't enough war volume — add a working set and earn the growth.",
                        suggestedWeightKg = latest.maxWeightKg,
                        suggestedReps = latest.avgReps,
                        suggestedSets = nextSets,
                        lastWeightKg = latest.maxWeightKg,
                        lastAvgReps = latest.avgReps
                    )
                }

                else -> {
                    val nextReps = latest.avgReps + 1
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.ADD_REPS,
                        headline = "Next workout you're hitting ${weightUnit.format(latest.maxWeightKg)} × $nextReps reps.",
                        rationale = "Same weight, +1 brutal rep over last time (${latest.avgReps} → $nextReps). Beat yesterday.",
                        suggestedWeightKg = latest.maxWeightKg,
                        suggestedReps = nextReps,
                        suggestedSets = latest.setCount,
                        lastWeightKg = latest.maxWeightKg,
                        lastAvgReps = latest.avgReps
                    )
                }
            }

            suggestions.add(suggestion)
        }

        return suggestions.take(limit)
    }

    private fun roundToPlateStep(weightKg: Double): Double {
        return (weightKg * 4.0).roundToInt() / 4.0
    }
}
