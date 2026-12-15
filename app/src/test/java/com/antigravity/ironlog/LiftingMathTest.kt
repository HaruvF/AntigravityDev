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
        assertEquals(listOf(20.0,50.0,70.0,85.0), LiftingMath.warmups(100.0,Equipment()).map { it.first })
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
