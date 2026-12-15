package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.PrTimeRange
import java.util.Locale
import kotlin.math.abs

/**
 * Evaluates whether a set is a genuine Personal Record (PR) with strict progression rules:
 * 1. Matching an already-hit weight & reps in the same workout does NOT count as a second PR
 *    (the first set keeps the PR highlight).
 * 2. Increasing weight (or strictly beating prior reps at max weight / 1RM) DOES count as a new PR
 *    while preserving the PR flag on any earlier PR sets in the session or history.
 * 3. Historical PR flags are persisted on ExerciseSetEntity so future PRs never erase past highlights.
 */
object PrEvaluator {

    fun isSetNewPr(
        candidate: ExerciseSetEntity,
        completedWorkouts: List<WorkoutWithSets>,
        earlierCompletedSetsInCurrentWorkout: List<ExerciseSetEntity>,
        catalogEntry: ExerciseCatalogEntity? = null,
        prTimeRange: PrTimeRange = PrTimeRange.ALL_TIME,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (candidate.isWarmup || candidate.weightKg <= 0.0 || candidate.reps <= 0) return false

        val candidateKey = ExerciseDeduplicator.canonicalKey(candidate.exerciseName)
        val cutoffEpochMs: Long? = when (prTimeRange) {
            PrTimeRange.LAST_YEAR -> nowEpochMs - 365L * 86_400_000L
            PrTimeRange.ALL_TIME -> null
        }

        // Prior historical completed sets for this exercise within the selected PR window
        val historySets = completedWorkouts
            .filter { w -> cutoffEpochMs == null || w.workout.startedAtEpochMs >= cutoffEpochMs }
            .flatMap { it.completedSets }
            .filter { s ->
                s.id != candidate.id &&
                    s.weightKg > 0.0 &&
                    s.reps > 0 &&
                    ExerciseDeduplicator.canonicalKey(s.exerciseName) == candidateKey
            }

        // Only celebrate PRs once the user has an established historical record to beat
        if (historySets.isEmpty()) return false

        // Earlier completed sets in THIS workout for the same exercise
        val currentSessionPrior = earlierCompletedSetsInCurrentWorkout.filter { s ->
            s.id != candidate.id &&
                !s.isWarmup && s.isCompleted &&
                s.weightKg > 0.0 &&
                s.reps > 0 &&
                ExerciseDeduplicator.canonicalKey(s.exerciseName) == candidateKey
        }

        // Rule 1: If an earlier set in this workout already hit the exact same weight & reps
        // (or heavier weight with >= reps), do NOT count this repeat as another PR.
        val repeatedSameOrBetterInSession = currentSessionPrior.any { prev ->
            (abs(prev.weightKg - candidate.weightKg) <= 0.01 && prev.reps >= candidate.reps) ||
                (prev.weightKg > candidate.weightKg + 0.01 && prev.reps >= candidate.reps)
        }
        if (repeatedSameOrBetterInSession) return false

        val baseline = historySets + currentSessionPrior
        val formula = StatsCalculator.selectOneRepMaxFormula(candidate.exerciseName, catalogEntry)

        val bestWeight = baseline.maxOf { it.weightKg }
        val bestRepsAtMaxWeight = baseline
            .filter { abs(it.weightKg - bestWeight) <= 0.01 }
            .maxOf { it.reps }
        val best1Rm = baseline.maxOf { StatsCalculator.calculateOneRepMaxKg(it.weightKg, it.reps, formula) }

        val candidate1Rm = StatsCalculator.calculateOneRepMaxKg(candidate.weightKg, candidate.reps, formula)

        // Rule 2: Strictly heavier weight, OR strictly more reps at max weight, OR strictly higher 1RM
        return candidate.weightKg > bestWeight + 0.01 ||
            (abs(candidate.weightKg - bestWeight) <= 0.01 && candidate.reps > bestRepsAtMaxWeight) ||
            (best1Rm > 0.0 && candidate1Rm > best1Rm + 0.25)
    }

    /**
     * Chronologically backfills historical PR set IDs for legacy workouts logged before v2.0.0.
     * Once persisted on ExerciseSetEntity.isPr, historical PRs remain permanently highlighted
     * even when broken in future workouts.
     */
    fun computeChronologicalPrSetIds(
        completedWorkouts: List<WorkoutWithSets>,
        catalogLookup: Map<String, ExerciseCatalogEntity>
    ): Set<Long> {
        val chronological = completedWorkouts.sortedBy { it.workout.startedAtEpochMs }
        val prIds = mutableSetOf<Long>()
        val bestWeightByKey = mutableMapOf<String, Double>()
        val bestRepsAtMaxByKey = mutableMapOf<String, Int>()
        val best1RmByKey = mutableMapOf<String, Double>()
        val seenExercise = mutableSetOf<String>()

        for (session in chronological) {
            val sessionSets = session.completedSets
                .filter { it.weightKg > 0.0 && it.reps > 0 }
                .sortedWith(compareBy<ExerciseSetEntity> { it.exerciseOrder }.thenBy { it.setNumber }.thenBy { it.id })

            val byExercise = sessionSets.groupBy { ExerciseDeduplicator.canonicalKey(it.exerciseName) }
            for ((key, sets) in byExercise) {
                val hadHistoryBeforeSession = key in seenExercise
                val catalogEntry = catalogLookup[sets.first().exerciseName.lowercase(Locale.US)]
                val formula = StatsCalculator.selectOneRepMaxFormula(sets.first().exerciseName, catalogEntry)

                val sessionSeenWeightReps = mutableListOf<Pair<Double, Int>>()
                for (s in sets) {
                    val oneRm = StatsCalculator.calculateOneRepMaxKg(s.weightKg, s.reps, formula)
                    val prevWeight = bestWeightByKey[key] ?: 0.0
                    val prevRepsAtMax = bestRepsAtMaxByKey[key] ?: 0
                    val prev1Rm = best1RmByKey[key] ?: 0.0

                    val repeatedInSession = sessionSeenWeightReps.any { (w, r) ->
                        (abs(w - s.weightKg) <= 0.01 && r >= s.reps) ||
                            (w > s.weightKg + 0.01 && r >= s.reps)
                    }

                    val isNewPr = hadHistoryBeforeSession && !repeatedInSession && (
                        s.weightKg > prevWeight + 0.01 ||
                            (abs(s.weightKg - prevWeight) <= 0.01 && s.reps > prevRepsAtMax) ||
                            (prev1Rm > 0.0 && oneRm > prev1Rm + 0.25)
                        )

                    if (isNewPr) {
                        prIds.add(s.id)
                    }
                    sessionSeenWeightReps.add(s.weightKg to s.reps)

                    if (s.weightKg > prevWeight + 0.01) {
                        bestWeightByKey[key] = s.weightKg
                        bestRepsAtMaxByKey[key] = s.reps
                    } else if (abs(s.weightKg - prevWeight) <= 0.01 && s.reps > prevRepsAtMax) {
                        bestRepsAtMaxByKey[key] = s.reps
                    }
                    if (oneRm > prev1Rm) {
                        best1RmByKey[key] = oneRm
                    }
                }
                seenExercise.add(key)
            }
        }
        return prIds
    }
}
