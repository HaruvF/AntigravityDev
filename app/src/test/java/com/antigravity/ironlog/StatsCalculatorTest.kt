package com.antigravity.ironlog

import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.util.StatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatsCalculatorTest {

    @Test
    fun calculateOneRepMaxKg_epleyFormulaMatchesExpected() {
        assertEquals(100.0, StatsCalculator.calculateOneRepMaxKg(100.0, 1), 0.001)
        assertEquals(116.0, StatsCalculator.calculateOneRepMaxKg(100.0, 6), 0.01)
        assertTrue(StatsCalculator.calculateOneRepMaxKg(100.0, 15) < 135.0)
        assertEquals(0.0, StatsCalculator.calculateOneRepMaxKg(0.0, 10), 0.001)
    }

    @Test
    fun calculate_computesVolumeStreakAndPersonalRecords() {
        val today = LocalDate.of(2026, 12, 14) // Monday
        val zone = ZoneOffset.UTC

        val thisWeekStartMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val lastWeekStartMs = today.minusWeeks(1).atStartOfDay(zone).toInstant().toEpochMilli()

        val w1 = WorkoutWithSets(
            workout = WorkoutEntity(
                id = 1,
                name = "Push Day",
                startedAtEpochMs = lastWeekStartMs,
                finishedAtEpochMs = lastWeekStartMs + 3000_000,
                durationSeconds = 3000
            ),
            sets = listOf(
                ExerciseSetEntity(
                    id = 1,
                    workoutId = 1,
                    exerciseName = "Barbell Bench Press",
                    muscleGroup = MuscleGroup.CHEST.name,
                    setNumber = 1,
                    reps = 8,
                    weightKg = 60.0,
                    isCompleted = true
                ),
                ExerciseSetEntity(
                    id = 2,
                    workoutId = 1,
                    exerciseName = "Barbell Bench Press",
                    muscleGroup = MuscleGroup.CHEST.name,
                    setNumber = 2,
                    reps = 10,
                    weightKg = 60.0,
                    isCompleted = false // incomplete set should be excluded
                )
            )
        )

        val w2 = WorkoutWithSets(
            workout = WorkoutEntity(
                id = 2,
                name = "Leg Day",
                startedAtEpochMs = thisWeekStartMs,
                finishedAtEpochMs = thisWeekStartMs + 3600_000,
                durationSeconds = 3600
            ),
            sets = listOf(
                ExerciseSetEntity(
                    id = 3,
                    workoutId = 2,
                    exerciseName = "Barbell Squat",
                    muscleGroup = MuscleGroup.LEGS.name,
                    setNumber = 1,
                    reps = 5,
                    weightKg = 100.0,
                    isCompleted = true
                )
            )
        )

        val summary = StatsCalculator.calculate(
            completedWorkouts = listOf(w2, w1),
            today = today,
            zoneId = zone,
            weeksToShow = 4
        )

        assertEquals(2, summary.totalWorkouts)
        assertEquals(2, summary.totalCompletedSets)
        assertEquals(980.0, summary.totalVolumeKg, 0.001)
        assertEquals(55, summary.averageDurationMinutes)
        assertEquals(2, summary.currentWeeklyStreak)
        assertEquals(4, summary.weeklyBuckets.size)
        assertEquals(500.0, summary.weeklyBuckets.last().volumeKg, 0.001)
        assertEquals(2, summary.muscleGroupBreakdown.size)
        assertEquals("Barbell Squat", summary.personalRecords.first().exerciseName)
        assertTrue(summary.personalRecords.first().estimatedOneRepMaxKg in 112.0..115.0)
    }

    @Test
    fun formatDuration_formatsMinutesAndHoursCleanly() {
        assertEquals("01:30", StatsCalculator.formatDuration(90))
        assertEquals("1:05:09", StatsCalculator.formatDuration(3909))
    }
}
