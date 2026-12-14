package com.antigravity.ironlog

import com.antigravity.ironlog.data.backup.BackupManager
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class BackupManagerTest {

    @Test
    fun jsonExportAndImport_roundTripsWorkoutsAndSets() {
        val original = listOf(
            WorkoutWithSets(
                workout = WorkoutEntity(
                    id = 42,
                    name = "Upper, \"Heavy\" Day",
                    notes = "Felt strong",
                    startedAtEpochMs = 1_700_000_000_000L,
                    finishedAtEpochMs = 1_700_003_600_000L,
                    durationSeconds = 3600
                ),
                sets = listOf(
                    ExerciseSetEntity(
                        id = 10,
                        workoutId = 42,
                        exerciseName = "Barbell Bench Press",
                        muscleGroup = MuscleGroup.CHEST.name,
                        setNumber = 1,
                        reps = 6,
                        weightKg = 80.0,
                        isCompleted = true,
                        completedAtEpochMs = 1_700_001_000_000L
                    )
                )
            )
        )

        val json = BackupManager.exportToJson(original, nowEpochMs = 1_700_004_000_000L)
        val restored = BackupManager.importFromJson(json).getOrThrow()

        assertEquals(1, restored.size)
        assertEquals("Upper, \"Heavy\" Day", restored[0].workout.name)
        assertEquals(3600L, restored[0].workout.durationSeconds)
        assertEquals(1, restored[0].sets.size)
        assertEquals(80.0, restored[0].sets[0].weightKg, 0.001)
        assertEquals(6, restored[0].sets[0].reps)
    }

    @Test
    fun csvExport_escapesQuotesAndConvertsUnits() {
        val sample = listOf(
            WorkoutWithSets(
                workout = WorkoutEntity(
                    id = 1,
                    name = "Push, \"A\"",
                    startedAtEpochMs = 1_700_000_000_000L,
                    finishedAtEpochMs = 1_700_001_800_000L,
                    durationSeconds = 1800
                ),
                sets = listOf(
                    ExerciseSetEntity(
                        id = 1,
                        workoutId = 1,
                        exerciseName = "Bench Press",
                        muscleGroup = MuscleGroup.CHEST.name,
                        setNumber = 1,
                        reps = 10,
                        weightKg = 100.0,
                        isCompleted = true
                    )
                )
            )
        )

        val csv = BackupManager.exportToCsv(sample, WeightUnit.LB, ZoneOffset.UTC)
        val lines = csv.trim().lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].startsWith("workout_name,date,duration_min"))
        assertTrue(lines[1].contains("\"Push, \"\"A\"\"\""))
        assertTrue(lines[1].contains(",220.5,lb,true"))
    }
}
