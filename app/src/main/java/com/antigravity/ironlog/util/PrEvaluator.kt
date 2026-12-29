package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets

/** Lifetime records. Chart windows never change the baseline for a badge. */
object PrEvaluator {
    private const val EPS = 0.0001

    // One accumulator per lift and variation. Each set competes only against earlier performances.
    private class Best {
        var estimate = 0.0
        var volume = 0.0
        var lastLoad = 0.0
        val loads = mutableMapOf<Int, Double>()

        fun snapshot()=Best().also {
            it.estimate=estimate
            it.volume=volume
            it.lastLoad=lastLoad
            it.loads.putAll(loads)
        }

        fun observe(s: ExerciseSetEntity, value: Double): StrengthAnalytics.Records {
            if (OutlierFilter.isExtremeFirstSetTypo(s) ||
                (lastLoad > 0 && s.weightKg - lastLoad > OutlierFilter.MAX_WEIGHT_JUMP_KG))
                return StrengthAnalytics.Records(0, 0.0, 0.0)
            lastLoad = s.weightKg
            val previous = estimate
            val tonnage = s.weightKg * s.reps
            val beaten = previous > 0 && loads.none { (reps, kg) -> reps >= s.reps && kg + EPS >= s.weightKg }
            val mask = if (!beaten) 0 else
                (if (value > previous + EPS) 1 else 0) or
                (if (s.reps <= 12) 2 else 0) or
                (if (tonnage > volume + EPS) 4 else 0)
            estimate = maxOf(estimate, value)
            volume = maxOf(volume, tonnage)
            loads[s.reps] = maxOf(loads[s.reps] ?: 0.0, s.weightKg)
            return StrengthAnalytics.Records(mask, if (mask and 1 != 0) value - previous else 0.0, value)
        }
    }

    class Index(private val formula: String) {
        private val lifts = mutableMapOf<Pair<String, Int>, Best>()
        private val keys = mutableMapOf<String, String>()

        fun forLift(name:String):Index {
            val key=StatsCalculator.profileKey(name)
            return Index(formula).also { copy ->
                for(variation in listOf(0,8,16,24)){
                    val id=key to variation
                    lifts[id]?.let { copy.lifts[id]=it.snapshot() }
                }
            }
        }

        fun add(s: ExerciseSetEntity): StrengthAnalytics.Records {
            val estimate = if (s.isCompleted) LiftingMath.estimate(s, formula) else 0.0
            if (estimate <= 0) return StrengthAnalytics.Records(0, 0.0, 0.0)
            val key = keys.getOrPut(s.exerciseName) { StatsCalculator.profileKey(s.exerciseName) }
            return lifts.getOrPut(key to (s.tags and LiftingMath.VARIATIONS)) { Best() }.observe(s, estimate)
        }

        fun rate(row: ExerciseSetEntity): ExerciseSetEntity {
            val result = add(row)
            return row.copy(isPr = result.mask != 0, prMask = result.mask, prDelta = result.delta)
        }
    }

    // Rebuild the presentation without rewriting the user's historical flags or raw performances.
    fun history(workouts: List<WorkoutWithSets>, formula: String): List<WorkoutWithSets> {
        val index = Index(formula)
        return workouts.sortedWith(compareBy({ it.workout.startedAtEpochMs }, { it.workout.id })).map { workout ->
            val rated = workout.sets.sortedWith(compareBy({ it.completedAtEpochMs ?: Long.MAX_VALUE },
                { it.exerciseOrder }, { it.setNumber }, { it.id })).map(index::rate)
            workout.copy(sets = rated.sortedWith(compareBy({ it.exerciseOrder }, { it.setNumber }, { it.id })))
        }.asReversed()
    }

    fun isSetNewPr(candidate: ExerciseSetEntity, completedWorkouts: List<WorkoutWithSets>,
                   earlierCompletedSetsInCurrentWorkout: List<ExerciseSetEntity>, formula: String = "Auto") =
        StrengthAnalytics.records(candidate, completedWorkouts.flatMap { it.completedSets } +
            earlierCompletedSetsInCurrentWorkout, formula).mask != 0
}
