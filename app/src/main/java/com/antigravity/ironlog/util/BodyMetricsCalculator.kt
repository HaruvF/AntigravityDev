package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.CalorieGoalMode
import com.antigravity.ironlog.data.model.MuscleGroup
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.log10
import kotlin.math.roundToInt

data class BodyFatEstimate(
    val bodyFatPercent: Double,
    val army2023Percent: Double,
    val classicNavyPercent: Double,
    val fatMassKg: Double,
    val leanBodyMassKg: Double,
    val category: String
)

data class WorkoutCalorieBreakdown(
    val workoutName: String,
    val durationMinutes: Int,
    val averageMet: Double,
    val caloriesBurned: Int
)

data class DailyMaintenanceSummary(
    val bmrKcal: Int,
    val baseDailyKcal: Int,
    val stepCaloriesKcal: Int,
    val workoutCaloriesKcal: Int,
    val totalMaintenanceKcal: Int,
    val selectedGoalMode: CalorieGoalMode,
    val selectedCalorieDelta: Int,
    val selectedTargetKcal: Int,
    val cutTargetKcal: Int,
    val bulkTargetKcal: Int,
    val todayWorkoutBreakdowns: List<WorkoutCalorieBreakdown>
)

object BodyMetricsCalculator {

    private const val KG_TO_LB = 2.2046226218
    private const val CM_TO_IN = 1.0 / 2.54

    /**
     * Average of the 2023 U.S. Army One-Site Equation (DA Form 5500/5501, June 2023)
     * and the Classic U.S. Navy Circumference Equation (Hodgdon & Beckett, 1984).
     *
     * 2023 Army:
     *   Male:   -26.97 - (0.12 * weight_lb) + (1.99 * waist_in)
     *   Female: -9.15  - (0.015 * weight_lb) + (1.27 * waist_in)
     *
     * Classic Navy (cm):
     *   Male:   495 / (1.0324 - 0.19077 * log10(waist - neck) + 0.15456 * log10(height)) - 450
     *   Female: 495 / (1.29579 - 0.35004 * log10(waist + hip - neck) + 0.22100 * log10(height)) - 450
     */
    fun calculateArmyNavyAverageBodyFat(
        weightKg: Double,
        heightCm: Double,
        waistCm: Double,
        neckCm: Double,
        isFemale: Boolean,
        hipCm: Double? = null
    ): BodyFatEstimate? {
        if (weightKg <= 20.0 || heightCm <= 100.0 || waistCm <= 30.0 || neckCm <= 15.0) {
            return null
        }

        val weightLb = weightKg * KG_TO_LB
        val waistIn = waistCm * CM_TO_IN

        val rawArmy = if (isFemale) {
            -9.15 - (0.015 * weightLb) + (1.27 * waistIn)
        } else {
            -26.97 - (0.12 * weightLb) + (1.99 * waistIn)
        }

        val rawNavy = if (isFemale) {
            val hip = hipCm ?: return null
            val circumference = waistCm + hip - neckCm
            if (circumference <= 1.0) return null
            val density = 1.29579 - 0.35004 * log10(circumference) + 0.22100 * log10(heightCm)
            if (density <= 0.0) return null
            495.0 / density - 450.0
        } else {
            val abdomenMinusNeck = waistCm - neckCm
            if (abdomenMinusNeck <= 1.0) return null
            val density = 1.0324 - 0.19077 * log10(abdomenMinusNeck) + 0.15456 * log10(heightCm)
            if (density <= 0.0) return null
            495.0 / density - 450.0
        }

        val clampedArmy = ((rawArmy.coerceIn(3.0, 60.0)) * 10.0).roundToInt() / 10.0
        val clampedNavy = ((rawNavy.coerceIn(3.0, 60.0)) * 10.0).roundToInt() / 10.0
        val avgBf = (((clampedArmy + clampedNavy) / 2.0) * 10.0).roundToInt() / 10.0

        val fatMass = ((weightKg * (avgBf / 100.0)) * 10.0).roundToInt() / 10.0
        val leanMass = ((weightKg - fatMass) * 10.0).roundToInt() / 10.0

        return BodyFatEstimate(
            bodyFatPercent = avgBf,
            army2023Percent = clampedArmy,
            classicNavyPercent = clampedNavy,
            fatMassKg = fatMass,
            leanBodyMassKg = leanMass,
            category = classifyBodyFat(avgBf, isFemale)
        )
    }

    private fun classifyBodyFat(bf: Double, isFemale: Boolean): String {
        return if (isFemale) {
            when {
                bf < 14.0 -> "Essential"
                bf < 21.0 -> "Athletic"
                bf < 25.0 -> "Fitness"
                bf < 32.0 -> "Average"
                else -> "Above Average"
            }
        } else {
            when {
                bf < 6.0 -> "Essential"
                bf < 14.0 -> "Athletic"
                bf < 18.0 -> "Fitness"
                bf < 25.0 -> "Average"
                else -> "Above Average"
            }
        }
    }

