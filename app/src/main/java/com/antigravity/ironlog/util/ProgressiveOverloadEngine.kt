package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.WeightUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class SuggestionActionType(val badge: String) {
    INCREASE_WEIGHT("LOAD UP"),
    TOP_SET_BACKOFF("TOP SET"),
    ADD_REPS("PUSH REPS"),
    ADD_SET("ADD SET"),
    TEMPO_PAUSE("PAUSE / TEMPO"),
    AMRAP_FINISHER("AMRAP FINISH"),
    DELOAD_CHECK("LOCK IN")
}

data class OverloadSuggestion(
    val exerciseName: String,
    val muscleGroup: MuscleGroup,
    val actionType: SuggestionActionType,
    val headline: String,
    val rationale: String,
    val lastSummary: String,
    val suggestedWeightKg: Double,
    val suggestedReps: Int,
    val suggestedSets: Int,
    val lastWeightKg: Double,
    val lastAvgReps: Int,
    val backOffWeightKg: Double? = null,
    val backOffReps: Int? = null
)

object ProgressiveOverloadEngine {

    /**
     * Normalizes an exercise name into order-independent root tokens so e.g.
     * "Barbell Bench Press" matches "Bench Press (Barbell)" and "Pull-Ups" matches "Pull Up".
     */
    fun normalizeExerciseTokens(name: String): Set<String> =
        name.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .split(" ")
            .filter { it.isNotEmpty() }
            .map { token ->
                if (token.endsWith("s") && token.length > 3 && token != "press" && token != "abs") {
                    token.dropLast(1)
                } else {
                    token
                }
            }
            .toSet()

    /**
     * Finds the last-session overload suggestion for an active exercise using exact match first,
     * then order-independent token matching so template/catalog names match imported workout history.
     */
    fun findSuggestionFor(
        exerciseName: String,
        suggestions: List<OverloadSuggestion>
    ): OverloadSuggestion? {
        if (suggestions.isEmpty()) return null
        suggestions.firstOrNull { it.exerciseName.equals(exerciseName, ignoreCase = true) }
            ?.let { return it }

        val targetTokens = normalizeExerciseTokens(exerciseName)
        if (targetTokens.isEmpty()) return null

        // Exact token-set match (e.g. "Barbell Bench Press" <-> "Bench Press (Barbell)")
        suggestions.firstOrNull { normalizeExerciseTokens(it.exerciseName) == targetTokens }
            ?.let { return it }

        // Fallback: core name without generic equipment words if >= 2 tokens match cleanly
        val equipmentWords = setOf("barbell", "dumbbell", "cable", "machine", "smith", "kettlebell", "band", "bodyweight")
        val targetCore = targetTokens - equipmentWords
        if (targetCore.size >= 2) {
            suggestions.firstOrNull { sug ->
                val sugCore = normalizeExerciseTokens(sug.exerciseName) - equipmentWords
                sugCore == targetCore
            }?.let { return it }
        }
        return null
    }

