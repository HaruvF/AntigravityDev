package com.antigravity.ironlog

import com.antigravity.ironlog.data.backup.CsvWorkoutImporter
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.*
import com.antigravity.ironlog.util.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CalculationReliabilityTest {
    private val row = ExerciseSetEntity(1,1,"Bench Press","CHEST",1,5,100.0,isCompleted=true)
    private fun session(t: Long, vararg sets: ExerciseSetEntity) =
        WorkoutWithSets(WorkoutEntity(t,"Day",startedAtEpochMs=t,finishedAtEpochMs=t+1,sourceTemplateId=1),sets.toList())

    @Test fun outlierDoesNotBecomeTheRecordBaseline() {
        val index = PrEvaluator.Index("Auto")
        assertEquals(0,index.add(row).mask)
        assertEquals(0,index.add(row.copy(weightKg=250.0)).mask)
        assertEquals(7,index.add(row.copy(weightKg=110.0)).mask)
    }

    @Test fun importedReserveConvertsOnce() {
        val text = """Date,Workout,Exercise,Set,kg,Reps,RPE,RIR
2025-01-01,A,Bench,1,100,5,,1.5
2025-01-01,A,Bench,2,100,5,9,2"""
        val work = CsvWorkoutImporter.parse(text).getOrThrow().workouts.single()
        assertEquals(listOf(8.5,9.0), work.sets.map { it.rpe })
    }

    @Test fun sharedEstimates() {
        javaClass.getResourceAsStream("/strength.csv")!!.bufferedReader().useLines { lines ->
            lines.drop(1).forEach { line ->
                val a = line.split(',')
                val s = row.copy(exerciseName=a[0],weightKg=a[2].toDouble(),reps=a[3].toInt(),
                    rpe=a[4].toDoubleOrNull(),tags=a[5].toInt(),targetReps=a[6].toIntOrNull())
                assertEquals(line,a[7].toDouble(),LiftingMath.estimate(s,a[1]),0.000001)
            }
        }
    }

    @Test fun effortIsLocalAndSwapUsesOnlyComparableRows() {
        val pending = row.copy(isCompleted=false)
        val past = row.copy(exerciseName="Press",rpe=10.0,tags=32,weightKg=40.0)
        val accepted = WorkoutPlans.accept(pending,past)
        assertNull(accepted.rpe)
        assertEquals(0,accepted.tags)
        assertEquals(8.0,WorkoutPlans.accept(pending.copy(rpe=8.0),past).rpe!!,0.0)
        val history = listOf(past.copy(tags=1),past.copy(tags=8),past.copy(reps=0),past,past.copy(workoutId=2,weightKg=20.0))
        val swapped = WorkoutPlans.replace(listOf(pending),"Press","CHEST",history).single()
        assertEquals(40.0,swapped.weightKg,0.0)
        assertNull(swapped.rpe)
        assertEquals(row.exerciseName,swapped.originalExercise)
        assertEquals(0.0,WorkoutPlans.replace(listOf(pending),"Other","BACK",history).single().weightKg,0.0)
        assertThrows(IllegalArgumentException::class.java) { WorkoutPlans.replace(listOf(row),"Other","BACK",history) }
    }

    @Test fun effortAndDeclinesGuardLoadChanges() {
        fun suggestions(s: ExerciseSetEntity) = ProgressiveOverloadEngine.generateSuggestions(
            listOf(session(2,s,s,s),session(1,row.copy(targetReps=s.targetReps),row.copy(targetReps=s.targetReps),row.copy(targetReps=s.targetReps))),nowEpochMs=3)
        fun allows(s: ExerciseSetEntity) = StatsCalculator.calculate(
            listOf(session(2,s),session(1,row))).personalRecords.single().allowIncrease
        assertFalse(allows(row.copy(tags=32)))
        assertFalse(allows(row.copy(reps=4)))
        assertFalse(allows(row.copy(reps=0)))
        assertTrue(allows(row.copy(rpe=10.0)))
        assertTrue(ProgressiveOverloadEngine.generateSuggestions(listOf(
            session(2,row,row,row.copy(weightKg=95.0)),session(1,row,row,row)),nowEpochMs=3).isEmpty())
        assertFalse(suggestions(row.copy(reps=4)).single().canApply)
        assertFalse(suggestions(row.copy(targetReps=6)).single().canApply)
        assertFalse(suggestions(row.copy(tags=32)).single().canApply)
        assertFalse(suggestions(row.copy(reps=0)).single().canApply)
        assertFalse(row.copy(rpe=10.0,targetReps=5,tags=32).missedTarget)
        assertTrue(row.copy(rpe=10.0,targetReps=6).missedTarget)
        assertFalse(suggestions(row.copy(rpe=10.0,targetReps=5)).isEmpty())
    }

    @Test fun fractionalSetsAndCloseGrip() {
        val stats = StatsCalculator.calculate(listOf(session(1,row,row,row,row,row.copy(tags=1),row.copy(reps=0))))
        val counts = stats.weeklyMuscleRecords.last().setsByRegion
        assertEquals(3.2,counts.getValue(BodyHeatmapRegion.TRICEPS),1e-8)
        assertEquals(2.8,counts.getValue(BodyHeatmapRegion.SHOULDERS),1e-8)
        val pull = BodyHeatmapRegion.classifyWeighted("Close-Grip Lat Pulldown","Lats",MuscleGroup.BACK)
        assertTrue(pull.contains(BodyHeatmapRegion.LATS to 1.0))
        assertFalse(pull.contains(BodyHeatmapRegion.TRICEPS to 1.0))
    }

    @Test fun historicalWeightsNeverLookAhead() {
        val prefs = Equipment()
        val logs = listOf(WeightLogEntity(1,2,80.0),WeightLogEntity(2,4,90.0),WeightLogEntity(3,3,Double.NaN))
        val measurement = BodyMeasurementEntity(1,1,70.0,180.0,80.0,36.0,estimatedBodyFatPct=12.0,leanBodyMassKg=61.6)
        fun point(t: Long) = StrengthAnalytics.trends(listOf(session(t,row)),listOf(measurement),prefs,true,
            row.exerciseName,0,weightLogs=logs).single()
        val incomplete = session(2,row,row.copy(exerciseName="Squat"),row.copy(exerciseName="Deadlift",reps=0))
        assertNull(StrengthAnalytics.trends(listOf(incomplete),listOf(measurement),prefs,true,null,0).single().max)
        assertNull(point(0).dots)
        assertNull(point(0).gl)
        assertEquals(StrengthAnalytics.dots(point(3).max!!,80.0,false),point(3).dots!!,0.00001)
        assertEquals(StrengthAnalytics.gl(point(4).max!!,90.0,false,false),point(4).gl!!,0.00001)
    }

    @Test fun importedHistoryAndLifetimeRecordsSurviveWindowChanges() {
        val text = """date,workout,exercise,set,kg,reps,rpe,tag mask,target_reps
2020-01-01,A,Bench,1,120,5,10,0,5
2025-01-01,B,Bench,1,180,5,9,1,5
2025-01-01,B,Bench,2,105,5,10,32,5
2025-01-02,C,Bench,1,110,5,10,0,5"""
        val workouts = CsvWorkoutImporter.parse(text,fallbackZoneId=ZoneOffset.UTC).getOrThrow().workouts
        val stats = StatsCalculator.calculate(workouts,today=LocalDate.of(2025,2,1),prTimeRange=PrTimeRange.LAST_YEAR)
        assertEquals(110.0,stats.personalRecords.single().maxWeightKg,0.0)
        fun latest(input: List<WorkoutWithSets>) = PrEvaluator.history(input,"Auto").first().sets.single()
        assertFalse(latest(workouts).isPr)
        assertEquals(7,latest(workouts.dropLast(1)).prMask)
        assertEquals(32,workouts[1].sets.last().tags)
        assertEquals(5,workouts[1].sets.last().targetReps)
        assertEquals(0,StrengthAnalytics.records(row.copy(id=3,tags=8),listOf(row),"Auto").mask)
    }
}
