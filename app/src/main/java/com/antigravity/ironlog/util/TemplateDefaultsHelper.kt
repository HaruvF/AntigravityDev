package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.TemplateExerciseDraft
import com.antigravity.ironlog.data.model.TemplateSetPlan
import com.antigravity.ironlog.data.model.WeightUnit
import java.util.Locale

/**
 * Pure helper for template exercise defaults & per-set plan serialization:
 * - Standard exercises added to a template default to 3 sets (10 reps, 0 kg).
 * - Heavy compound movements (Barbell Squat, Deadlift, Bench Press variants) default to
 *   5 sets with ramping weights: 20, 40, 60, 80, 100 kg (10, 8, 6, 5, 5 reps).
 * - Encodes/decodes individual per-set weights and reps in a compact, ProGuard-safe format.
 */
object TemplateDefaultsHelper {

    private val HEAVY_COMPOUND_RAMP_SETS = listOf(
        TemplateSetPlan(reps = 10, weightKg = 20.0),
        TemplateSetPlan(reps = 8, weightKg = 40.0),
        TemplateSetPlan(reps = 6, weightKg = 60.0),
        TemplateSetPlan(reps = 5, weightKg = 80.0),
        TemplateSetPlan(reps = 5, weightKg = 100.0)
    )

    private val NON_HEAVY_MODIFIERS = listOf(
        "dumbbell",
        "kettlebell",
        "cable",
        "band",
        "bodyweight",
        "goblet",
        "bulgarian",
        "split squat",
        "pistol",
        "sissy",
        "jump",
        "wall",
        "single leg",
        "single-leg",
        "one arm",
        "one-arm",
        "machine fly"
    )

    fun isHeavyCompoundMovement(exerciseName: String): Boolean {
        val n = exerciseName.trim().lowercase(Locale.US)
        if (n.isEmpty()) return false
        if (NON_HEAVY_MODIFIERS.any { n.contains(it) }) return false
        return n.contains("squat") ||
            n.contains("deadlift") ||
            n.contains("rdl") ||
            n.contains("rack pull") ||
            n.contains("block pull") ||
            n.contains("bench press") ||
            n.contains("larsen press") ||
            n.contains("spoto press") ||
            n.contains("board press") ||
            n.contains("floor press")
    }

    fun buildDefaultDraft(name: String, muscleGroup: MuscleGroup): TemplateExerciseDraft {
        return if (isHeavyCompoundMovement(name)) {
            TemplateExerciseDraft(
                name = name,
                muscleGroup = muscleGroup,
                defaultSets = HEAVY_COMPOUND_RAMP_SETS.size,
                defaultReps = HEAVY_COMPOUND_RAMP_SETS.last().reps,
                defaultWeightKg = HEAVY_COMPOUND_RAMP_SETS.last().weightKg,
                setPlans = HEAVY_COMPOUND_RAMP_SETS
            )
        } else {
            val defaultPlans = List(3) { TemplateSetPlan(reps = 10, weightKg = 0.0) }
            TemplateExerciseDraft(
                name = name,
                muscleGroup = muscleGroup,
                defaultSets = 3,
                defaultReps = 10,
                defaultWeightKg = 0.0,
                setPlans = defaultPlans
            )
        }
    }

    fun encodeSetPlans(plans: List<TemplateSetPlan>): String {
        if (plans.isEmpty()) return ""
        return plans.joinToString(";") { set ->
            val r = set.reps.coerceIn(1, 100)
            val w = set.weightKg.coerceAtLeast(0.0)
            String.format(Locale.US, "%d:%.2f", r, w)
        }
    }

    fun decodeSetPlans(
        spec: String,
        fallbackSets: Int,
        fallbackReps: Int,
        fallbackWeightKg: Double
    ): List<TemplateSetPlan> {
        val trimmed = spec.trim()
        if (trimmed.isNotEmpty()) {
            val parsed = trimmed.split(";").mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size != 2) return@mapNotNull null
                val reps = parts[0].trim().toIntOrNull()?.coerceIn(1, 100) ?: return@mapNotNull null
                val weight = parts[1].trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: return@mapNotNull null
                TemplateSetPlan(reps = reps, weightKg = weight)
            }
            if (parsed.isNotEmpty()) return parsed
        }
        return List(fallbackSets.coerceIn(1, 12)) {
            TemplateSetPlan(
                reps = fallbackReps.coerceIn(1, 100),
                weightKg = fallbackWeightKg.coerceAtLeast(0.0)
            )
        }
    }

    fun formatCompactSummary(
        plans: List<TemplateSetPlan>,
        unit: WeightUnit = WeightUnit.KG
    ): String {
        if (plans.isEmpty()) return "0 sets"
        val weights = plans.map { it.weightKg }
        val minW = weights.min()
        val maxW = weights.max()
        val allSameReps = plans.all { it.reps == plans.first().reps }
        return when {
            maxW > 0.0 && maxW - minW >= 0.5 -> {
                val minDisp = unit.formatInput(minW).ifEmpty { "0" }
                val maxDisp = unit.formatInput(maxW).ifEmpty { "0" }
                "${plans.size} sets • $minDisp→$maxDisp ${unit.symbol}"
            }
            allSameReps -> "${plans.size}×${plans.first().reps}"
            else -> "${plans.size} sets (${plans.joinToString("/") { it.reps.toString() }})"
        }
    }
}
