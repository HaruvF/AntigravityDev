package com.antigravity.ironlog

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
        assertEquals(listOf(20.0 to 8, 40.0 to 8, 60.0 to 5, 80.0 to 5),
            LiftingMath.warmups(100.0, Equipment()))
    }

    @Test fun rampAdaptsToEquipmentAndSkipsDuplicateOrWorkingLoads() {
        assertEquals(listOf(15.0, 60.0, 90.0, 120.0),
            LiftingMath.warmups(150.0, Equipment(barKg = 15.0)).map { it.first })
        assertEquals(listOf(20.0 to 8), LiftingMath.warmups(22.5, Equipment()))
        assertEquals(listOf(5.0, 10.0, 15.0, 20.0),
            LiftingMath.warmups(25.0, Equipment(), false).map { it.first })
        assertTrue(LiftingMath.warmups(0.0, Equipment(), false).isEmpty())
    }
    @Test fun effortAndFormula() {
        assertEquals(0.863,LiftingMath.fraction(5,10.0),0.0001)
        assertEquals(0.7985,LiftingMath.fraction(5,7.5),0.0001)
        assertEquals(112.5,LiftingMath.estimate(set,"Brzycki"),0.001)
        assertTrue(LiftingMath.estimate(set.copy(rpe=8.0),"Epley") > LiftingMath.estimate(set,"Epley"))
    }
    @Test fun roundsAndGhostsStayInSlot() {
        val a = set.copy(supersetGroupId="x")
        val b = a.copy(id=2, exerciseName="Bench")
        assertFalse(LiftingMath.restAfter(a,listOf(a,b)))
        assertTrue(LiftingMath.restAfter(b,listOf(a.copy(isCompleted=true),b)))
        val active = WorkoutWithSets(WorkoutEntity(2,"A", startedAtEpochMs=2,sourceTemplateId=7),listOf(set))
        val old = WorkoutWithSets(active.workout.copy(id=1,finishedAtEpochMs=1), listOf(set.copy(isCompleted=true)))
        assertEquals(1,LiftingMath.ghosts(active,listOf(old)).size)
        assertTrue(LiftingMath.ghosts(active,listOf(old.copy(workout=old.workout.copy(sourceTemplateId=10)))).isEmpty())
    }
}
