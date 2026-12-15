package com.antigravity.ironlog

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.PrTimeRange
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.util.*
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class FormAndProfileTest {
    @Test fun auditEveryBundledFormCard() {
        val file = File("src/main/assets/exercises_db.json")
        val exercises = Json { ignoreUnknownKeys = true }.decodeFromString<List<BundledExerciseDto>>(file.readText())
        assertTrue(exercises.size >= 941)
        var dumbbells = 0
        for (dto in exercises) {
            val exercise = ExerciseCatalogEntity(name = dto.name, equipment = dto.equipment,
                muscleGroup = dto.muscleGroup, instructions = dto.instructions, isCompound = dto.isCompound)
            val cues = ExerciseGuidanceEngine.buildGuidance(exercise, 80.0, null, WeightUnit.KG).defaultCues
            assertTrue(dto.name, cues.isNotEmpty() && cues.all { it.isNotBlank() })
            val text = cues.joinToString(" ").lowercase()
            assertFalse(dto.name, "unavailable" in text || "no form instructions" in text)
            if (dto.equipment.contains("dumbbell", true) || dto.name.contains("dumbbell", true) ||
                dto.name.contains(" DB ", true)) {
                dumbbells++
                assertFalse(dto.name, "bar" in text)
            }
        }
        assertTrue(dumbbells >= 131)
    }

    @Test fun staleImportsAndDifferentMovementsKeepTheirOwnSetup() {
        fun cues(name: String, equipment: String, instructions: String) = FormCues.forExercise(
            ExerciseCatalogEntity(name = name, equipment = equipment, muscleGroup = "LEGS",
                instructions = instructions)).joinToString(" ").lowercase()
        assertTrue("bench" in cues("Dumbbell Squat To A Bench", "dumbbell", "Raise the bar."))
        assertFalse("bar" in cues("Custom DB squat", "other", "Rest a barbell across your back."))
        assertTrue("sled" in cues("Machine Hack Squat", "machine", "Lower the sled under control."))
        assertTrue("thighs" in cues("Wide-Grip Lat Pulldown", "cable", ""))
        assertTrue("overhead" in cues("Push Press", "barbell", ""))
    }

    @Test fun profileShowsLifetimeWeightAndRepsFromSameCompletedSet() {
        val set = ExerciseSetEntity(1,1,"Bench Press","CHEST",1,10,90.0,isCompleted=true)
        fun session(time: Long, vararg sets: ExerciseSetEntity) = WorkoutWithSets(
            WorkoutEntity(time,"Workout", startedAtEpochMs=time, finishedAtEpochMs=time+1),sets.toList())
        val heavy = set.copy(id=2, exerciseName="Barbell Bench Press - Medium Grip", reps=2, weightKg=100.0)
        val recent = System.currentTimeMillis()
        val history = listOf(session(recent, set, set.copy(weightKg=155.0,isCompleted=false),
            set.copy(tags=1,weightKg=135.0),set.copy(reps=0,weightKg=125.0),
            set.copy(exerciseName="Smith Machine Bench Press",weightKg=180.0)),
            session(1,heavy,heavy.copy(id=3,reps=1)))
        val stats = StatsCalculator.calculate(history,prTimeRange=PrTimeRange.LAST_YEAR)
        assertEquals(heavy,stats.heaviestSets[StatsCalculator.profileKey("Bench Press")])
        assertEquals(90.0, stats.personalRecords.first { it.exerciseName == "Bench Press" }.maxWeightKg, .001)
        assertEquals(180.0,stats.heaviestSets.getValue("smith machine bench press").weightKg,.001)
        assertNotEquals(StatsCalculator.profileKey("Squat"),StatsCalculator.profileKey("Split Squat"))
        assertNotEquals(StatsCalculator.profileKey("Deadlift"),StatsCalculator.profileKey("Romanian Deadlift"))
    }
}
