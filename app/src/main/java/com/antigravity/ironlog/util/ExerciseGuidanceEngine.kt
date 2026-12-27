package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.WeightUnit
import java.util.Locale
import kotlin.math.roundToInt

enum class ExerciseLoadTier(val label: String) {
    HEAVY_COMPOUND("Heavy Compound"),
    MODERATE_COMPOUND("Compound"),
    ISOLATION("Isolation / Small Muscle")
}

data class ExerciseGuidance(
    val tier: ExerciseLoadTier,
    val repRangeLabel: String,
    val lightLoadLabel: String,
    val heavyLoadLabel: String,
    val loadAdvice: String,
    val defaultCues: List<String>,
    val formulaUsed: OneRepMaxFormula
)

object ExerciseGuidanceEngine {

    private val heavyCompoundKeywords = listOf(
        "squat", "deadlift", "bench press", "overhead press", "military press",
        "barbell row", "bent over row", "pendlay", "leg press", "hack squat",
        "romanian deadlift", "rdl", "clean", "snatch", "pull-up", "pull up", "chin-up", "dip"
    )

    private val smallIsolationKeywords = listOf(
        "curl", "bicep", "tricep", "pushdown", "lateral raise", "front raise",
        "rear delt", "reverse fly", "face pull", "fly", "crossover", "calf",
        "forearm", "wrist", "kickback", "skull", "extension", "crunch", "plank", "twist", "leg raise"
    )

    fun buildGuidance(
        exercise: ExerciseCatalogEntity,
        userBodyWeightKg: Double,
        userPr: ExercisePersonalRecord?,
        weightUnit: WeightUnit
    ): ExerciseGuidance {
        val n = exercise.name.lowercase(Locale.US)
        val group = MuscleGroup.fromNameOrDefault(exercise.muscleGroup)
        val formula = StatsCalculator.selectOneRepMaxFormula(exercise.name)

        val tier = when {
            heavyCompoundKeywords.any { n.contains(it) } -> ExerciseLoadTier.HEAVY_COMPOUND
            smallIsolationKeywords.any { n.contains(it) } -> ExerciseLoadTier.ISOLATION
            exercise.isCompound && group in setOf(MuscleGroup.LEGS, MuscleGroup.BACK, MuscleGroup.CHEST) ->
                ExerciseLoadTier.HEAVY_COMPOUND
            exercise.isCompound -> ExerciseLoadTier.MODERATE_COMPOUND
            else -> ExerciseLoadTier.ISOLATION
        }

        val isLateralOrCore = n.contains("lateral raise") || group == MuscleGroup.CORE || n.contains("face pull")

        val repRangeLabel = when (tier) {
            ExerciseLoadTier.HEAVY_COMPOUND -> "3–8 reps"
            ExerciseLoadTier.MODERATE_COMPOUND -> "6–10 reps"
            ExerciseLoadTier.ISOLATION -> if (isLateralOrCore) "10–15 reps" else "8–12 reps"
        }

        val lastWeight = userPr?.lastWeightKg ?: 0.0
        val lastReps = userPr?.lastReps ?: 0
        val lastSession1Rm = userPr?.lastEstimatedOneRepMaxKg
        val (lightKg, heavyKg, basisNote) = if (userPr != null && lastWeight > 0.0 && lastReps > 0) {
            val lastRef = "${weightUnit.format(lastWeight)} × $lastReps"
            val step = plateStep(lastWeight)
            val (rawLight, rawHeavy, note) = when (tier) {
                ExerciseLoadTier.HEAVY_COMPOUND -> {
                    val heavy = if (lastReps >= 6) roundPlate(lastWeight + step) else roundPlate(lastWeight)
                    val light = roundPlate(lastWeight * 0.85)
                    Triple(light, heavy, "Based on your last session ($lastRef • est. 1RM ${weightUnit.format(lastSession1Rm ?: lastWeight)})")
                }
                ExerciseLoadTier.MODERATE_COMPOUND -> {
                    val heavy = if (lastReps >= 9) roundPlate(lastWeight + step) else roundPlate(lastWeight)
                    val light = roundPlate(lastWeight * 0.85)
                    Triple(light, heavy, "Based on your last session ($lastRef • est. 1RM ${weightUnit.format(lastSession1Rm ?: lastWeight)})")
                }
                ExerciseLoadTier.ISOLATION -> {
                    val heavy = if (lastReps >= 12) roundPlate(lastWeight + step) else roundPlate(lastWeight)
                    val light = roundPlate(lastWeight * 0.82)
                    Triple(light, heavy, "Controlled hypertrophy load from your last session ($lastRef)")
                }
            }
            val safeHeavy = if (userPr.allowIncrease) maxOf(rawHeavy, roundPlate(lastWeight)) else lastWeight
            val safeLight = if (rawLight >= safeHeavy) {
                (safeHeavy - step).coerceAtLeast(1.25)
            } else {
                rawLight
            }
            Triple(safeLight, safeHeavy, note)
        } else {
            val bw = userBodyWeightKg.coerceIn(45.0, 140.0)
            val isBodyweightOnly = exercise.equipment.lowercase() in setOf("body only", "bodyweight", "none")
            if (isBodyweightOnly) {
                Triple(0.0, 0.0, "Bodyweight movement — focus on strict full range of motion")
            } else {
                when (tier) {
                    ExerciseLoadTier.HEAVY_COMPOUND -> Triple(
                        roundPlate(bw * 0.55),
                        roundPlate(bw * 0.85),
                        "Starting heavy compound benchmark for ${weightUnit.format(bw)} bodyweight"
                    )
                    ExerciseLoadTier.MODERATE_COMPOUND -> Triple(
                        roundPlate(bw * 0.35),
                        roundPlate(bw * 0.55),
                        "Moderate compound benchmark for ${weightUnit.format(bw)} bodyweight"
                    )
                    ExerciseLoadTier.ISOLATION -> Triple(
                        roundPlate(bw * 0.10),
                        roundPlate(bw * 0.20),
                        "Keep light-to-moderate load with strict tempo (no swinging)"
                    )
                }
            }
        }

        val lightLabel = if (lightKg <= 0.0) "Bodyweight" else weightUnit.format(lightKg)
        val heavyLabel = if (heavyKg <= 0.0) "Weighted" else weightUnit.format(heavyKg)

        val shortBasis = if (userPr != null && lastWeight > 0.0 && lastReps > 0) {
            "Last: ${weightUnit.format(lastWeight)} × $lastReps"
        } else {
            basisNote
        }

        val advice = when (tier) {
            ExerciseLoadTier.HEAVY_COMPOUND ->
                "Heavy compound • 3–8 reps • 2–3 min rest • $shortBasis"
            ExerciseLoadTier.MODERATE_COMPOUND ->
                "Compound • 6–10 reps • 90–120s rest • $shortBasis"
            ExerciseLoadTier.ISOLATION ->
                "Isolation • $repRangeLabel • 60–90s rest • Strict control • $shortBasis"
        }

        val cues = FormCues.forExercise(exercise)

        return ExerciseGuidance(
            tier = tier,
            repRangeLabel = repRangeLabel,
            lightLoadLabel = lightLabel,
            heavyLoadLabel = heavyLabel,
            loadAdvice = advice,
            defaultCues = cues,
            formulaUsed = formula
        )
    }

    private fun plateStep(kg: Double): Double = if (kg >= 20.0) 2.5 else 1.25

    private fun roundPlate(kg: Double): Double {
        if (kg <= 0.0) return 0.0
        val step = plateStep(kg)
        return ((kg / step).roundToInt() * step).coerceAtLeast(1.25)
    }
}
