package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets

/**
 * Sequential outlier filter:
 * - Excludes a set if its weight jumps more than 100 kg above the last performed valid set
 *   for that exercise (e.g. Squat 100kg -> 250kg is excluded; Seated Row 100kg -> 120kg is kept).
 * - Also excludes extreme first-set/rep typos (weight > 500 kg or weighted reps > 100).
 */
object OutlierFilter {

    const val MAX_WEIGHT_JUMP_KG = 100.0

    fun isExtremeFirstSetTypo(set: ExerciseSetEntity): Boolean {
        if (set.weightKg < 0.0 || set.reps < 0) return true
        if (set.weightKg > 500.0) return true
        if (set.weightKg > 0.0 && set.reps > 100) return true
        return false
    }

    fun findOutlierSets(workouts: List<WorkoutWithSets>): Set<ExerciseSetEntity> {
        val outliers = HashSet<ExerciseSetEntity>()

        // Walk chronologically per exercise (oldest workout -> newest, setNumber ascending)
        val orderedSets = workouts
            .sortedBy { it.workout.startedAtEpochMs }
            .flatMap { workout ->
                workout.completedSets
                    .sortedBy { it.setNumber }
                    .map { set -> workout.workout.startedAtEpochMs to set }
            }

        val lastValidWeightByExercise = HashMap<String, Double>()

        for ((_, set) in orderedSets) {
            if (isExtremeFirstSetTypo(set)) {
                outliers.add(set)
                continue
            }

            val key = set.exerciseName.lowercase()
            val prevWeight = lastValidWeightByExercise[key]

            if (prevWeight != null && (set.weightKg - prevWeight) > MAX_WEIGHT_JUMP_KG) {
                // Weight jumped >100 kg above the last performed set -> exclude typo
                outliers.add(set)
            } else if (set.weightKg > 0.0) {
                lastValidWeightByExercise[key] = set.weightKg
            }
        }

        return outliers
    }

    fun cleanWorkouts(workouts: List<WorkoutWithSets>): List<WorkoutWithSets> {
        val outliers = findOutlierSets(workouts)
        if (outliers.isEmpty()) return workouts
        return workouts.map { w ->
            w.copy(sets = w.sets.filterNot { it in outliers })
        }
    }
}
