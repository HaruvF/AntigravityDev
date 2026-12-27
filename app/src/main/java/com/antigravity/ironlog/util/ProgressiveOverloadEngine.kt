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
    DELOAD_CHECK("LOCK IN"),
    RPE11_FAILURE("RPE 11 // FAILURE")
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
    val backOffReps: Int? = null,
    val isRpe11Mode: Boolean = false,
    val priorityScore: Int = 50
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
     * then canonical deduplicator / order-independent token matching so template/catalog names
     * match imported workout history seamlessly.
     */
    fun findSuggestionFor(
        exerciseName: String,
        suggestions: List<OverloadSuggestion>
    ): OverloadSuggestion? {
        if (suggestions.isEmpty()) return null
        suggestions.firstOrNull { it.exerciseName.equals(exerciseName, ignoreCase = true) }
            ?.let { return it }

        val targetCanonical = ExerciseDeduplicator.canonicalKey(exerciseName)
        if (targetCanonical.isNotEmpty()) {
            suggestions.firstOrNull { ExerciseDeduplicator.canonicalKey(it.exerciseName) == targetCanonical }
                ?.let { return it }
        }

        val targetTokens = normalizeExerciseTokens(exerciseName)
        if (targetTokens.isEmpty()) return null

        suggestions.firstOrNull { normalizeExerciseTokens(it.exerciseName) == targetTokens }
            ?.let { return it }

        // Never borrow a plateau from a different equipment variation.
        return null
    }

    /**
     * Smart progressive overload coach.
     * - Anchors next target weight/reps strictly on the LAST time you performed the exercise
     *   (never on an older all-time PR).
     * - Uses recent multi-session history (up to last 3 sessions) to detect plateaus/stalls,
     *   within-session fatigue drop-offs, and >14-day layoffs so recommendations are genuinely smart.
     * - When [rpe11Mode] is active (unlocked at >= 1 Platinum trophy), cranks intensity to
     *   maximum — pushing every working set to true failure / beyond-failure techniques.
     */
    fun generateSuggestions(
        completedWorkouts: List<WorkoutWithSets>,
        catalogLookup: Map<String, ExerciseCatalogEntity> = emptyMap(),
        weightUnit: WeightUnit = WeightUnit.KG,
        limit: Int = Int.MAX_VALUE,
        rpe11Mode: Boolean = false,
        nowEpochMs: Long = System.currentTimeMillis()
    ): List<OverloadSuggestion> {
        data class ExerciseSessionSnapshot(
            val startedAt: Long,
            val muscleGroup: MuscleGroup,
            val workingWeightKg: Double,
            val workingTotalReps: Int,
            val workingVolume: Double,
            val workingAvgReps: Int,
            val workingMaxReps: Int,
            val workingMinReps: Int,
            val workingSetCount: Int,
            val constrained: Boolean,
            val avgRpe: Double?
        )

        val historyByExercise = LinkedHashMap<String, MutableList<ExerciseSessionSnapshot>>()

        OutlierFilter.cleanWorkouts(completedWorkouts)
            .sortedByDescending { it.workout.startedAtEpochMs }
            .forEach { workout ->
                workout.completedSets
                    .filter { it.tags and LiftingMath.VARIATIONS == 0 && !LiftingMath.assisted(it.exerciseName) }
                    .groupBy { it.exerciseName }
                    .forEach { (exerciseName, sets) ->
                        val bucket = historyByExercise.getOrPut(exerciseName) { mutableListOf() }
                        if (bucket.size >= 3) return@forEach // Keep up to last 3 sessions for smart trend detection

                        val valid = sets.filter { it.reps > 0 && it.weightKg.isFinite() }
                        val topWeight = valid.maxOfOrNull { it.weightKg } ?: 0.0
                        val workingSets = if (topWeight > 0.0) {
                            valid.filter { it.weightKg >= topWeight * 0.90 }
                        } else valid.ifEmpty { sets }
                        val avgReps = workingSets.map { it.reps }.average().roundToInt().coerceAtLeast(1)
                        val maxReps = workingSets.maxOf { it.reps }
                        val minReps = workingSets.minOf { it.reps }
                        val rpes = workingSets.mapNotNull { it.rpe }
                        val avgRpe = if (rpes.isNotEmpty()) rpes.average() else null
                        val group = MuscleGroup.fromNameOrDefault(sets.first().muscleGroup)

                        bucket.add(
                            ExerciseSessionSnapshot(
                                startedAt = workout.workout.startedAtEpochMs,
                                muscleGroup = group,
                                workingWeightKg = topWeight,
                                workingTotalReps = workingSets.sumOf { it.reps },
                                workingVolume = workingSets.sumOf { it.weightKg * it.reps },
                                workingAvgReps = avgReps,
                                workingMaxReps = maxReps,
                                workingMinReps = minReps,
                                workingSetCount = workingSets.size,
                                constrained = sets.any { it.missedTarget || it.tags and LiftingMath.FAILURE != 0 },
                                avgRpe = avgRpe
                            )
                        )
                    }
            }

        val suggestions = mutableListOf<OverloadSuggestion>()

        // Compare whole working sets so a one-rep gain cannot disappear in a rounded average.
        fun stalled(newer: ExerciseSessionSnapshot, older: ExerciseSessionSnapshot) =
            abs(newer.workingWeightKg - older.workingWeightKg) < 0.001 &&
                newer.workingSetCount == older.workingSetCount &&
                newer.workingTotalReps <= older.workingTotalReps &&
                newer.workingMaxReps <= older.workingMaxReps

        for ((exerciseName, sessions) in historyByExercise) {
            val latest = sessions.first()
            val prev = sessions.getOrNull(1) ?: continue
            if (!stalled(latest, prev) || latest.constrained ||
                latest.workingVolume + 0.0001 < prev.workingVolume ||
                latest.workingTotalReps < prev.workingTotalReps ||
                latest.workingMaxReps < prev.workingMaxReps ||
                latest.workingMinReps < prev.workingMinReps) continue
            val thirdFlatSession = sessions.getOrNull(2)?.let { stalled(prev, it) } == true
            val catalogEntry = catalogLookup[exerciseName.lowercase(Locale.US)]
            val lowerName = exerciseName.lowercase(Locale.US)
            val isCompound = catalogEntry?.isCompound ?: (
                latest.muscleGroup in setOf(MuscleGroup.LEGS, MuscleGroup.BACK, MuscleGroup.CHEST)
                )
            val isHeavyLower = isCompound && (
                lowerName.contains("squat") || lowerName.contains("deadlift") || lowerName.contains("leg press")
                )

            val baseIncrementKg = when {
                isCompound && latest.workingWeightKg >= 20.0 -> 2.5
                else -> 1.25
            }
            val weightUpRepThreshold = if (isCompound) 8 else 10
            val seed = abs(lowerName.hashCode() xor (latest.startedAt / 1000L).toInt())

            val lastWeightStr = weightUnit.format(latest.workingWeightKg)
            val lastSummary = if (latest.workingWeightKg == 0.0) {
                "Last: BW × ${latest.workingAvgReps} (${latest.workingSetCount} sets)"
            } else {
                "Last: $lastWeightStr × ${latest.workingAvgReps} (${latest.workingSetCount} sets)"
            }

            // Smart trend signals from last 2 sessions + intra-session rep spread
            val hadHighFatigueDrop = latest.workingSetCount >= 3 &&
                latest.workingMaxReps >= 6 &&
                (latest.workingMaxReps - latest.workingMinReps) >= 4
            val daysSinceLast = ((nowEpochMs - latest.startedAt) / 86_400_000L).coerceAtLeast(0L)
            val isLongLayoff = daysSinceLast in 18L..365L && latest.workingWeightKg > 0.0
            val easyRpe = latest.avgRpe != null && latest.avgRpe <= 7.0

            val basePriority = (if (isCompound) 70 else 45) +
                (if (thirdFlatSession) 30 else 20) +
                (if (latest.workingAvgReps >= weightUpRepThreshold) 15 else 0)

            // === RPE 11 MODE: ALL-OUT FAILURE PROTOCOL ===
            if (rpe11Mode) {
                val rpe11Sug = buildRpe11Suggestion(
                    exerciseName = exerciseName,
                    muscleGroup = latest.muscleGroup,
                    isCompound = isCompound,
                    isHeavyLower = isHeavyLower,
                    workingWeightKg = latest.workingWeightKg,
                    workingAvgReps = latest.workingAvgReps,
                    workingMaxReps = latest.workingMaxReps,
                    workingSetCount = latest.workingSetCount,
                    lastWeightStr = lastWeightStr,
                    lastSummary = lastSummary,
                    weightUnit = weightUnit,
                    seed = seed,
                    priority = basePriority + 25
                )
                suggestions.add(rpe11Sug)
                continue
            }

            val suggestion = when {
                // 1. Bodyweight movement
                latest.workingWeightKg == 0.0 -> {
                    val targetReps = latest.workingAvgReps + 2
                    val (headline, rationale) = pickVariant(
                        seed,
                        listOf(
                            "Hit $targetReps strict reps × ${latest.workingSetCount} sets." to
                                "$lastSummary. Push past the burn and claim +2 clean reps.",
                            "Own $targetReps controlled reps per set — zero kipping." to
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
                        lastAvgReps = latest.workingAvgReps,
                        priorityScore = basePriority
                    )
                }

                // 2. Smart Layoff Re-Entry (> 18 days off on this lift) -> lock in load cleanly
                isLongLayoff && latest.workingAvgReps < weightUpRepThreshold -> {
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.DELOAD_CHECK,
                        headline = "Re-groove $lastWeightStr × ${latest.workingAvgReps} crisp reps (${daysSinceLast}d gap).",
                        rationale = "$lastSummary. Been $daysSinceLast days — match your load with sharp technique, then push up next session.",
                        lastSummary = lastSummary,
                        suggestedWeightKg = latest.workingWeightKg,
                        suggestedReps = latest.workingAvgReps,
                        suggestedSets = latest.workingSetCount,
                        lastWeightKg = latest.workingWeightKg,
                        lastAvgReps = latest.workingAvgReps,
                        priorityScore = basePriority + 5
                    )
                }

                // 3. Smart Plateau Breaker (stalled 2+ consecutive sessions at same weight/reps)
                latest.workingAvgReps < weightUpRepThreshold && isCompound && latest.workingWeightKg >= 40.0 && latest.workingSetCount >= 3 -> {
                    val topWeight = roundToPlateStep(latest.workingWeightKg + baseIncrementKg)
                    val backOffWeight = roundToPlateStep(latest.workingWeightKg * 0.90)
                    val topReps = (latest.workingAvgReps - 1).coerceAtLeast(3)
                    val backOffReps = latest.workingAvgReps + 1
                    val topStr = weightUnit.format(topWeight)
                    val backOffStr = weightUnit.format(backOffWeight)
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.TOP_SET_BACKOFF,
                        headline = "Plateau breaker: 1 heavy top set $topStr × $topReps, then back off to $backOffStr × $backOffReps.",
                        rationale = "$lastSummary (flat 2 sessions). Over-reach on set 1 to spark adaptation, then accumulate clean volume.",
                        lastSummary = lastSummary,
                        suggestedWeightKg = topWeight,
                        suggestedReps = topReps,
                        suggestedSets = latest.workingSetCount,
                        lastWeightKg = latest.workingWeightKg,
                        lastAvgReps = latest.workingAvgReps,
                        backOffWeightKg = backOffWeight,
                        backOffReps = backOffReps,
                        priorityScore = basePriority + 20
                    )
                }

                !isCompound && latest.workingSetCount >= 3 && latest.workingAvgReps < weightUpRepThreshold -> {
                    val targetReps = latest.workingAvgReps + 2
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.AMRAP_FINISHER,
                        headline = "Stall breaker: match $lastWeightStr, then push final set to $targetReps+ AMRAP.",
                        rationale = "$lastSummary (flat 2 sessions). Take the last set all the way to failure with 2-sec eccentrics to force growth.",
                        lastSummary = lastSummary,
                        suggestedWeightKg = latest.workingWeightKg,
                        suggestedReps = targetReps,
                        suggestedSets = latest.workingSetCount,
                        lastWeightKg = latest.workingWeightKg,
                        lastAvgReps = latest.workingAvgReps,
                        priorityScore = basePriority + 15
                    )
                }

                // 4. Cleared rep ceiling OR low RPE -> Load Up heavier plates!
                latest.workingAvgReps >= weightUpRepThreshold ||
                    (latest.workingMaxReps >= weightUpRepThreshold + 2 && latest.workingSetCount >= 3) ||
                    (easyRpe && latest.workingAvgReps >= weightUpRepThreshold - 2) -> {
                    val nextWeight = roundToPlateStep(latest.workingWeightKg + baseIncrementKg)
                    val targetReps = if (isCompound) {
                        (latest.workingAvgReps - 2).coerceIn(5, 8)
                    } else {
                        (latest.workingAvgReps - 2).coerceIn(8, 12)
                    }
                    val nextStr = weightUnit.format(nextWeight)
                    val incStr = weightUnit.format(baseIncrementKg)
                    val rpeHint = if (easyRpe) " (last RPE %.1f had reps in reserve)".format(latest.avgRpe) else ""
                    val (headline, rationale) = pickVariant(
                        seed,
                        listOf(
                            "Next workout you're hitting $nextStr × $targetReps. No excuses." to
                                "$lastSummary$rpeHint. You outgrew $lastWeightStr — slap +$incStr on and move it.",
                            "Load $nextStr and bury $targetReps clean reps." to
                                "$lastSummary$rpeHint. Time to graduate weight — add +$incStr and command every rep.",
                            "Step up to $nextStr × $targetReps — earn the new floor." to
                                "$lastSummary$rpeHint. You owned the rep cap; bump +$incStr and build strength.",
                            "Throw +$incStr on the bar: $nextStr × $targetReps today." to
                                "$lastSummary$rpeHint. Stay tight on the eccentric and explode out of the bottom.",
                            "Upgrade to $nextStr for $targetReps savage reps." to
                                "$lastSummary$rpeHint. Last session was too light — make $nextStr your new normal."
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
                        lastAvgReps = latest.workingAvgReps,
                        priorityScore = basePriority + 15
                    )
                }

                // 5. High fatigue drop-off across sets last session -> consolidate reps + rest longer
                hadHighFatigueDrop -> {
                    val targetReps = (latest.workingAvgReps + 1).coerceAtMost(latest.workingMaxReps)
                    OverloadSuggestion(
                        exerciseName = exerciseName,
                        muscleGroup = latest.muscleGroup,
                        actionType = SuggestionActionType.DELOAD_CHECK,
                        headline = "Consolidate $lastWeightStr × $targetReps across all ${latest.workingSetCount} sets (+30s rest).",
                        rationale = "$lastSummary (reps dropped ${latest.workingMaxReps}→${latest.workingMinReps}). Add 30s rest so every set stays strong before loading up.",
                        lastSummary = lastSummary,
                        suggestedWeightKg = latest.workingWeightKg,
                        suggestedReps = targetReps,
                        suggestedSets = latest.workingSetCount,
                        lastWeightKg = latest.workingWeightKg,
                        lastAvgReps = latest.workingAvgReps,
                        priorityScore = basePriority + 8
                    )
                }

                // 6. Heavy compound in strength zone (3-5 reps, 3+ sets, >= 50 kg) -> Top Set + Back-Off wave
                isCompound && latest.workingWeightKg >= 50.0 && latest.workingSetCount >= 3 &&
                    latest.workingAvgReps in 3..5 && seed % 2 == 0 -> {
                    val topWeight = roundToPlateStep(latest.workingWeightKg + baseIncrementKg)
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
                        backOffReps = topReps + 2,
                        priorityScore = basePriority + 12
                    )
                }

                // 7. Low working volume (1-2 working sets) -> Add a full working set!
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
                        lastAvgReps = latest.workingAvgReps,
                        priorityScore = basePriority
                    )
                }

                // 8. Isolation with 4+ working sets at 8-9 reps -> AMRAP Finisher variation!
                !isCompound && latest.workingSetCount >= 4 && latest.workingAvgReps in 8..9 -> {
                    val targetReps = latest.workingAvgReps + 2
                    val (headline, rationale) = pickVariant(
                        seed,
                        listOf(
                            "Match $lastWeightStr × ${latest.workingAvgReps}, then take the final set to $targetReps+ AMRAP." to
                                "$lastSummary. Empty the tank on set #${latest.workingSetCount} — earn the weight jump.",
                            "Hold $lastWeightStr and blow past $targetReps reps on your finisher set." to
                                "$lastSummary. Strict control early, full RPE 10 squeeze on the final set."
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
                        lastAvgReps = latest.workingAvgReps,
                        priorityScore = basePriority
                    )
                }

                // 9. Pause / Tempo overload variation on select 3+ set isolations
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
                        lastAvgReps = latest.workingAvgReps,
                        priorityScore = basePriority
                    )
                }

                // 10. Default: Beat last session by +1 rep at the same working weight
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
                        lastAvgReps = latest.workingAvgReps,
                        priorityScore = basePriority
                    )
                }
            }

            suggestions.add(suggestion)
        }

        return suggestions.take(limit)
    }

    /**
     * Unlocked Platinum-tier RPE 11 MODE: ruthless failure-every-set overload targets.
     */
    private fun buildRpe11Suggestion(
        exerciseName: String,
        muscleGroup: MuscleGroup,
        isCompound: Boolean,
        isHeavyLower: Boolean,
        workingWeightKg: Double,
        workingAvgReps: Int,
        workingMaxReps: Int,
        workingSetCount: Int,
        lastWeightStr: String,
        lastSummary: String,
        weightUnit: WeightUnit,
        seed: Int,
        priority: Int
    ): OverloadSuggestion {
        if (workingWeightKg == 0.0) {
            val targetReps = workingAvgReps + 3
            return OverloadSuggestion(
                exerciseName = exerciseName,
                muscleGroup = muscleGroup,
                actionType = SuggestionActionType.RPE11_FAILURE,
                headline = "RPE 11: $targetReps+ reps to TRUE FAILURE every set + 3 forced partials.",
                rationale = "$lastSummary. Don't stop when it burns — stop when the muscle physically locks out.",
                lastSummary = lastSummary,
                suggestedWeightKg = 0.0,
                suggestedReps = targetReps,
                suggestedSets = workingSetCount.coerceAtLeast(3),
                lastWeightKg = 0.0,
                lastAvgReps = workingAvgReps,
                isRpe11Mode = true,
                priorityScore = priority
            )
        }

        val aggressiveJump = when {
            isHeavyLower && workingWeightKg >= 80.0 -> 5.0
            isCompound -> 2.5
            workingWeightKg >= 20.0 -> 2.5
            else -> 1.25
        }
        val shouldBumpWeight = workingAvgReps >= (if (isCompound) 5 else 8) || workingMaxReps >= 8
        val targetWeight = if (shouldBumpWeight) {
            roundToPlateStep(workingWeightKg + aggressiveJump)
        } else {
            workingWeightKg
        }
        val targetReps = if (shouldBumpWeight) {
            workingAvgReps.coerceAtLeast(if (isCompound) 4 else 8)
        } else {
            workingAvgReps + 2
        }
        val dropWeight = roundToPlateStep((targetWeight * 0.75).coerceAtLeast(1.25))
        val targetStr = weightUnit.format(targetWeight)
        val dropStr = weightUnit.format(dropWeight)

        val (headline, rationale) = pickVariant(
            seed,
            listOf(
                "RPE 11: Load $targetStr × $targetReps+ — take EVERY set to absolute failure." to
                    "$lastSummary. Zero reps in reserve. On your final set, rest-pause 15s and squeeze 3 more.",
                "RPE 11: Attack $targetStr × $targetReps+ to mechanical failure, then drop to $dropStr to burn out." to
                    "$lastSummary. Go war-mode on every set — fight through the sticking point until you can't move it.",
                "RPE 11: Crush $targetStr × $targetReps+ EVERY SET to failure + lengthened partials." to
                    "$lastSummary. Leave the gym empty. Full intensity, full stretch, zero mercy."
            )
        )

        return OverloadSuggestion(
            exerciseName = exerciseName,
            muscleGroup = muscleGroup,
            actionType = SuggestionActionType.RPE11_FAILURE,
            headline = headline,
            rationale = rationale,
            lastSummary = lastSummary,
            suggestedWeightKg = targetWeight,
            suggestedReps = targetReps,
            suggestedSets = workingSetCount.coerceAtLeast(3),
            lastWeightKg = workingWeightKg,
            lastAvgReps = workingAvgReps,
            backOffWeightKg = dropWeight,
            backOffReps = targetReps + 4,
            isRpe11Mode = true,
            priorityScore = priority
        )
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