    /**
     * Aggressive RPE 11 progressive overload coach with rich training & voice variations.
     * Always bases next weight, reps, sets, or intensity technique strictly on the LAST time
     * you performed the exercise (never on an older all-time personal best).
     */
    fun generateSuggestions(
        completedWorkouts: List<WorkoutWithSets>,
        catalogLookup: Map<String, ExerciseCatalogEntity> = emptyMap(),
        weightUnit: WeightUnit = WeightUnit.KG,
        limit: Int = Int.MAX_VALUE
    ): List<OverloadSuggestion> {
        data class LastExerciseSession(
            val startedAt: Long,
            val muscleGroup: MuscleGroup,
            val workingWeightKg: Double,
            val workingAvgReps: Int,
            val workingMaxReps: Int,
            val workingSetCount: Int
        )

        val latestByExercise = LinkedHashMap<String, LastExerciseSession>()

        OutlierFilter.cleanWorkouts(completedWorkouts)
            .sortedByDescending { it.workout.startedAtEpochMs }
            .forEach { workout ->
                workout.completedSets
                    .filter { it.reps > 0 }
                    .groupBy { it.exerciseName }
                    .forEach { (exerciseName, sets) ->
                        // Keep ONLY the most recent completed session for this exercise
                        if (latestByExercise.containsKey(exerciseName)) return@forEach

                        val topWeight = sets.maxOf { it.weightKg }
                        // Focus on working sets at/near the session's top load so warmups don't skew reps
                        val workingSets = if (topWeight > 0.0) {
                            sets.filter { it.weightKg >= topWeight * 0.90 }.ifEmpty { sets }
                        } else {
                            sets
                        }
                        val avgReps = workingSets.map { it.reps }.average().roundToInt().coerceAtLeast(1)
                        val maxReps = workingSets.maxOf { it.reps }
                        val group = MuscleGroup.fromNameOrDefault(sets.first().muscleGroup)

                        latestByExercise[exerciseName] = LastExerciseSession(
                            startedAt = workout.workout.startedAtEpochMs,
                            muscleGroup = group,
                            workingWeightKg = topWeight,
                            workingAvgReps = avgReps,
                            workingMaxReps = maxReps,
                            workingSetCount = workingSets.size
                        )
                    }
            }

        val suggestions = mutableListOf<OverloadSuggestion>()

        for ((exerciseName, latest) in latestByExercise) {
            val catalogEntry = catalogLookup[exerciseName.lowercase(Locale.US)]
            val isCompound = catalogEntry?.isCompound ?: (
                latest.muscleGroup in setOf(MuscleGroup.LEGS, MuscleGroup.BACK, MuscleGroup.CHEST)
                )
            val incrementKg = if (isCompound && latest.workingWeightKg >= 20.0) 2.5 else 1.25
            val weightUpRepThreshold = if (isCompound) 8 else 10
            val seed = abs(exerciseName.lowercase(Locale.US).hashCode() xor (latest.startedAt / 1000L).toInt())

            val lastWeightStr = weightUnit.format(latest.workingWeightKg)
            val lastSummary = if (latest.workingWeightKg == 0.0) {
                "Last: BW × ${latest.workingAvgReps} (${latest.workingSetCount} sets)"
            } else {
                "Last: $lastWeightStr × ${latest.workingAvgReps} (${latest.workingSetCount} sets)"
            }

            val suggestion = when {
                // 1. Bodyweight movement
                latest.workingWeightKg == 0.0 -> {
                    val targetReps = latest.workingAvgReps + 2
                    val (headline, rationale) = pickVariant(
                        seed,
                        listOf(
                            "Next workout you're hitting $targetReps reps × ${latest.workingSetCount} sets." to
                                "$lastSummary. Push past the burn and claim +2 clean reps.",
                            "Own $targetReps strict reps per set — zero kipping." to
                                "$lastSummary. Full lockout, slow lowering, beat last session by +2.",
                            "Attack $targetReps reps every set until gravity quits." to
                                "$lastSummary. Add +2 reps or strap on weight once you clear 15."
                        )
                    )
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.ADD_REPS,
                        headline = headline,
                        rationale = rationale,
                        lastSummary = lastSummary,
                        suggestedWeightKg = 0.0,
                        suggestedReps = targetReps,
                        suggestedSets = latest.workingSetCount,
                        lastWeightKg = 0.0,
                        lastAvgReps = latest.workingAvgReps
                    )
                }

                // 2. Cleared rep ceiling -> Load Up heavier plates!
                latest.workingAvgReps >= weightUpRepThreshold ||
                    (latest.workingMaxReps >= weightUpRepThreshold + 2 && latest.workingSetCount >= 3) -> {
                    val nextWeight = roundToPlateStep(latest.workingWeightKg + incrementKg)
                    val targetReps = if (isCompound) {
                        (latest.workingAvgReps - 2).coerceIn(5, 8)
                    } else {
                        (latest.workingAvgReps - 2).coerceIn(8, 12)
                    }
                    val nextStr = weightUnit.format(nextWeight)
                    val incStr = weightUnit.format(incrementKg)
                    val (headline, rationale) = pickVariant(
                        seed,
                        listOf(
                            "Next workout you're hitting $nextStr × $targetReps. No excuses." to
                                "$lastSummary. You outgrew $lastWeightStr — slap +$incStr on and move it.",
                            "Load $nextStr and bury $targetReps clean reps." to
                                "$lastSummary. Time to graduate weight — add +$incStr and command every rep.",
                            "Step up to $nextStr × $targetReps — earn the new floor." to
                                "$lastSummary. You owned the rep cap; bump +$incStr and build strength.",
                            "Throw +$incStr on the bar: $nextStr × $targetReps today." to
                                "$lastSummary. Stay tight on the eccentric and explode out of the bottom.",
                            "Upgrade to $nextStr for $targetReps savage reps." to
                                "$lastSummary. Last session was too light — make $nextStr your new normal."
                        )
                    )
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.INCREASE_WEIGHT,
                        headline = headline,
                        rationale = rationale,
                        lastSummary = lastSummary,
                        suggestedWeightKg = nextWeight,
                        suggestedReps = targetReps,
                        suggestedSets = latest.workingSetCount,
                        lastWeightKg = latest.workingWeightKg,
                        lastAvgReps = latest.workingAvgReps
                    )
                }

                // 3. Heavy compound in strength zone (3-5 reps, 3+ sets, >= 50 kg) -> Top Set + Back-Off variation!
                isCompound && latest.workingWeightKg >= 50.0 && latest.workingSetCount >= 3 &&
                    latest.workingAvgReps in 3..5 && seed % 2 == 0 -> {
                    val topWeight = roundToPlateStep(latest.workingWeightKg + incrementKg)
                    val backOffWeight = roundToPlateStep(latest.workingWeightKg * 0.90)
                    val topReps = latest.workingAvgReps
                    val topStr = weightUnit.format(topWeight)
                    val backOffStr = weightUnit.format(backOffWeight)
                    val (headline, rationale) = pickVariant(
                        seed / 2,
                        listOf(
                            "1 heavy top set at $topStr × $topReps, then back off to $backOffStr × ${topReps + 2}." to
                                "$lastSummary. Peak neural drive on set 1, then stack clean volume.",
                            "Attack a $topStr × $topReps top set — follow with ${latest.workingSetCount - 1} sets at $backOffStr." to
                                "$lastSummary. Heavy top-set + back-off wave breaks strength plateaus fast.",
                            "Send set 1 at $topStr × $topReps, drop to $backOffStr for crisp back-off reps." to
                                "$lastSummary. High-tension opener followed by hypertrophy back-off work."
                        )
                    )
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.TOP_SET_BACKOFF,
                        headline = headline,
                        rationale = rationale,
                        lastSummary = lastSummary,
                        suggestedWeightKg = topWeight,
                        suggestedReps = topReps,
                        suggestedSets = latest.workingSetCount,
                        lastWeightKg = latest.workingWeightKg,
                        lastAvgReps = latest.workingAvgReps,
                        backOffWeightKg = backOffWeight,
                        backOffReps = topReps + 2
                    )
                }