    fun calculateBmr(
        weightKg: Double,
        heightCm: Double,
        age: Int,
        isFemale: Boolean,
        leanBodyMassKg: Double? = null
    ): Double {
        if (leanBodyMassKg != null && leanBodyMassKg > 20.0) {
            return 370.0 + 21.6 * leanBodyMassKg
        }
        val base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * age
        return if (isFemale) base - 161.0 else base + 5.0
    }

    fun calculateStepCalories(steps: Int, weightKg: Double): Int {
        if (steps <= 0 || weightKg <= 0.0) return 0
        return (steps * weightKg * 0.00057).roundToInt()
    }

    fun estimateWorkoutCalories(
        workout: WorkoutWithSets,
        weightKg: Double,
        catalogLookup: Map<String, ExerciseCatalogEntity>
    ): WorkoutCalorieBreakdown {
        val completed = workout.completedSets.filterNot { OutlierFilter.isExtremeFirstSetTypo(it) }
        val metValues = completed.map { set ->
            val key = set.exerciseName.lowercase()
            catalogLookup[key]?.metValue
                ?: inferExerciseMet(set.exerciseName, MuscleGroup.fromNameOrDefault(set.muscleGroup))
        }
        val avgMet = if (metValues.isNotEmpty()) metValues.average() else 4.5

        val recordedSec = workout.workout.durationSeconds
        val effectiveSeconds = if (recordedSec in 300L..18000L) {
            recordedSec
        } else {
            (completed.size.coerceAtLeast(1) * 150L)
        }
        val hours = effectiveSeconds / 3600.0
        val netMet = (avgMet - 1.0).coerceAtLeast(2.0)
        val kcal = (netMet * weightKg * hours).roundToInt().coerceAtLeast(0)

        return WorkoutCalorieBreakdown(
            workoutName = workout.workout.name,
            durationMinutes = (effectiveSeconds / 60L).toInt(),
            averageMet = (avgMet * 10.0).roundToInt() / 10.0,
            caloriesBurned = kcal
        )
    }

    fun inferExerciseMet(exerciseName: String, group: MuscleGroup): Double {
        val n = exerciseName.lowercase()
        return when {
            listOf("squat", "deadlift", "clean", "snatch", "thruster", "burpee", "kettlebell swing")
                .any { n.contains(it) } -> 6.2
            listOf("bench", "row", "pull-up", "pull up", "pulldown", "overhead press", "lunge", "leg press", "dip")
                .any { n.contains(it) } -> 5.5
            group == MuscleGroup.CARDIO -> 8.5
            group == MuscleGroup.LEGS -> 5.8
            group == MuscleGroup.BACK -> 5.2
            group == MuscleGroup.CHEST -> 5.0
            group == MuscleGroup.CORE -> 4.0
            else -> group.defaultMet
        }
    }

    fun calculateDailyMaintenance(
        weightKg: Double,
        heightCm: Double,
        age: Int,
        isFemale: Boolean,
        leanBodyMassKg: Double?,
        stepsToday: Int,
        completedWorkouts: List<WorkoutWithSets>,
        catalogLookup: Map<String, ExerciseCatalogEntity>,
        goalMode: CalorieGoalMode = CalorieGoalMode.MAINTENANCE,
        customDelta: Int? = null,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DailyMaintenanceSummary {
        val safeWeight = weightKg.coerceAtLeast(35.0)
        val bmr = calculateBmr(safeWeight, heightCm, age, isFemale, leanBodyMassKg)
        val baseDaily = (bmr * 1.15).roundToInt()
        val stepKcal = calculateStepCalories(stepsToday, safeWeight)

        val todaysWorkouts = completedWorkouts.filter { w ->
            val workoutDate = Instant.ofEpochMilli(w.workout.startedAtEpochMs)
                .atZone(zoneId)
                .toLocalDate()
            workoutDate == today
        }

        val breakdowns = todaysWorkouts.map { w ->
            estimateWorkoutCalories(w, safeWeight, catalogLookup)
        }
        val workoutKcal = breakdowns.sumOf { it.caloriesBurned }
        val total = baseDaily + stepKcal + workoutKcal
        val appliedDelta = customDelta ?: goalMode.deltaKcal
        val selectedTarget = (total + appliedDelta).coerceAtLeast(1200)

        return DailyMaintenanceSummary(
            bmrKcal = bmr.roundToInt(),
            baseDailyKcal = baseDaily,
            stepCaloriesKcal = stepKcal,
            workoutCaloriesKcal = workoutKcal,
            totalMaintenanceKcal = total,
            selectedGoalMode = goalMode,
            selectedCalorieDelta = appliedDelta,
            selectedTargetKcal = selectedTarget,
            cutTargetKcal = (total - 300).coerceAtLeast(1200),
            bulkTargetKcal = total + 250,
            todayWorkoutBreakdowns = breakdowns
        )
    }
}
