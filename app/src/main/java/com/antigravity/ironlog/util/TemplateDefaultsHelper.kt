package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.TemplateExerciseDraft
import com.antigravity.ironlog.data.model.TemplateSetPlan
import com.antigravity.ironlog.data.model.WeightUnit
import java.util.Locale

object TemplateDefaultsHelper {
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

    fun buildDefaultDraft(
        name: String, muscleGroup: MuscleGroup, compound: Boolean = isHeavyCompoundMovement(name),
        weightKg: Double = 0.0, warmups: List<Pair<Double, Int>> = emptyList()
    ): TemplateExerciseDraft {
        val reps = if (compound) 5 else 8
        val plans = warmups.map { (kg, count) -> TemplateSetPlan(count, kg, true) } +
            List(3) { TemplateSetPlan(reps, weightKg) }
        return TemplateExerciseDraft(name, muscleGroup, plans.size, reps, weightKg, plans)
    }

    fun encodeSetPlans(plans: List<TemplateSetPlan>): String {
        if (plans.isEmpty()) return ""
        return plans.joinToString(";") { set ->
            val r = set.reps.coerceAtLeast(0)
            val w = set.weightKg.coerceAtLeast(0.0)
            when (set.tags) { 1 -> "$r:$w:w"; 2 -> "$r:$w:t"; 4 -> "$r:$w:b"; 68 -> "$r:$w:d"; else -> if(set.tags and 24!=0) "$r:$w:v${set.tags and 95}" else "$r:$w" }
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
                if (parts.size != 2 && !(parts.size == 3 && (parts[2] in listOf("w", "t", "b", "d") || parts[2].matches(Regex("v[0-9]{1,2}"))))) return@mapNotNull null
                val reps = parts[0].trim().toIntOrNull()?.coerceAtLeast(0) ?: return@mapNotNull null
                val weight = parts[1].trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: return@mapNotNull null
                val role = parts.getOrNull(2)
                TemplateSetPlan(reps, weight, role == "w", when (role) { "t" -> 2; "b" -> 4; "d" -> 68; else -> (role?.removePrefix("v")?.toIntOrNull() ?: 0) and 95 })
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