                // 4. Low working volume (1-2 working sets) -> Add a full working set!
                latest.workingSetCount <= 2 -> {
                    val nextSets = latest.workingSetCount + 1
                    val (headline, rationale) = pickVariant(
                        seed,
                        listOf(
                            "Next workout you're hitting $nextSets full sets at $lastWeightStr × ${latest.workingAvgReps}." to
                                "$lastSummary. Add 1 working set to build real work capacity.",
                            "Expand to $nextSets working sets of $lastWeightStr × ${latest.workingAvgReps}." to
                                "$lastSummary. ${latest.workingSetCount} sets left gains on the table — earn set #$nextSets.",
                            "Lock in $nextSets straight sets at $lastWeightStr × ${latest.workingAvgReps}." to
                                "$lastSummary. Match last session's load and stack an extra working set."
                        )
                    )
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.ADD_SET,
                        headline = headline,
                        rationale = rationale,
                        lastSummary = lastSummary,
                        suggestedWeightKg = latest.workingWeightKg,
                        suggestedReps = latest.workingAvgReps,
                        suggestedSets = nextSets,
                        lastWeightKg = latest.workingWeightKg,
                        lastAvgReps = latest.workingAvgReps
                    )
                }

                // 5. Isolation with 4+ working sets at 8-9 reps -> AMRAP Finisher variation!
                !isCompound && latest.workingSetCount >= 4 && latest.workingAvgReps in 8..9 -> {
                    val targetReps = latest.workingAvgReps + 2
                    val (headline, rationale) = pickVariant(
                        seed,
                        listOf(
                            "Match $lastWeightStr × ${latest.workingAvgReps}, then take the final set to $targetReps+ AMRAP." to
                                "$lastSummary. Empty the tank on set #${latest.workingSetCount} — earn the weight jump.",
                            "Hold $lastWeightStr and blow past $targetReps reps on your finisher set." to
                                "$lastSummary. Strict control early, full RPE 11 squeeze on the final set."
                        )
                    )
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.AMRAP_FINISHER,
                        headline = headline,
                        rationale = rationale,
                        lastSummary = lastSummary,
                        suggestedWeightKg = latest.workingWeightKg,
                        suggestedReps = targetReps,
                        suggestedSets = latest.workingSetCount,
                        lastWeightKg = latest.workingWeightKg,
                        lastAvgReps = latest.workingAvgReps
                    )
                }

                // 6. Pause / Tempo overload variation on select 3+ set lifts (mid-rep range)
                !isCompound && latest.workingSetCount >= 3 && latest.workingAvgReps in 6..8 && seed % 3 == 0 -> {
                    val nextReps = latest.workingAvgReps + 1
                    val (headline, rationale) = pickVariant(
                        seed / 3,
                        listOf(
                            "$lastWeightStr × $nextReps with a 2-sec stretch pause — zero momentum." to
                                "$lastSummary. Slow down the negative and squeeze 1 extra rep.",
                            "Control $lastWeightStr × $nextReps on a 3-sec eccentric tempo." to
                                "$lastSummary. Time under tension turns the same weight into a new stimulus."
                        )
                    )
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.TEMPO_PAUSE,
                        headline = headline,
                        rationale = rationale,
                        lastSummary = lastSummary,
                        suggestedWeightKg = latest.workingWeightKg,
                        suggestedReps = nextReps,
                        suggestedSets = latest.workingSetCount,
                        lastWeightKg = latest.workingWeightKg,
                        lastAvgReps = latest.workingAvgReps
                    )
                }

                // 7. Default: Beat last session by +1 rep at the same working weight
                else -> {
                    val nextReps = latest.workingAvgReps + 1
                    val (headline, rationale) = pickVariant(
                        seed,
                        listOf(
                            "Next workout you're hitting $lastWeightStr × $nextReps reps." to
                                "$lastSummary. Same weight, +1 brutal rep — beat last time.",
                            "Steal +1 rep: $lastWeightStr × $nextReps across all sets." to
                                "$lastSummary. Don't rack the weight until rep #$nextReps is locked out.",
                            "Keep $lastWeightStr on the bar and grind out $nextReps reps." to
                                "$lastSummary. Turn ${latest.workingAvgReps} into $nextReps — one rep closer to loading up.",
                            "Hunt $lastWeightStr × $nextReps today — leave nothing in reserve." to
                                "$lastSummary. Beat your last log by +1 clean rep on every working set.",
                            "Dominate $lastWeightStr for $nextReps reps before bumping weight." to
                                "$lastSummary. Own the extra rep with zero form breakdown."
                        )
                    )
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.ADD_REPS,
                        headline = headline,
                        rationale = rationale,
                        lastSummary = lastSummary,
                        suggestedWeightKg = latest.workingWeightKg,
                        suggestedReps = nextReps,
                        suggestedSets = latest.workingSetCount,
                        lastWeightKg = latest.workingWeightKg,
                        lastAvgReps = latest.workingAvgReps
                    )
                }
            }

            suggestions.add(suggestion)
        }

        return suggestions.take(limit)
    }

    private fun <T> pickVariant(seed: Int, options: List<T>): T {
        return options[abs(seed) % options.size]
    }

    private fun roundToPlateStep(weightKg: Double): Double {
        if (weightKg <= 0.0) return 0.0
        val step = if (weightKg >= 20.0) 2.5 else 1.25
        return ((weightKg / step).roundToInt() * step).coerceAtLeast(1.25)
    }
}
