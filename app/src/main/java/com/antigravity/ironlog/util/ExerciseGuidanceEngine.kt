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
        val formula = StatsCalculator.selectOneRepMaxFormula(exercise.name, exercise)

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

        val lastSession1Rm = userPr?.lastEstimatedOneRepMaxKg
        val (lightKg, heavyKg, basisNote) = if (userPr != null && lastSession1Rm != null && lastSession1Rm > 0.0) {
            val lastRef = "${weightUnit.format(userPr.lastWeightKg)} × ${userPr.lastReps}"
            when (tier) {
                ExerciseLoadTier.HEAVY_COMPOUND -> Triple(
                    roundPlate(lastSession1Rm * 0.72),
                    roundPlate(lastSession1Rm * 0.88),
                    "Based on your last session ($lastRef • est. 1RM ${weightUnit.format(lastSession1Rm)})"
                )
                ExerciseLoadTier.MODERATE_COMPOUND -> Triple(
                    roundPlate(lastSession1Rm * 0.65),
                    roundPlate(lastSession1Rm * 0.80),
                    "Based on your last session ($lastRef • est. 1RM ${weightUnit.format(lastSession1Rm)})"
                )
                ExerciseLoadTier.ISOLATION -> Triple(
                    roundPlate(lastSession1Rm * 0.58),
                    roundPlate(lastSession1Rm * 0.72),
                    "Controlled hypertrophy load from your last session ($lastRef)"
                )
            }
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
        val heavyLabel = if (heavyKg <= 0.0) "Weighted / Tempo" else weightUnit.format(heavyKg)

        val advice = when (tier) {
            ExerciseLoadTier.HEAVY_COMPOUND ->
                "Large compound movement: train heavy in the 3–8 rep range with 2–3 min rest. $basisNote."
            ExerciseLoadTier.MODERATE_COMPOUND ->
                "Multi-joint builder: target 6–10 controlled reps with 90–120s rest. $basisNote."
            ExerciseLoadTier.ISOLATION ->
                "Small muscle / isolation movement: keep weight moderate (avoid ego lifting), focus on full stretch & squeeze in the $repRangeLabel range. $basisNote."
        }

        val cues = exercise.instructions
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { fallbackCuesFor(group, tier) }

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

    private fun fallbackCuesFor(group: MuscleGroup, tier: ExerciseLoadTier): List<String> {
        val coreCue = if (tier == ExerciseLoadTier.HEAVY_COMPOUND) {
            "Brace your core deeply before initiating every rep and keep a neutral spine."
        } else {
            "Anchor your torso and eliminate momentum so the target muscle does 100% of the work."
        }
        val groupCue = when (group) {
            MuscleGroup.CHEST -> "Retract and depress your shoulder blades; lower with a 2-second eccentric."
            MuscleGroup.BACK -> "Drive through your elbows rather than your hands and pause at peak contraction."
            MuscleGroup.LEGS -> "Keep midfoot balance, track knees over toes, and hit full controlled depth."
            MuscleGroup.SHOULDERS -> "Avoid shrugging your traps; lead with elbows and control the lowering phase."
            MuscleGroup.ARMS -> "Pin upper arms in place and squeeze hard at peak flexion/extension."
            MuscleGroup.CORE -> "Exhale forcefully on contraction and keep ribs tucked toward pelvis."
            else -> "Maintain smooth tempo and full range of motion on every repetition."
        }
        return listOf(coreCue, groupCue, "Stop 1–2 reps shy of form breakdown (RIR 1–2).")
    }

    private fun roundPlate(kg: Double): Double {
        return ((kg / 2.5).roundToInt() * 2.5).coerceAtLeast(2.5)
    }
}
