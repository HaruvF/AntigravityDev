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
        assertEquals(113.3, StatsCalculator.calculateOneRepMaxKg(100.0, 5, OneRepMaxFormula.WATHAN), 0.5)
        assertEquals(113.33, StatsCalculator.calculateOneRepMaxKg(100.0, 5, OneRepMaxFormula.EPLEY), 0.1)
        assertTrue(
            "High-rep 1RM should be conservatively damped",
            StatsCalculator.calculateOneRepMaxKg(100.0, 15, OneRepMaxFormula.EPLEY) < 135.0
        )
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
    fun overloadEngine_waitsForStagnationAndResetsOnProgress() {
        val session = WorkoutWithSets(
            workout = WorkoutEntity(1, "Push", startedAtEpochMs = 1_700_000_000_000L, finishedAtEpochMs = 1_700_003_600_000L, durationSeconds = 3600),
            sets = listOf(
                ExerciseSetEntity(1, 1, "Barbell Bench Press", MuscleGroup.CHEST.name, 1, 12, 80.0, isCompleted = true),
                ExerciseSetEntity(2, 1, "Barbell Bench Press", MuscleGroup.CHEST.name, 2, 11, 80.0, isCompleted = true),
                ExerciseSetEntity(3, 1, "Barbell Bench Press", MuscleGroup.CHEST.name, 3, 10, 80.0, isCompleted = true)
            )
        )

        fun repeatSession(day: Long, sets: List<ExerciseSetEntity> = session.sets) =
            session.copy(workout = session.workout.copy(id = day, startedAtEpochMs = session.workout.startedAtEpochMs + day),
                sets = sets.map { it.copy(workoutId = day, id = it.id + 10 * day) })
        fun targets(vararg history: WorkoutWithSets) = ProgressiveOverloadEngine.generateSuggestions(history.toList())
        assertTrue(targets(session).isEmpty())
        val repeat = repeatSession(2)
        assertTrue(targets(session, repeat, repeatSession(3, session.sets.map { it.copy(weightKg = 82.5) })).isEmpty())
        assertTrue(targets(session, repeat, repeatSession(3, session.sets.map { if (it.setNumber == 3) it.copy(reps = 11) else it })).isEmpty())
        assertTrue(targets(session, repeatSession(2, session.sets.take(2))).isEmpty())
        assertTrue(targets(session, repeat, repeatSession(3)).isNotEmpty())
        val suggestions = targets(session, repeat)
        val bench = suggestions.first { it.exerciseName == "Barbell Bench Press" }
        assertEquals(SuggestionActionType.INCREASE_WEIGHT, bench.actionType)
        assertEquals(82.5, bench.suggestedWeightKg, 0.001)
        assertTrue(bench.headline.contains("82.5 kg", ignoreCase = true))
        assertTrue(bench.lastSummary.contains("80 kg", ignoreCase = true))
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

    @Test
    fun overloadEngine_usesLastPerformedSessionNotAllTimePr() {
        val olderPrSession = WorkoutWithSets(
            workout = WorkoutEntity(1, "Old PR Day", startedAtEpochMs = 1_700_000_000_000L, finishedAtEpochMs = 1_700_003_600_000L, durationSeconds = 3600),
            sets = listOf(
                ExerciseSetEntity(1, 1, "Barbell Bench Press", MuscleGroup.CHEST.name, 1, 5, 110.0, isCompleted = true),
                ExerciseSetEntity(2, 1, "Barbell Bench Press", MuscleGroup.CHEST.name, 2, 5, 110.0, isCompleted = true),
                ExerciseSetEntity(3, 1, "Barbell Bench Press", MuscleGroup.CHEST.name, 3, 5, 110.0, isCompleted = true)
            )
        )
        val latestSession = WorkoutWithSets(
            workout = WorkoutEntity(2, "Recent Push", startedAtEpochMs = 1_710_000_000_000L, finishedAtEpochMs = 1_710_003_600_000L, durationSeconds = 3600),
            sets = listOf(
                ExerciseSetEntity(4, 2, "Barbell Bench Press", MuscleGroup.CHEST.name, 1, 10, 60.0, isCompleted = true), // warmup
                ExerciseSetEntity(5, 2, "Barbell Bench Press", MuscleGroup.CHEST.name, 2, 6, 85.0, isCompleted = true),
                ExerciseSetEntity(6, 2, "Barbell Bench Press", MuscleGroup.CHEST.name, 3, 6, 85.0, isCompleted = true),
                ExerciseSetEntity(7, 2, "Barbell Bench Press", MuscleGroup.CHEST.name, 4, 6, 85.0, isCompleted = true)
            )
        )

        val suggestions = ProgressiveOverloadEngine.generateSuggestions(listOf(olderPrSession, latestSession))
        // A change of load is not a plateau.
        assertTrue(suggestions.isEmpty())

        // StatsCalculator & ExerciseGuidanceEngine must also track and use last session (85kg x 6), not 110kg PR
        val stats = StatsCalculator.calculate(listOf(olderPrSession, latestSession))
        val benchPr = stats.personalRecords.first { it.exerciseName == "Barbell Bench Press" }
        assertEquals(110.0, benchPr.maxWeightKg, 0.001)
        assertEquals(85.0, benchPr.lastWeightKg, 0.001)
        assertEquals(6, benchPr.lastReps)
        val benchCat = ExerciseCatalogEntity(name = "Barbell Bench Press", muscleGroup = MuscleGroup.CHEST.name, isCompound = true)
        val guide = ExerciseGuidanceEngine.buildGuidance(benchCat, 80.0, benchPr, WeightUnit.KG)
        assertTrue("Guidance should reference last session 85 kg", guide.loadAdvice.contains("85 kg"))
    }

    @Test
    fun weightGoalTracker_evaluatesCuttingMaintainingBulkingOnGoal() {
        val now = 1_750_000_000_000L
        val weekMs = 7L * 86_400_000L
        val droppingLogs = listOf(
            WeightLogEntity(1, now - weekMs, 82.0),
            WeightLogEntity(2, now, 81.2)
        )
        val risingLogs = listOf(
            WeightLogEntity(1, now - weekMs, 80.0),
            WeightLogEntity(2, now, 80.6)
        )
        val steadyLogs = listOf(
            WeightLogEntity(1, now - weekMs, 80.0),
            WeightLogEntity(2, now, 80.2)
        )

        assertEquals(
            com.antigravity.ironlog.util.WeightGoalStatus.ON_GOAL,
            AchievementsEngine.evaluateWeightGoal(droppingLogs, CalorieGoalMode.CUT).status
        )
        assertEquals(
            com.antigravity.ironlog.util.WeightGoalStatus.OFF_GOAL,
            AchievementsEngine.evaluateWeightGoal(risingLogs, CalorieGoalMode.CUT).status
        )
        assertEquals(
            com.antigravity.ironlog.util.WeightGoalStatus.ON_GOAL,
            AchievementsEngine.evaluateWeightGoal(risingLogs, CalorieGoalMode.BULK).status
        )
        assertEquals(
            com.antigravity.ironlog.util.WeightGoalStatus.ON_GOAL,
            AchievementsEngine.evaluateWeightGoal(steadyLogs, CalorieGoalMode.MAINTENANCE).status
        )
        assertEquals(
            com.antigravity.ironlog.util.WeightGoalStatus.NEED_DATA,
            AchievementsEngine.evaluateWeightGoal(listOf(WeightLogEntity(1, now, 80.0)), CalorieGoalMode.CUT).status
        )
    }

    @Test
    fun overloadCoach_hasMultipleVariationsAndFuzzyTokenMatching() {
        val ts = 1_720_000_000_000L
        val workout = WorkoutWithSets(
            workout = WorkoutEntity(10, "Full Push/Pull", startedAtEpochMs = ts, finishedAtEpochMs = ts + 3600_000, durationSeconds = 3600),
            sets = listOf(
                // Compound at rep cap -> INCREASE_WEIGHT
                ExerciseSetEntity(1, 10, "Bench Press (Barbell)", MuscleGroup.CHEST.name, 1, 10, 80.0, isCompleted = true),
                ExerciseSetEntity(2, 10, "Bench Press (Barbell)", MuscleGroup.CHEST.name, 2, 10, 80.0, isCompleted = true),
                ExerciseSetEntity(3, 10, "Bench Press (Barbell)", MuscleGroup.CHEST.name, 3, 10, 80.0, isCompleted = true),
                // Isolation with 4 sets at 9 reps -> AMRAP_FINISHER
                ExerciseSetEntity(4, 10, "Lateral Raise (Dumbbell)", MuscleGroup.SHOULDERS.name, 1, 9, 12.0, isCompleted = true),
                ExerciseSetEntity(5, 10, "Lateral Raise (Dumbbell)", MuscleGroup.SHOULDERS.name, 2, 9, 12.0, isCompleted = true),
                ExerciseSetEntity(6, 10, "Lateral Raise (Dumbbell)", MuscleGroup.SHOULDERS.name, 3, 9, 12.0, isCompleted = true),
                ExerciseSetEntity(7, 10, "Lateral Raise (Dumbbell)", MuscleGroup.SHOULDERS.name, 4, 9, 12.0, isCompleted = true),
                // Low volume (2 sets) -> ADD_SET
                ExerciseSetEntity(8, 10, "Hammer Curl (Dumbbell)", MuscleGroup.ARMS.name, 1, 8, 16.0, isCompleted = true),
                ExerciseSetEntity(9, 10, "Hammer Curl (Dumbbell)", MuscleGroup.ARMS.name, 2, 8, 16.0, isCompleted = true),
                // Mid reps compound (6 reps x 3) -> ADD_REPS
                ExerciseSetEntity(10, 10, "Squat (Barbell)", MuscleGroup.LEGS.name, 1, 6, 110.0, isCompleted = true),
                ExerciseSetEntity(11, 10, "Squat (Barbell)", MuscleGroup.LEGS.name, 2, 6, 110.0, isCompleted = true),
                ExerciseSetEntity(12, 10, "Squat (Barbell)", MuscleGroup.LEGS.name, 3, 6, 110.0, isCompleted = true)
            )
        )

        val previous = workout.copy(workout = workout.workout.copy(id = 9, startedAtEpochMs = ts - 86_400_000),
            sets = workout.sets.map { it.copy(workoutId = 9, id = it.id + 100) })
        val suggestions = ProgressiveOverloadEngine.generateSuggestions(listOf(workout, previous), nowEpochMs = ts + 3600_000)
        val types = suggestions.map { it.actionType }.toSet()
        assertTrue("Coach should produce multiple strategy variations, got $types", types.size >= 4)
        assertTrue(SuggestionActionType.AMRAP_FINISHER in types)
        assertTrue(suggestions.all { it.lastSummary.startsWith("Last:") })

        // Fuzzy token matcher: template name "Barbell Bench Press" matches history "Bench Press (Barbell)"
        val matchedBench = ProgressiveOverloadEngine.findSuggestionFor("Barbell Bench Press", suggestions)
        assertNotNull(matchedBench)
        assertEquals(82.5, matchedBench!!.suggestedWeightKg, 0.001)

        val matchedLat = ProgressiveOverloadEngine.findSuggestionFor("Dumbbell Lateral Raise", suggestions)
        assertNotNull(matchedLat)
        assertEquals(SuggestionActionType.AMRAP_FINISHER, matchedLat!!.actionType)
    }

    @Test
    fun biomechanicalActivation_creditsGlutesAsPrimaryInSquatsAndConciseCues() {
        val squatMap = com.antigravity.ironlog.ui.components.computeExerciseActivationMap(
            exerciseName = "Barbell Squat",
            primaryMuscle = "Quadriceps",
            secondaryMuscles = "Calves, Glutes, Hamstrings, Lower Back",
            muscleGroup = MuscleGroup.LEGS
        )
        assertEquals(1.0f, squatMap[BodyHeatmapRegion.QUADS] ?: 0f, 0.01f)
        assertTrue(
            "Glutes & Hamstrings must be Primary (>=0.85) in Squats, got ${squatMap[BodyHeatmapRegion.GLUTES_HAMS]}",
            (squatMap[BodyHeatmapRegion.GLUTES_HAMS] ?: 0f) >= 0.85f
        )
        assertTrue(
            "Core bracing in Squats should be Synergist (>=0.60)",
            (squatMap[BodyHeatmapRegion.ABS] ?: 0f) >= 0.60f
        )

        val benchMap = com.antigravity.ironlog.ui.components.computeExerciseActivationMap(
            exerciseName = "Barbell Bench Press - Medium Grip",
            primaryMuscle = "Chest",
            secondaryMuscles = "Shoulders, Triceps",
            muscleGroup = MuscleGroup.CHEST
        )
        assertTrue((benchMap[BodyHeatmapRegion.TRICEPS] ?: 0f) >= 0.75f)
        assertTrue((benchMap[BodyHeatmapRegion.SHOULDERS] ?: 0f) >= 0.65f)

        val deadliftMap = com.antigravity.ironlog.ui.components.computeExerciseActivationMap(
            exerciseName = "Barbell Deadlift",
            primaryMuscle = "Lower Back",
            secondaryMuscles = "Calves, Forearms, Glutes, Hamstrings",
            muscleGroup = MuscleGroup.BACK
        )
        assertEquals(1.0f, deadliftMap[BodyHeatmapRegion.GLUTES_HAMS] ?: 0f, 0.01f)
        assertTrue((deadliftMap[BodyHeatmapRegion.LATS] ?: 0f) >= 0.85f)
        assertTrue((deadliftMap[BodyHeatmapRegion.UPPER_BACK] ?: 0f) >= 0.85f)

        // Verify cues are concise (<= 4 bullets, each <= 115 chars) even when DB instructions are huge
        val verboseExercise = ExerciseCatalogEntity(
            name = "Cable Face Pull",
            muscleGroup = MuscleGroup.SHOULDERS.name,
            instructions = "This exercise is best performed at a cable stack. To begin, attach a rope and stand back. Pull the rope toward your forehead while flaring your elbows wide. This will be your starting position. Repeat for the recommended amount of repetitions."
        )
        val guide = ExerciseGuidanceEngine.buildGuidance(verboseExercise, 80.0, null, WeightUnit.KG)
        assertTrue(guide.defaultCues.size in 1..4)
        assertTrue(guide.defaultCues.all { it.length <= 115 })
    }

    @Test
    fun coachChatEngine_buildsWorkoutsAndAnswersLiveQuestions() {
        val maintenance = BodyMetricsCalculator.calculateDailyMaintenance(
            weightKg = 82.0,
            heightCm = 180.0,
            age = 28,
            isFemale = false,
            leanBodyMassKg = 70.0,
            stepsToday = 9000,
            completedWorkouts = emptyList(),
            catalogLookup = emptyMap(),
            goalMode = CalorieGoalMode.CUT
        )
        val ctx = com.antigravity.ironlog.util.CoachChatContext(
            athleteName = "Alex",
            stats = StatsCalculator.calculate(emptyList()),
            suggestions = emptyList(),
            dailyMaintenance = maintenance,
            catalog = listOf(
                ExerciseCatalogEntity(name = "Barbell Squat", muscleGroup = MuscleGroup.LEGS.name, isCompound = true),
                ExerciseCatalogEntity(name = "Leg Press", muscleGroup = MuscleGroup.LEGS.name, isCompound = true),
                ExerciseCatalogEntity(name = "Barbell Bench Press", muscleGroup = MuscleGroup.CHEST.name, isCompound = true)
            ),
            weightUnit = WeightUnit.KG,
            calorieGoalMode = CalorieGoalMode.CUT,
            bodyWeightKg = 82.0
        )

        val powerBench = com.antigravity.ironlog.util.CoachChatEngine.generateReply("Build a heavy powerlifting bench day", ctx)
        assertNotNull(powerBench.workoutBlueprint)
        assertEquals("Powerlifting", powerBench.workoutBlueprint!!.folder)
        assertTrue(powerBench.workoutBlueprint!!.exercises.isNotEmpty())

        val calReply = com.antigravity.ironlog.util.CoachChatEngine.generateReply("Check my calories & protein", ctx)
        assertTrue(calReply.text.contains("${maintenance.selectedTargetKcal}"))
        assertTrue(calReply.text.contains("Protein"))

        val missedReply = com.antigravity.ironlog.util.CoachChatEngine.generateReply("Which muscles did I miss this week?", ctx)
        assertNotNull(missedReply.workoutBlueprint)
    }

    @Test
    fun prTimeRange_filtersLastYearVsAllTime_andGuidanceAnchorsToHistory() {
        val now = System.currentTimeMillis()
        val twoYearsAgo = now - 730L * 24L * 3600L * 1000L
        val lastWeek = now - 7L * 24L * 3600L * 1000L

        val oldWorkout = WorkoutWithSets(
            workout = WorkoutEntity(id = 1, name = "Old Peak", startedAtEpochMs = twoYearsAgo, finishedAtEpochMs = twoYearsAgo + 3600_000L, durationSeconds = 3600),
            sets = listOf(
                ExerciseSetEntity(1, 1, "Bench Press (Barbell)", MuscleGroup.CHEST.name, 1, 5, 120.0, isCompleted = true)
            )
        )
        val recentWorkout = WorkoutWithSets(
            workout = WorkoutEntity(id = 2, name = "Recent Bench", startedAtEpochMs = lastWeek, finishedAtEpochMs = lastWeek + 3600_000L, durationSeconds = 3600),
            sets = listOf(
                ExerciseSetEntity(2, 2, "Bench Press (Barbell)", MuscleGroup.CHEST.name, 1, 6, 100.0, isCompleted = true)
            )
        )

        val allTimeStats = StatsCalculator.calculate(
            completedWorkouts = listOf(oldWorkout, recentWorkout),
            prTimeRange = com.antigravity.ironlog.data.model.PrTimeRange.ALL_TIME
        )
        val lastYearStats = StatsCalculator.calculate(
            completedWorkouts = listOf(oldWorkout, recentWorkout),
            prTimeRange = com.antigravity.ironlog.data.model.PrTimeRange.LAST_YEAR
        )

        val allTimePr = StatsCalculator.findPersonalRecordFor("Barbell Bench Press", allTimeStats.personalRecords)
        val lastYearPr = StatsCalculator.findPersonalRecordFor("Barbell Bench Press", lastYearStats.personalRecords)
        assertNotNull(allTimePr)
        assertNotNull(lastYearPr)
        assertEquals(120.0, allTimePr!!.maxWeightKg, 0.001)
        assertEquals(100.0, lastYearPr!!.maxWeightKg, 0.001)

        // The chart cutoff must not hide a decline from the previous 120 kg exposure.
        val benchCatalog = ExerciseCatalogEntity(
            name = "Barbell Bench Press",
            muscleGroup = MuscleGroup.CHEST.name,
            equipment = "barbell",
            isCompound = true
        )
        val guide = ExerciseGuidanceEngine.buildGuidance(benchCatalog, 80.0, lastYearPr, WeightUnit.KG)
        assertEquals("85 kg", guide.lightLoadLabel)
        assertEquals("100 kg", guide.heavyLoadLabel)
        assertEquals("102.5 kg", ExerciseGuidanceEngine.buildGuidance(benchCatalog, 80.0,
            lastYearPr.copy(allowIncrease = true), WeightUnit.KG).heavyLoadLabel)
        assertTrue(guide.loadAdvice.contains("Last: 100 kg × 6"))
    }

    @Test
    fun powerliftingCoach_handlesOneRmPeakingAndConversationalCoaching() {
        val maintenance = BodyMetricsCalculator.calculateDailyMaintenance(
            weightKg = 82.0,
            heightCm = 180.0,
            age = 28,
            isFemale = false,
            leanBodyMassKg = 70.0,
            stepsToday = 8000,
            completedWorkouts = emptyList(),
            catalogLookup = emptyMap()
        )
        val ctx = com.antigravity.ironlog.util.CoachChatContext(
            athleteName = "Alex",
            stats = StatsCalculator.calculate(emptyList()),
            suggestions = emptyList(),
            dailyMaintenance = maintenance,
            catalog = emptyList(),
            weightUnit = WeightUnit.KG,
            calorieGoalMode = CalorieGoalMode.MAINTENANCE,
            bodyWeightKg = 82.0
        )

        // 1. Asking for a 1-rep PR workout MUST return a low-rep Powerlifting peaking session (NOT chest hypertrophy)
        val oneRmReply = com.antigravity.ironlog.util.CoachChatEngine.generateReply("Give me a workout to hit 1 rep PRs", ctx)
        assertNotNull(oneRmReply.workoutBlueprint)
        assertEquals("Powerlifting", oneRmReply.workoutBlueprint!!.folder)
        assertTrue(
            "1RM peaking workout must use low reps (1-3), got ${oneRmReply.workoutBlueprint!!.exercises.first().defaultReps}",
            oneRmReply.workoutBlueprint!!.exercises.first().defaultReps in 1..3
        )

        // 2. Asking how to improve squat must give coaching + accessories + ask 1RM vs rep strength (NOT dump a random workout)
        val squatQ = com.antigravity.ironlog.util.CoachChatEngine.generateReply("How do I improve my squat?", ctx)
        assertTrue(squatQ.workoutBlueprint == null)
        assertTrue(squatQ.text.contains("Pause Squat", ignoreCase = true))
        assertTrue(squatQ.text.contains("1RM", ignoreCase = true) && squatQ.text.contains("rep strength", ignoreCase = true))

        // 3. Follow-up "Focus on 1RM" should remember squat and NOT repeat "Focus on 1RM" in quickReplies
        val followCtx = ctx.copy(
            recentMessages = listOf(
                com.antigravity.ironlog.util.CoachChatMessage(1, true, "How do I improve my squat?"),
                squatQ
            )
        )
        val oneRmFollow = com.antigravity.ironlog.util.CoachChatEngine.generateReply("Focus on 1RM", followCtx)
        assertTrue(oneRmFollow.text.contains("Squat", ignoreCase = true))
        assertTrue(oneRmFollow.text.contains("85–95%") || oneRmFollow.text.contains("1–3 reps"))
        assertTrue(oneRmFollow.quickReplies.none { it.equals("Focus on 1RM", ignoreCase = true) })
    }

    @Test
    fun exerciseDeduplicator_unifiesParentheticalAndWordOrderVariants() {
        val catalog = listOf(
            ExerciseCatalogEntity(id = 1, name = "Barbell Deadlift", muscleGroup = MuscleGroup.BACK.name, primaryMuscle = "Lower Back", equipment = "barbell", instructions = "Pull bar"),
            ExerciseCatalogEntity(id = 2, name = "Deadlift (Barbell)", muscleGroup = MuscleGroup.BACK.name, equipment = "imported"),
            ExerciseCatalogEntity(id = 3, name = "Barbell Bench Press - Medium Grip", muscleGroup = MuscleGroup.CHEST.name, primaryMuscle = "Chest", equipment = "barbell", instructions = "Press bar"),
            ExerciseCatalogEntity(id = 4, name = "Bench Press (Barbell)", muscleGroup = MuscleGroup.CHEST.name, equipment = "imported"),
            ExerciseCatalogEntity(id = 5, name = "Barbell Squat", muscleGroup = MuscleGroup.LEGS.name, primaryMuscle = "Quadriceps", equipment = "barbell", instructions = "Squat")
        )

        val groups = com.antigravity.ironlog.util.ExerciseDeduplicator.findDuplicateGroups(catalog)
        assertEquals(2, groups.size)

        val resolvedDeadlift = com.antigravity.ironlog.util.ExerciseDeduplicator.resolveCanonicalName("Deadlift (Barbell)", catalog)
        assertEquals("Barbell Deadlift", resolvedDeadlift)

        val resolvedBench = com.antigravity.ironlog.util.ExerciseDeduplicator.resolveCanonicalName("Bench Press (Barbell)", catalog)
        assertEquals("Barbell Bench Press - Medium Grip", resolvedBench)

        val resolvedSquat = com.antigravity.ironlog.util.ExerciseDeduplicator.resolveCanonicalName("Squat (Barbell)", catalog)
        assertEquals("Barbell Squat", resolvedSquat)
    }

    @Test
    fun smartOverloadCoach_detectsStallsAndActivatesRpe11Mode() {
        val now = 1_760_000_000_000L
        val dayMs = 86_400_000L
        // Two consecutive flat sessions at 100kg x 5 -> plateau breaker TOP_SET_BACKOFF
        val s1 = WorkoutWithSets(
            workout = WorkoutEntity(1, "Squat A", startedAtEpochMs = now - 6 * dayMs, finishedAtEpochMs = now - 6 * dayMs + 3600_000, durationSeconds = 3600),
            sets = listOf(
                ExerciseSetEntity(1, 1, "Barbell Squat", MuscleGroup.LEGS.name, 1, 5, 100.0, isCompleted = true),
                ExerciseSetEntity(2, 1, "Barbell Squat", MuscleGroup.LEGS.name, 2, 5, 100.0, isCompleted = true),
                ExerciseSetEntity(3, 1, "Barbell Squat", MuscleGroup.LEGS.name, 3, 5, 100.0, isCompleted = true)
            )
        )
        val s2 = WorkoutWithSets(
            workout = WorkoutEntity(2, "Squat B", startedAtEpochMs = now - 2 * dayMs, finishedAtEpochMs = now - 2 * dayMs + 3600_000, durationSeconds = 3600),
            sets = listOf(
                ExerciseSetEntity(4, 2, "Barbell Squat", MuscleGroup.LEGS.name, 1, 5, 100.0, isCompleted = true),
                ExerciseSetEntity(5, 2, "Barbell Squat", MuscleGroup.LEGS.name, 2, 5, 100.0, isCompleted = true),
                ExerciseSetEntity(6, 2, "Barbell Squat", MuscleGroup.LEGS.name, 3, 5, 100.0, isCompleted = true)
            )
        )

        val smart = ProgressiveOverloadEngine.generateSuggestions(
            completedWorkouts = listOf(s1, s2),
            nowEpochMs = now
        )
        val squatSmart = smart.first { it.exerciseName == "Barbell Squat" }
        assertEquals(SuggestionActionType.TOP_SET_BACKOFF, squatSmart.actionType)
        assertTrue(squatSmart.headline.contains("Plateau breaker", ignoreCase = true))

        // RPE 11 Mode pushes every set to failure with aggressive +5kg heavy lower jump
        val rpe11 = ProgressiveOverloadEngine.generateSuggestions(
            completedWorkouts = listOf(s1, s2),
            rpe11Mode = true,
            nowEpochMs = now
        )
        val squatRpe11 = rpe11.first { it.exerciseName == "Barbell Squat" }
        assertEquals(SuggestionActionType.RPE11_FAILURE, squatRpe11.actionType)
        assertTrue(squatRpe11.isRpe11Mode)
        assertEquals(105.0, squatRpe11.suggestedWeightKg, 0.001)
        assertTrue(squatRpe11.headline.contains("failure", ignoreCase = true))
    }

    @Test
    fun themeOverhaulAndCompletionAnimationRouter_pairsDefaultsAndRespectsModes() {
        // Exact user-requested theme <-> default animation pairings
        assertEquals(
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.GAMIFIED_TOAST,
            com.antigravity.ironlog.data.model.ThemeMode.CYBERPUNK.defaultAnimation
        )
        assertEquals(
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.HELLFIRE_SKULL,
            com.antigravity.ironlog.data.model.ThemeMode.ABYSSAL_METAL.defaultAnimation
        )
        assertEquals(
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.PINK_SUPERNOVA,
            com.antigravity.ironlog.data.model.ThemeMode.PASTEL_POP.defaultAnimation
        )

        // Legacy theme & animation names migrate cleanly without crashing
        assertEquals(com.antigravity.ironlog.data.model.ThemeMode.PASTEL_POP, com.antigravity.ironlog.data.model.ThemeMode.fromName("SOFT_BLUSH"))
        assertEquals(com.antigravity.ironlog.data.model.ThemeMode.ABYSSAL_METAL, com.antigravity.ironlog.data.model.ThemeMode.fromName("HELLFIRE_DEMON"))
        assertEquals(com.antigravity.ironlog.data.model.ThemeMode.CYBERPUNK, com.antigravity.ironlog.data.model.ThemeMode.fromName("CYBER_CYAN"))
        assertEquals(com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.IRON_CRUSH, com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.fromName("HEAVY_SLAM"))
        assertEquals(com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.PINK_SUPERNOVA, com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.fromName("CONFETTI"))

        // Router respects OFF, THEME_DEFAULT, multi-select CUSTOM_POOL, and RANDOM
        val disabled = com.antigravity.ironlog.data.model.UserPreferences(completionAnimationsEnabled = false)
        assertEquals(null, com.antigravity.ironlog.ui.components.SetCompletionAnimationRouter.resolveStyle(disabled))

        val pastelDefault = com.antigravity.ironlog.data.model.UserPreferences(
            themeMode = com.antigravity.ironlog.data.model.ThemeMode.PASTEL_POP,
            completionAnimationMode = com.antigravity.ironlog.data.model.CompletionAnimationMode.THEME_DEFAULT
        )
        assertEquals(
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.PINK_SUPERNOVA,
            com.antigravity.ironlog.ui.components.SetCompletionAnimationRouter.resolveStyle(pastelDefault)
        )

        assertEquals(
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.ANIME_CHEER,
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.fromName("anime-cheer")
        )

        val multiSelectPool = setOf(
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.HELLFIRE_SKULL,
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.ANIME_CHEER,
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.BLAST_DOOR,
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.SONIC_DETONATION
        )
        val poolPrefs = pastelDefault.copy(
            completionAnimationMode = com.antigravity.ironlog.data.model.CompletionAnimationMode.CUSTOM_POOL,
            selectedCompletionAnimations = multiSelectPool
        )
        val pickedFromPool = (0..11).mapNotNull {
            com.antigravity.ironlog.ui.components.SetCompletionAnimationRouter.resolveStyle(poolPrefs, it)
        }.toSet()
        assertEquals(multiSelectPool, pickedFromPool)

        val randomPrefs = pastelDefault.copy(
            completionAnimationMode = com.antigravity.ironlog.data.model.CompletionAnimationMode.RANDOM
        )
        val distinctRandom = (0..20).mapNotNull {
            com.antigravity.ironlog.ui.components.SetCompletionAnimationRouter.resolveStyle(randomPrefs, it)
        }.toSet()
        assertTrue("Random mode should produce multiple animation styles", distinctRandom.size >= 7)
    }

    @Test
    fun prEvaluatorPreventsDuplicateSameWeightRepsAndKeepsProgressivePrs() {
        val historyWorkout = WorkoutWithSets(
            workout = WorkoutEntity(
                id = 1L,
                name = "Prev Bench",
                startedAtEpochMs = System.currentTimeMillis() - 7L * 86_400_000L,
                finishedAtEpochMs = System.currentTimeMillis() - 7L * 86_400_000L + 3600_000L,
                durationSeconds = 3600L
            ),
            sets = listOf(
                ExerciseSetEntity(
                    id = 10L,
                    workoutId = 1L,
                    exerciseName = "Barbell Bench Press",
                    muscleGroup = "CHEST",
                    setNumber = 1,
                    reps = 5,
                    weightKg = 100.0,
                    isCompleted = true
                )
            )
        )

        val set1NewPr = ExerciseSetEntity(
            id = 21L,
            workoutId = 2L,
            exerciseName = "Barbell Bench Press",
            muscleGroup = "CHEST",
            setNumber = 1,
            reps = 5,
            weightKg = 105.0,
            isCompleted = true
        )
        assertTrue(
            "105x5 should beat 100x5 historical PR",
            com.antigravity.ironlog.util.PrEvaluator.isSetNewPr(
                candidate = set1NewPr,
                completedWorkouts = listOf(historyWorkout),
                earlierCompletedSetsInCurrentWorkout = emptyList()
            )
        )

        val set2SameWeightReps = set1NewPr.copy(id = 22L, setNumber = 2)
        assertFalse(
            "Repeating 105x5 in the same session must NOT count as another PR",
            com.antigravity.ironlog.util.PrEvaluator.isSetNewPr(
                candidate = set2SameWeightReps,
                completedWorkouts = listOf(historyWorkout),
                earlierCompletedSetsInCurrentWorkout = listOf(set1NewPr)
            )
        )

        val set3Heavier = set1NewPr.copy(id = 23L, setNumber = 3, weightKg = 110.0)
        assertTrue(
            "Increasing weight to 110x5 MUST count as a new PR while keeping set 1 highlighted",
            com.antigravity.ironlog.util.PrEvaluator.isSetNewPr(
                candidate = set3Heavier,
                completedWorkouts = listOf(historyWorkout),
                earlierCompletedSetsInCurrentWorkout = listOf(set1NewPr, set2SameWeightReps)
            )
        )

        // Chronological PR backfill preserves old PR tags even after a future workout beats them
        val workout2 = WorkoutWithSets(
            workout = WorkoutEntity(
                id = 2L,
                name = "Week 2",
                startedAtEpochMs = System.currentTimeMillis() - 3L * 86_400_000L,
                finishedAtEpochMs = System.currentTimeMillis() - 3L * 86_400_000L + 3600_000L,
                durationSeconds = 3600L
            ),
            sets = listOf(set1NewPr, set2SameWeightReps, set3Heavier)
        )
        val workout3 = WorkoutWithSets(
            workout = WorkoutEntity(
                id = 3L,
                name = "Week 3",
                startedAtEpochMs = System.currentTimeMillis() - 86_400_000L,
                finishedAtEpochMs = System.currentTimeMillis() - 86_400_000L + 3600_000L,
                durationSeconds = 3600L
            ),
            sets = listOf(
                ExerciseSetEntity(
                    id = 31L,
                    workoutId = 3L,
                    exerciseName = "Barbell Bench Press",
                    muscleGroup = "CHEST",
                    setNumber = 1,
                    reps = 5,
                    weightKg = 115.0,
                    isCompleted = true
                )
            )
        )
        val prIds = com.antigravity.ironlog.util.PrEvaluator.history(
            listOf(historyWorkout, workout2, workout3), "Auto"
        ).flatMap { it.sets }.filter { it.isPr }.map { it.id }
        assertTrue("Set 1 (105x5) keeps historical PR tag", 21L in prIds)
        assertFalse("Set 2 repeat (105x5) does NOT get PR tag", 22L in prIds)
        assertTrue("Set 3 (110x5) keeps historical PR tag", 23L in prIds)
        assertTrue("Future PR (115x5) gets PR tag", 31L in prIds)
    }

    @Test
    fun weeklySummaryCalculatorComputesMetricsAndHasTenMotivationMessages() {
        assertEquals(10, com.antigravity.ironlog.util.WeeklySummaryCalculator.MOTIVATION_POOL.size)
        val today = java.time.LocalDate.of(2026, 12, 15) // Tuesday
        val zone = java.time.ZoneId.of("UTC")
        val ts = today.atStartOfDay(zone).plusHours(10).toInstant().toEpochMilli()
        val session = WorkoutWithSets(
            workout = WorkoutEntity(
                id = 50L,
                name = "Push Day",
                startedAtEpochMs = ts,
                finishedAtEpochMs = ts + 3600_000L,
                durationSeconds = 3600L
            ),
            sets = listOf(
                ExerciseSetEntity(
                    id = 501L,
                    workoutId = 50L,
                    exerciseName = "Larsen Press",
                    muscleGroup = "CHEST",
                    setNumber = 1,
                    reps = 6,
                    weightKg = 90.0,
                    isCompleted = true,
                    isPr = true
                )
            )
        )
        val report = com.antigravity.ironlog.util.WeeklySummaryCalculator.calculate(
            completedWorkouts = listOf(session),
            weeklyGoal = 4,
            userWeightKg = 80.0,
            dailyStepsEstimate = 8000,
            today = today,
            zoneId = zone
        )
        assertEquals(1, report.workoutsCompleted)
        assertEquals(1, report.prsHitCount)
        assertEquals(540.0, report.totalVolumeKg, 0.01)
        assertTrue(report.workoutCaloriesBurned > 200)
        assertTrue(report.stepCaloriesBurned > 200)
        assertEquals(report.workoutCaloriesBurned + report.stepCaloriesBurned, report.totalCaloriesBurned)
        assertTrue(report.motivationMessage.isNotBlank())
        assertTrue(
            com.antigravity.ironlog.util.WeeklySummaryCalculator.shouldAutoShowWeeklySummary(
                preferredDayOfWeek = 2,
                lastShownIsoWeek = "",
                today = today
            )
        )
        assertFalse(
            com.antigravity.ironlog.util.WeeklySummaryCalculator.shouldAutoShowWeeklySummary(
                preferredDayOfWeek = 7,
                lastShownIsoWeek = "",
                today = today
            )
        )
    }

    @Test
    fun animationSoundThemesStayConstantWithTheirAnimationTheme() {
        assertEquals(
            com.antigravity.ironlog.data.model.ThemeMode.PASTEL_POP,
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.PINK_SUPERNOVA.soundTheme
        )
        assertEquals(
            com.antigravity.ironlog.data.model.ThemeMode.PASTEL_POP,
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.ANIME_CHEER.soundTheme
        )
        assertEquals(
            com.antigravity.ironlog.data.model.ThemeMode.ABYSSAL_METAL,
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.HELLFIRE_SKULL.soundTheme
        )
        assertEquals(
            com.antigravity.ironlog.data.model.ThemeMode.ABYSSAL_METAL,
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.IRON_CRUSH.soundTheme
        )
        assertEquals(
            com.antigravity.ironlog.data.model.ThemeMode.CYBERPUNK,
            com.antigravity.ironlog.data.model.SetCompletionAnimationStyle.CYBERPUNK_MELTDOWN.soundTheme
        )
    }

    @Test
    fun workoutCalendarHelperHandlesRepeatCopyWeekAndCopyMonth() {
        // 1. Repeat once (+7 days) and repeat for whole month (Dec 1 -> Dec 8, 15, 22, 29)
        val dec1 = java.time.LocalDate.of(2026, 12, 1) // Tuesday
        val onceNextWeek = com.antigravity.ironlog.util.WorkoutCalendarHelper.buildRepeatDates(dec1, 7, repeatForWholeMonth = false)
        assertEquals(listOf(java.time.LocalDate.of(2026, 12, 8)), onceNextWeek)

        val wholeMonth = com.antigravity.ironlog.util.WorkoutCalendarHelper.buildRepeatDates(dec1, 7, repeatForWholeMonth = true)
        assertEquals(
            listOf(
                java.time.LocalDate.of(2026, 12, 8),
                java.time.LocalDate.of(2026, 12, 15),
                java.time.LocalDate.of(2026, 12, 22),
                java.time.LocalDate.of(2026, 12, 29)
            ),
            wholeMonth
        )

        // 2. Copy current week (Dec 14 Mon .. Dec 20 Sun) to next week (+7 days)
        val currentWeekEntries = listOf(
            com.antigravity.ironlog.data.local.ScheduledWorkoutEntity("2026-12-15", 10L),
            com.antigravity.ironlog.data.local.ScheduledWorkoutEntity("2026-12-17", 20L),
            com.antigravity.ironlog.data.local.ScheduledWorkoutEntity("2026-12-01", 99L) // outside current week
        )
        val copiedWeek = com.antigravity.ironlog.util.WorkoutCalendarHelper.buildCopyWeekToNextWeek(
            scheduledWorkouts = currentWeekEntries,
            referenceDate = java.time.LocalDate.of(2026, 12, 15)
        )
        assertEquals(2, copiedWeek.size)
        assertEquals("2026-12-22", copiedWeek[0].dateIso)
        assertEquals(10L, copiedWeek[0].templateId)
        assertEquals("2026-12-24", copiedWeek[1].dateIso)
        assertEquals(20L, copiedWeek[1].templateId)

        // 3. Copy December 2026 weekday pattern into January 2027 (Tuesdays remain Tuesdays!)
        val decTuesdays = listOf(
            com.antigravity.ironlog.data.local.ScheduledWorkoutEntity("2026-12-01", 10L),
            com.antigravity.ironlog.data.local.ScheduledWorkoutEntity("2026-12-08", 10L),
            com.antigravity.ironlog.data.local.ScheduledWorkoutEntity("2026-12-15", 10L),
            com.antigravity.ironlog.data.local.ScheduledWorkoutEntity("2026-12-22", 10L)
        )
        val janCopied = com.antigravity.ironlog.util.WorkoutCalendarHelper.buildCopiedMonthSchedule(
            scheduledWorkouts = decTuesdays,
            sourceMonth = java.time.YearMonth.of(2026, 12),
            targetMonth = java.time.YearMonth.of(2027, 1)
        )
        assertEquals(4, janCopied.size)
        assertTrue(janCopied.all { java.time.LocalDate.parse(it.dateIso).dayOfWeek == java.time.DayOfWeek.TUESDAY })
        assertTrue(janCopied.all { it.templateId == 10L })
    }

    @Test
    fun exerciseSearchEngine_matchesOrderIndependentlyAndPrioritizesPerformedExercises() {
        val catalog = listOf(
            ExerciseCatalogEntity(id = 1, name = "Wide-Grip Barbell Bench Press", muscleGroup = MuscleGroup.CHEST.name, primaryMuscle = "Chest", equipment = "barbell"),
            ExerciseCatalogEntity(id = 2, name = "Barbell Bench Press", muscleGroup = MuscleGroup.CHEST.name, primaryMuscle = "Chest", equipment = "barbell"),
            ExerciseCatalogEntity(id = 3, name = "Cable Chest Fly", muscleGroup = MuscleGroup.CHEST.name, primaryMuscle = "Chest", equipment = "cable"),
            ExerciseCatalogEntity(id = 4, name = "Dumbbell Bicep Curl", muscleGroup = MuscleGroup.ARMS.name, primaryMuscle = "Biceps", equipment = "dumbbell"),
            ExerciseCatalogEntity(id = 5, name = "Close-Grip Barbell Bench Press", muscleGroup = MuscleGroup.CHEST.name, primaryMuscle = "Chest", equipment = "barbell")
        )

        // 1. Order-independent keywords: "bench press wide" matches "Wide-Grip Barbell Bench Press"
        val wideSearch = com.antigravity.ironlog.util.ExerciseSearchEngine.searchCatalog(
            catalog = catalog,
            query = "bench press wide"
        )
        assertEquals(1, wideSearch.size)
        assertEquals("Wide-Grip Barbell Bench Press", wideSearch.first().name)

        // 2. Order-independent multi-token: "fly chest cable" matches "Cable Chest Fly"
        val flySearch = com.antigravity.ironlog.util.ExerciseSearchEngine.searchCatalog(
            catalog = catalog,
            query = "fly chest cable"
        )
        assertEquals(1, flySearch.size)
        assertEquals("Cable Chest Fly", flySearch.first().name)

        // 3. Shorthand alias: "db curl" matches "Dumbbell Bicep Curl"
        val dbCurl = com.antigravity.ironlog.util.ExerciseSearchEngine.searchCatalog(
            catalog = catalog,
            query = "db curl"
        )
        assertEquals(1, dbCurl.size)
        assertEquals("Dumbbell Bicep Curl", dbCurl.first().name)

        // 4. Previously performed exercises rank strictly first (both empty query and active query)
        val performedKeys = setOf(
            com.antigravity.ironlog.util.ExerciseDeduplicator.canonicalKey("Wide-Grip Barbell Bench Press")
        )
        val browseDefault = com.antigravity.ironlog.util.ExerciseSearchEngine.searchCatalog(
            catalog = catalog,
            query = "",
            performedKeys = performedKeys
        )
        assertEquals("Wide-Grip Barbell Bench Press", browseDefault.first().name)

        val benchSearch = com.antigravity.ironlog.util.ExerciseSearchEngine.searchCatalog(
            catalog = catalog,
            query = "bench press",
            performedKeys = performedKeys
        )
        assertEquals(3, benchSearch.size)
        assertEquals("Wide-Grip Barbell Bench Press", benchSearch.first().name)
    }

    @Test
    fun workoutCalendarHelper_detectsCompletedWorkoutTodayToClearHighlight() {
        val zone = java.time.ZoneId.of("UTC")
        val today = java.time.LocalDate.of(2026, 12, 15)
        val yesterdayMs = today.minusDays(1).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
        val todayMs = today.atTime(9, 30).atZone(zone).toInstant().toEpochMilli()

        val yesterdaySession = WorkoutWithSets(
            workout = WorkoutEntity(
                id = 1L,
                name = "Yesterday Pull",
                startedAtEpochMs = yesterdayMs,
                finishedAtEpochMs = yesterdayMs + 3600_000L,
                durationSeconds = 3600L
            ),
            sets = emptyList()
        )
        val todaySession = WorkoutWithSets(
            workout = WorkoutEntity(
                id = 2L,
                name = "Today Push",
                startedAtEpochMs = todayMs,
                finishedAtEpochMs = todayMs + 3600_000L,
                durationSeconds = 3600L
            ),
            sets = emptyList()
        )

        assertFalse(
            "Yesterday's workout must not clear today's highlight",
            com.antigravity.ironlog.util.WorkoutCalendarHelper.hasCompletedWorkoutOnDate(
                completedWorkouts = listOf(yesterdaySession),
                date = today,
                zoneId = zone
            )
        )
        assertTrue(
            "Completing a workout today must clear today's highlight",
            com.antigravity.ironlog.util.WorkoutCalendarHelper.hasCompletedWorkoutOnDate(
                completedWorkouts = listOf(yesterdaySession, todaySession),
                date = today,
                zoneId = zone
            )
        )
    }

    @Test
    fun templateDefaultsHelper_defaultsToThreeWorkingSets() {
        // 1. Standard exercise -> 3 sets default
        val fly = com.antigravity.ironlog.util.TemplateDefaultsHelper.buildDefaultDraft(
            name = "Cable Chest Fly",
            muscleGroup = MuscleGroup.CHEST
        )
        assertEquals(3, fly.defaultSets)
        assertEquals(3, fly.resolvedSetPlans().size)
        assertTrue(fly.resolvedSetPlans().all { it.weightKg == 0.0 })

        assertEquals(8, fly.defaultReps)
        val squat = com.antigravity.ironlog.util.TemplateDefaultsHelper.buildDefaultDraft("Barbell Squat", MuscleGroup.LEGS)
        val deadlift = com.antigravity.ironlog.util.TemplateDefaultsHelper.buildDefaultDraft("Barbell Deadlift", MuscleGroup.BACK)
        val bench = com.antigravity.ironlog.util.TemplateDefaultsHelper.buildDefaultDraft("Barbell Bench Press", MuscleGroup.CHEST)

        listOf(squat, deadlift, bench).forEach { draft ->
            assertEquals(3, draft.defaultSets)
            assertTrue(draft.resolvedSetPlans().all { it.reps == 5 && !it.isWarmup })
        }

        // Dumbbell/bodyweight variations stay at 3 sets
        val goblet = com.antigravity.ironlog.util.TemplateDefaultsHelper.buildDefaultDraft("Goblet Squat", MuscleGroup.LEGS)
        assertEquals(3, goblet.defaultSets)

        // 3. Round-trip encode/decode preserves custom individual per-set weights & reps
        val customPlans = listOf(
            com.antigravity.ironlog.data.model.TemplateSetPlan(reps = 12, weightKg = 40.0),
            com.antigravity.ironlog.data.model.TemplateSetPlan(reps = 8, weightKg = 70.0),
            com.antigravity.ironlog.data.model.TemplateSetPlan(reps = 5, weightKg = 95.0),
            com.antigravity.ironlog.data.model.TemplateSetPlan(reps = 10, weightKg = 75.0)
        )
        val encoded = com.antigravity.ironlog.util.TemplateDefaultsHelper.encodeSetPlans(customPlans)
        val decoded = com.antigravity.ironlog.util.TemplateDefaultsHelper.decodeSetPlans(encoded, 3, 10, 0.0)
        assertEquals(customPlans, decoded)
    }
}


