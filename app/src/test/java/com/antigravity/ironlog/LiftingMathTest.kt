package com.antigravity.ironlog

import com.antigravity.ironlog.blocks.BlockTarget
import com.antigravity.ironlog.blocks.effectiveRest
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.util.LiftingMath
import org.junit.Assert.*
import org.junit.Test

class LiftingMathTest {
    private val set = ExerciseSetEntity(1,1,"Squat","LEGS",1,5,100.0)
    @Test fun limitedInventoryAndEmptyBar() {
        val prefs = Equipment(plates = "10:2,7.5:4")
        assertEquals(listOf(7.5,7.5), LiftingMath.load(50.0,prefs).side)
        assertEquals(20.0,LiftingMath.load(10.0,prefs).total,0.001)
        assertEquals(70.0,LiftingMath.load(300.0,prefs).total,0.001)
        assertTrue(LiftingMath.warmups(20.0,prefs).isEmpty())
        assertEquals(listOf(20.0 to 8, 40.0 to 5, 60.0 to 3, 80.0 to 2, 92.5 to 1),
            LiftingMath.warmups(100.0, Equipment()))
    }

    @Test fun rampAdaptsToEquipmentAndSkipsDuplicateOrWorkingLoads() {
        assertEquals(listOf(15.0, 40.0, 60.0, 80.0, 100.0, 120.0, 140.0),
            LiftingMath.warmups(150.0, Equipment(barKg = 15.0)).map { it.first })
        assertEquals(listOf(20.0 to 8), LiftingMath.warmups(22.5, Equipment()))
        assertEquals(listOf(5.0, 10.0, 15.0, 20.0),
            LiftingMath.warmups(25.0, Equipment(), false).map { it.first })
        assertTrue(LiftingMath.warmups(0.0, Equipment(), false).isEmpty())
    }
    @Test fun rampWithBackoffsSurvivesTemplateRoundTrip() {
        val plan = LiftingMath.rampPlan(100.0, 6, Equipment(), true, true)
        assertEquals(listOf(20.0,40.0,60.0,80.0,92.5,100.0,85.0,85.0), plan.map { it.weightKg })
        assertEquals(listOf(8,5,3,2,1,6,6,6), plan.map { it.reps })
        assertEquals(listOf(1,1,1,1,1,2,4,4), plan.map { it.tags })
        val helper = com.antigravity.ironlog.util.TemplateDefaultsHelper
        assertEquals(plan, helper.decodeSetPlans(helper.encodeSetPlans(plan), 3, 5, 0.0))
    }

    @Test fun warmupRestAndPerformedTotals() {
        val plan = LiftingMath.rampPlan(100.0, 5, Equipment(), true, false)
        assertEquals(listOf(8, 5, 3, 2, 1, 5, 5, 5), plan.map { it.reps })
        val rows = plan.mapIndexed { i, p -> set.copy(id = i + 1L, setNumber = i + 1,
            tags = p.tags, weightKg = p.weightKg, reps = p.reps, isCompleted = i < 7) }
        assertEquals(listOf(90, 90, 90, 120, 120, 120, 120, 120), rows.map { LiftingMath.restSeconds(it, rows, 120) })
        val workout = WorkoutWithSets(WorkoutEntity(1, "Legs", startedAtEpochMs = 1), rows)
        assertEquals(7, workout.performedSetCount)
        assertEquals(2, workout.completedSets.size)
        assertEquals(1000.0, workout.totalVolumeKg, 0.001)
        assertEquals(7, com.antigravity.ironlog.util.StatsCalculator.calculate(listOf(workout)).totalCompletedSets)
    }

    @Test fun straightSetsAndUnusableLoads() {
        val work = LiftingMath.rampPlan(75.0, 5, Equipment(), true, false).filterNot { it.isWarmup }
        assertEquals(3, work.size)
        assertTrue(work.all { it.weightKg == 75.0 && it.tags == 0 })
        assertTrue(LiftingMath.rampPlan(22.5, 5, Equipment(), true, true).isEmpty())
        assertTrue(LiftingMath.rampPlan(0.0, 5, Equipment(), false, false).isEmpty())
    }

    @Test fun effortAndFormula() {
        assertEquals(0.863,LiftingMath.fraction(5,10.0),0.0001)
        assertEquals(0.7985,LiftingMath.fraction(5,7.5),0.0001)
        assertEquals(112.5,LiftingMath.estimate(set,"Brzycki"),0.001)
        assertTrue(LiftingMath.estimate(set.copy(rpe=8.0),"Epley") > LiftingMath.estimate(set,"Epley"))
    }
    @Test fun useLastOnlyForAddedOrFreeWorkoutLifts() {
        val a = set.copy(supersetGroupId="x")
        val b = a.copy(id=2, exerciseName="Bench")
        assertFalse(LiftingMath.restAfter(a,listOf(a,b)))
        assertTrue(LiftingMath.restAfter(b,listOf(a.copy(isCompleted=true),b)))
        val active = WorkoutWithSets(WorkoutEntity(2,"A", startedAtEpochMs=2,sourceTemplateId=7),listOf(set))
        val old = WorkoutWithSets(active.workout.copy(id=1,finishedAtEpochMs=1), listOf(set.copy(isCompleted=true)))
        assertTrue(LiftingMath.ghosts(active, listOf(old), setOf("squat")).isEmpty())
        assertEquals(1, LiftingMath.ghosts(active, listOf(old), setOf("bench")).size)
        val free = active.copy(workout = active.workout.copy(sourceTemplateId = null))
        assertEquals(1, LiftingMath.ghosts(free, listOf(old)).size)
        assertTrue(LiftingMath.ghosts(active,listOf(old.copy(workout=old.workout.copy(sourceTemplateId=10)))).isEmpty())
    }

    @Test fun restOverridesAreLocalAndProgrammedTimesPrecedeExerciseDefaults() {
        fun prescribed(role:Int, seconds:Int) = set.copy(tags=role,
            blockTarget=BlockTarget("1","Test",seconds,false,100.0,5,role).encode())
        val top=prescribed(LiftingMath.TOP,240)
        val backoff=prescribed(LiftingMath.BACKOFF,150)
        val warm=prescribed(LiftingMath.WARMUP,90)
        val rows=listOf(warm,top,backoff)
        assertEquals(listOf(90,240,150),rows.map{it.effectiveRest(rows,180)})
        assertEquals(105,top.effectiveRest(rows,180,105))
        assertEquals(240,top.effectiveRest(rows,180,0))
        assertEquals(150,backoff.effectiveRest(rows,180,601))
        assertEquals(135,warm.copy(blockTarget=null).effectiveRest(rows,180))
        assertEquals(180,set.effectiveRest(rows,180))
    }
}
