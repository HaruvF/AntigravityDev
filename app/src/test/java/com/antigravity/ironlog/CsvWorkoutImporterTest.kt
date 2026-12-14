package com.antigravity.ironlog

import com.antigravity.ironlog.data.backup.CsvWorkoutImporter
import com.antigravity.ironlog.util.BodyMetricsCalculator
import com.antigravity.ironlog.util.OutlierFilter
import com.antigravity.ironlog.util.ProgressiveOverloadEngine
import com.antigravity.ironlog.util.StatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset

class CsvWorkoutImporterTest {

    @Test
    fun parse_standard2026Format_parsesSetsDurationNotesAndTimezone() {
        val sample = """
            Date,Timezone,Workout,Workout Duration (s),Group,Exercise,Set,Weight (kg),Reps,RPE,Distance (m),Duration (s),Rest Timer (s),Workout Notes,Exercise Notes
            2026-12-14 07:01:10,Europe/Prague (+01:00) [device],Morning Workout,3512,,Deadlift (Barbell),1,100,5,8.5,,,120,"Great morning session, felt locked in",
            2026-12-14 07:01:10,Europe/Prague (+01:00) [device],Morning Workout,3512,,Plank,1,,,,,60,,,
        """.trimIndent()

        val result = CsvWorkoutImporter.parse(sample).getOrThrow()
        assertEquals(1, result.workouts.size)
        assertEquals(2, result.totalSets)
        assertEquals("Morning Workout", result.workouts[0].workout.name)
        assertEquals(3512L, result.workouts[0].workout.durationSeconds)
        assertEquals("Great morning session, felt locked in", result.workouts[0].workout.notes)

        val deadlift = result.workouts[0].sets[0]
        assertEquals(100.0, deadlift.weightKg, 0.001)
        assertEquals(5, deadlift.reps)
        assertEquals(8.5, deadlift.rpe ?: 0.0, 0.001)

        val plank = result.workouts[0].sets[1]
        assertEquals(60, plank.durationSeconds)
        assertEquals("CORE", plank.muscleGroup)
    }

    @Test
    fun parse_legacySemicolonPoundsFormat_convertsToKg() {
        val legacy = """
            Date;Workout Name;Duration;Exercise Name;Set Order;Weight (lb);Reps;Notes
            2024-05-01 18:00:00;Push Day;1h 15m;Bench Press (Barbell);1;220.46;8;Clean rep
        """.trimIndent()

        val result = CsvWorkoutImporter.parse(legacy, fallbackZoneId = ZoneOffset.UTC).getOrThrow()
        assertEquals(1, result.workouts.size)
        assertEquals(4500L, result.workouts[0].workout.durationSeconds)
        assertEquals(100.0, result.workouts[0].sets[0].weightKg, 0.1)
    }

    @Test
    fun parse_attachedRealCsv_keepsSeatedRow101KgAndExcludesRealTypos() {
        val realFile = File("/home/antigravity/upload/a96b40e6-4722-4739-8efb-cd7edfcaecb3/strong_workouts_20261214_093112.csv")
        if (!realFile.exists()) return

        val raw = realFile.readText(Charsets.UTF_8)
        val result = CsvWorkoutImporter.parse(raw).getOrThrow()

        assertEquals(361, result.workouts.size)
        assertEquals(9121, result.totalSets)

        val outliers = OutlierFilter.findOutlierSets(result.workouts)
        // Seated Row (Cable) 101kg x 5 MUST NOT be excluded!
        assertFalse(
            "Seated Row (Cable) 101kg x 5 must NOT be excluded as outlier",
            outliers.any { it.exerciseName == "Seated Row (Cable)" && it.weightKg == 101.0 }
        )
        // 753kg Seated Leg Curl, 258kg DB Incline, 105-rep Chest Fly, and 259-rep Squat MUST be excluded!
        assertTrue(outliers.any { it.exerciseName == "Seated Leg Curl (Machine)" && it.weightKg == 753.0 })
        assertTrue(outliers.any { it.exerciseName == "Incline Bench Press (Dumbbell)" && it.weightKg == 258.0 })
        assertTrue(outliers.any { it.exerciseName == "Chest Fly" && it.reps == 105 })
        assertTrue(outliers.any { it.exerciseName == "Squat (Barbell)" && it.reps == 259 })

        val stats = StatsCalculator.calculate(
            completedWorkouts = result.workouts,
            today = LocalDate.of(2026, 12, 14),
            zoneId = ZoneOffset.ofHours(1)
        )
        assertTrue(stats.personalRecords.none { it.maxWeightKg > 300.0 })
        assertTrue(stats.personalRecords.any { it.exerciseName == "Seated Row (Cable)" && it.maxWeightKg == 101.0 })
        assertTrue(stats.weeklyMuscleRecords.size > 50)

        val suggestions = ProgressiveOverloadEngine.generateSuggestions(result.workouts)
        assertTrue(suggestions.isNotEmpty())

        val maintenance = BodyMetricsCalculator.calculateDailyMaintenance(
            weightKg = 80.0,
            heightCm = 180.0,
            age = 28,
            isFemale = false,
            leanBodyMassKg = 68.0,
            stepsToday = 8000,
            completedWorkouts = result.workouts,
            catalogLookup = emptyMap(),
            today = LocalDate.of(2026, 12, 14),
            zoneId = ZoneOffset.ofHours(1)
        )
        assertTrue(maintenance.workoutCaloriesKcal > 150)
    }
}
