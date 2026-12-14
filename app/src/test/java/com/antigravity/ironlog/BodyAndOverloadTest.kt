package com.antigravity.ironlog

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WeightLogEntity
import com.antigravity.ironlog.data.local.WorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.BodyHeatmapRegion
import com.antigravity.ironlog.data.model.CalorieGoalMode
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.util.AchievementsEngine
import com.antigravity.ironlog.util.BodyMetricsCalculator
import com.antigravity.ironlog.util.ExerciseGuidanceEngine
import com.antigravity.ironlog.util.ExerciseLoadTier
import com.antigravity.ironlog.util.OneRepMaxFormula
import com.antigravity.ironlog.util.OutlierFilter
import com.antigravity.ironlog.util.ProgressiveOverloadEngine
import com.antigravity.ironlog.util.StatsCalculator
import com.antigravity.ironlog.util.SuggestionActionType
import com.antigravity.ironlog.util.TrophyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class BodyAndOverloadTest {

    @Test
    fun armyNavyAverageBodyFat_maleAndFemale_blends2023ArmyAndClassicNavy() {
        val male = BodyMetricsCalculator.calculateArmyNavyAverageBodyFat(
            weightKg = 80.0,
            heightCm = 180.0,
            waistCm = 85.0,
            neckCm = 40.0,
            isFemale = false
        )
        assertNotNull(male)
        assertEquals(18.5, male!!.army2023Percent, 0.5)
        assertEquals(14.7, male.classicNavyPercent, 0.5)
        assertEquals((male.army2023Percent + male.classicNavyPercent) / 2.0, male.bodyFatPercent, 0.2)

        val female = BodyMetricsCalculator.calculateArmyNavyAverageBodyFat(
            weightKg = 62.0,
            heightCm = 165.0,
            waistCm = 72.0,
            neckCm = 33.0,
            isFemale = true,
            hipCm = 96.0
        )
        assertNotNull(female)
        assertEquals((female!!.army2023Percent + female.classicNavyPercent) / 2.0, female.bodyFatPercent, 0.2)
    }

    @Test
    fun outlierFilter_onlyExcludesWeightJumpsOver100KgAbovePreviousSet() {
        val w1 = WorkoutWithSets(
            workout = WorkoutEntity(1, "Session", startedAtEpochMs = 1_700_000_000_000L, finishedAtEpochMs = 1_700_003_600_000L, durationSeconds = 3600),
            sets = listOf(
                // Squat 100kg -> 250kg (+150kg jump -> EXCLUDE 250kg)
                ExerciseSetEntity(1, 1, "Squat (Barbell)", MuscleGroup.LEGS.name, 1, 5, 100.0, isCompleted = true),
                ExerciseSetEntity(2, 1, "Squat (Barbell)", MuscleGroup.LEGS.name, 2, 5, 250.0, isCompleted = true),
                // Seated Row 100kg -> 120kg (+20kg jump -> DO NOT EXCLUDE)
                ExerciseSetEntity(3, 1, "Seated Row (Cable)", MuscleGroup.BACK.name, 1, 5, 100.0, isCompleted = true),
                ExerciseSetEntity(4, 1, "Seated Row (Cable)", MuscleGroup.BACK.name, 2, 5, 120.0, isCompleted = true)
            )
        )

        val outliers = OutlierFilter.findOutlierSets(listOf(w1))
        val outlierIds = outliers.map { it.id }.toSet()

        assertTrue("250kg after 100kg squat should be excluded", 2L in outlierIds)
        assertFalse("100kg squat should be kept", 1L in outlierIds)
        assertFalse("100kg seated row should be kept", 3L in outlierIds)
        assertFalse("120kg seated row after 100kg should NOT be excluded", 4L in outlierIds)
    }

    @Test
    fun heavyCompounds_creditAbsAndCoreOnBodyHeatmap() {
        val squatRegions = BodyHeatmapRegion.classify("Squat (Barbell)")
        val deadliftRegions = BodyHeatmapRegion.classify("Deadlift (Barbell)")
        val curlRegions = BodyHeatmapRegion.classify("Bicep Curl (Dumbbell)")

        assertTrue(BodyHeatmapRegion.ABS in squatRegions)
        assertTrue(BodyHeatmapRegion.ABS in deadliftRegions)
        assertFalse(BodyHeatmapRegion.ABS in curlRegions)
    }

    @Test
    fun oneRepMax_usesWathanForCompoundsAndEpleyByDefault() {
        assertEquals(OneRepMaxFormula.WATHAN, StatsCalculator.selectOneRepMaxFormula("Squat (Barbell)"))
        assertEquals(OneRepMaxFormula.EPLEY, StatsCalculator.selectOneRepMaxFormula("Lateral Raise (Cable)"))
        assertEquals(116.6, StatsCalculator.calculateOneRepMaxKg(100.0, 5, OneRepMaxFormula.WATHAN), 0.5)
        assertEquals(116.67, StatsCalculator.calculateOneRepMaxKg(100.0, 5, OneRepMaxFormula.EPLEY), 0.1)
    }

    @Test
    fun exerciseGuidance_assigns3To8RepsForCompoundsAnd8To12ForSmallMuscles() {
        val squat = ExerciseCatalogEntity(name = "Barbell Squat", muscleGroup = MuscleGroup.LEGS.name, primaryMuscle = "Quadriceps", equipment = "barbell", isCompound = true)
        val curl = ExerciseCatalogEntity(name = "Dumbbell Bicep Curl", muscleGroup = MuscleGroup.ARMS.name, primaryMuscle = "Biceps", equipment = "dumbbell", isCompound = false)

        val squatGuide = ExerciseGuidanceEngine.buildGuidance(squat, 80.0, null, WeightUnit.KG)
        val curlGuide = ExerciseGuidanceEngine.buildGuidance(curl, 80.0, null, WeightUnit.KG)

        assertEquals(ExerciseLoadTier.HEAVY_COMPOUND, squatGuide.tier)
        assertEquals("3–8 reps", squatGuide.repRangeLabel)
        assertEquals(ExerciseLoadTier.ISOLATION, curlGuide.tier)
        assertEquals("8–12 reps", curlGuide.repRangeLabel)
    }

    @Test
    fun achievementsEngine_awardsPlayStationTiersStepsAndCutStreak() {
        val today = LocalDate.of(2026, 12, 14)
        val zone = ZoneOffset.UTC
        val ms = today.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()

        val w1 = WorkoutWithSets(
            workout = WorkoutEntity(1, "Heavy Day", startedAtEpochMs = ms, finishedAtEpochMs = ms + 3600_000, durationSeconds = 3600),
            sets = listOf(
                ExerciseSetEntity(1, 1, "Bench Press (Barbell)", MuscleGroup.CHEST.name, 1, 3, 100.0, isCompleted = true),
                ExerciseSetEntity(2, 1, "Squat (Barbell)", MuscleGroup.LEGS.name, 1, 3, 150.0, isCompleted = true)
            )
        )

        // 3 consecutive weeks dropping weight on a Cut -> 2 weeks adhered
        val logs = listOf(
            WeightLogEntity(1, today.minusWeeks(2).atStartOfDay(zone).toInstant().toEpochMilli(), 82.0),
            WeightLogEntity(2, today.minusWeeks(1).atStartOfDay(zone).toInstant().toEpochMilli(), 81.2),
            WeightLogEntity(3, today.atStartOfDay(zone).toInstant().toEpochMilli(), 80.4)
        )

        val overview = AchievementsEngine.evaluate(
            completedWorkouts = listOf(w1),
            weeklyGoal = 1,
            stepsToday = 11_500,
            weightLogs = logs,
            goalMode = CalorieGoalMode.CUT,
            today = today,
            zoneId = zone
        )

        val bench100 = overview.items.first { it.id == "bench_100" }
        val steps10k = overview.items.first { it.id == "steps_10k" }
        val cut2w = overview.items.first { it.id == "phase_2w" }
        val cut4w = overview.items.first { it.id == "phase_4w" }

        assertEquals(TrophyTier.GOLD, bench100.tier)
        assertTrue(bench100.isUnlocked)
        assertEquals(TrophyTier.SILVER, steps10k.tier)
        assertTrue(steps10k.isUnlocked)
        assertTrue(cut2w.isUnlocked)
        assertFalse(cut4w.isUnlocked)
        assertTrue(overview.goldCount >= 2)
    }

    @Test
    fun overloadEngine_generatesAggressiveRpe11Suggestions() {
        val session = WorkoutWithSets(
            workout = WorkoutEntity(1, "Push", startedAtEpochMs = 1_700_000_000_000L, finishedAtEpochMs = 1_700_003_600_000L, durationSeconds = 3600),
            sets = listOf(
                ExerciseSetEntity(1, 1, "Barbell Bench Press", MuscleGroup.CHEST.name, 1, 12, 80.0, isCompleted = true),
                ExerciseSetEntity(2, 1, "Barbell Bench Press", MuscleGroup.CHEST.name, 2, 11, 80.0, isCompleted = true),
                ExerciseSetEntity(3, 1, "Barbell Bench Press", MuscleGroup.CHEST.name, 3, 10, 80.0, isCompleted = true)
            )
        )

        val suggestions = ProgressiveOverloadEngine.generateSuggestions(listOf(session))
        val bench = suggestions.first { it.exerciseName == "Barbell Bench Press" }
        assertEquals(SuggestionActionType.INCREASE_WEIGHT, bench.actionType)
        assertEquals(82.5, bench.suggestedWeightKg, 0.001)
        assertTrue(bench.headline.contains("Next workout you're hitting", ignoreCase = true))
    }

    @Test
    fun dailyMaintenance_recalculatesImmediatelyWhenWeightChangesWithBfPercent() {
        val bfPct = 15.0
        val at75 = BodyMetricsCalculator.calculateDailyMaintenance(
            weightKg = 75.0,
            heightCm = 178.0,
            age = 28,
            isFemale = false,
            leanBodyMassKg = 75.0 * (1.0 - bfPct / 100.0),
            stepsToday = 8000,
            completedWorkouts = emptyList(),
            catalogLookup = emptyMap()
        )
        val at85 = BodyMetricsCalculator.calculateDailyMaintenance(
            weightKg = 85.0,
            heightCm = 178.0,
            age = 28,
            isFemale = false,
            leanBodyMassKg = 85.0 * (1.0 - bfPct / 100.0),
            stepsToday = 8000,
            completedWorkouts = emptyList(),
            catalogLookup = emptyMap()
        )
        assertTrue(
            "Higher weight must raise daily maintenance (${at85.totalMaintenanceKcal} vs ${at75.totalMaintenanceKcal})",
            at85.totalMaintenanceKcal > at75.totalMaintenanceKcal + 150
        )
    }

    @Test
    fun exerciseActivationMap_identifiesPrimarySecondaryAndCompoundCore() {
        val benchMap = com.antigravity.ironlog.ui.components.computeExerciseActivationMap(
            exerciseName = "Barbell Bench Press",
            primaryMuscle = "Chest",
            secondaryMuscles = "Shoulders, Triceps",
            muscleGroup = MuscleGroup.CHEST
        )
        assertEquals(1.0f, benchMap[BodyHeatmapRegion.CHEST] ?: 0f, 0.01f)
        assertTrue((benchMap[BodyHeatmapRegion.TRICEPS] ?: 0f) >= 0.5f)
        assertTrue((benchMap[BodyHeatmapRegion.SHOULDERS] ?: 0f) >= 0.5f)

        val squatMap = com.antigravity.ironlog.ui.components.computeExerciseActivationMap(
            exerciseName = "Squat (Barbell)",
            primaryMuscle = "Quadriceps",
            secondaryMuscles = "Calves, Glutes, Hamstrings",
            muscleGroup = MuscleGroup.LEGS
        )
        assertEquals(1.0f, squatMap[BodyHeatmapRegion.QUADS] ?: 0f, 0.01f)
        assertTrue((squatMap[BodyHeatmapRegion.GLUTES_HAMS] ?: 0f) >= 0.5f)
        assertTrue((squatMap[BodyHeatmapRegion.ABS] ?: 0f) >= 0.5f)
    }
}
