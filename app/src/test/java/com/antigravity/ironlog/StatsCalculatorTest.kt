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

    @Test
    fun buildLiftProgress_returnsLast30DayBestSetsAndLastYearBestSet() {
        val today = LocalDate.of(2026, 12, 14)
        val zone = ZoneOffset.UTC
        fun dayMs(d: LocalDate) = d.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()

        // 2 years ago: huge old PR (must NOT count as last-year best!)
        val wOld = WorkoutWithSets(
            workout = WorkoutEntity(1, "Old PR", startedAtEpochMs = dayMs(today.minusDays(500)), finishedAtEpochMs = dayMs(today.minusDays(500)) + 3600_000, durationSeconds = 3600),
            sets = listOf(
                ExerciseSetEntity(1, 1, "Bench Press (Barbell)", MuscleGroup.CHEST.name, 1, 3, 130.0, isCompleted = true)
            )
        )
        // 6 months ago: best set in the last year (110kg x 5)
        val w6m = WorkoutWithSets(
            workout = WorkoutEntity(2, "Summer Push", startedAtEpochMs = dayMs(today.minusDays(180)), finishedAtEpochMs = dayMs(today.minusDays(180)) + 3600_000, durationSeconds = 3600),
            sets = listOf(
                ExerciseSetEntity(2, 2, "Bench Press (Barbell)", MuscleGroup.CHEST.name, 1, 8, 90.0, isCompleted = true),
                ExerciseSetEntity(3, 2, "Bench Press (Barbell)", MuscleGroup.CHEST.name, 2, 5, 110.0, isCompleted = true)
            )
        )
        // 20 days ago: in 30d window (95kg x 6)
        val w20d = WorkoutWithSets(
            workout = WorkoutEntity(3, "Push A", startedAtEpochMs = dayMs(today.minusDays(20)), finishedAtEpochMs = dayMs(today.minusDays(20)) + 3600_000, durationSeconds = 3600),
            sets = listOf(
                ExerciseSetEntity(4, 3, "Bench Press (Barbell)", MuscleGroup.CHEST.name, 1, 8, 80.0, isCompleted = true),
                ExerciseSetEntity(5, 3, "Bench Press (Barbell)", MuscleGroup.CHEST.name, 2, 6, 95.0, isCompleted = true)
            )
        )
        // 3 days ago: in 30d window (100kg x 5)
        val w3d = WorkoutWithSets(
            workout = WorkoutEntity(4, "Push B", startedAtEpochMs = dayMs(today.minusDays(3)), finishedAtEpochMs = dayMs(today.minusDays(3)) + 3600_000, durationSeconds = 3600),
            sets = listOf(
                ExerciseSetEntity(6, 4, "Bench Press (Barbell)", MuscleGroup.CHEST.name, 1, 5, 100.0, isCompleted = true)
            )
        )

        val allWorkouts = listOf(w3d, w20d, w6m, wOld)
        val index = StatsCalculator.buildPerformedLiftsIndex(allWorkouts)
        assertEquals(1, index.size)
        assertEquals(4, index.first().sessionCount)

        val progress = StatsCalculator.buildLiftProgress(
            exerciseName = "Bench Press (Barbell)",
            completedWorkouts = allWorkouts,
            today = today,
            zoneId = zone
        )
        assertEquals(4, progress.totalSessionsLogged)
        assertEquals(2, progress.last30DayPoints.size)
        assertEquals(95.0, progress.last30DayPoints[0].weightKg, 0.001)
        assertEquals(100.0, progress.last30DayPoints[1].weightKg, 0.001)
        // Best set in the last year must be 110kg x 5 (not the 500-day-old 130kg set!)
        assertEquals(110.0, progress.bestSetLastYear!!.weightKg, 0.001)
        assertEquals(5, progress.bestSetLastYear!!.reps)
        assertEquals(130.0, progress.bestSetAllTime!!.weightKg, 0.001)
    }
}
