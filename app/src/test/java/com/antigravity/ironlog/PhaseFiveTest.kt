package com.antigravity.ironlog

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.*
import com.antigravity.ironlog.util.*
import com.antigravity.ironlog.ui.screens.nearest
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class PhaseFiveTest {
    val set=ExerciseSetEntity(1,1,"Squat","LEGS",1,7,100.0,isCompleted=true)
    fun session(i:Long,end:Int=60)=WorkoutWithSets(WorkoutEntity(i,"Legs",startedAtEpochMs=i*86400000,finishedAtEpochMs=i*86400000+end*60000L,sourceTemplateId=1),listOf(set))
    @Test fun achievements(){
        val overview=AchievementsEngine.evaluate(listOf(session(1)),4,stepsToday=4999)
        assertEquals(40,overview.items.map { it.id }.distinct().size)
        val near=nearest(overview.items)
        assertEquals("steps_5k",near.first().id)
        assertTrue(near.none { it.isUnlocked })
        assertEquals(3,near.size)
        val saved=overview.withTrophyDates(mapOf("vol_1m" to 43L))
        assertEquals(43L,saved.items.first { it.id=="vol_1m" }.acquiredAt)
        val logs=listOf(0L,14L).map { WeightLogEntity(recordedAtEpochMs=it*86400000,weightKg=90.0) }
        assertEquals(0,AchievementsEngine.calculateGoalAdherenceWeeks(logs,CalorieGoalMode.MAINTENANCE,ZoneOffset.UTC))
    }
    @Test fun orderedPlates(){
        val prefs=Equipment(plates="20:6,10:2,5:2,0.25:2")
        assertEquals(listOf(5.0),LiftingMath.change(listOf(20.0,20.0),110.0,prefs)!!.add)
        val plan=LiftingMath.change(listOf(20.0,20.0,20.0),110.0,prefs)!!
        assertEquals(listOf(20.0),plan.remove);assertEquals(listOf(5.0),plan.add)
        assertEquals(listOf(5.0,20.0),LiftingMath.change(listOf(20.0,5.0),30.0,prefs)!!.remove)
        assertNull(LiftingMath.change(listOf(5.0,5.0),40.0,prefs))
        assertNull(LiftingMath.change(emptyList(),21.0,prefs))
        assertEquals(listOf(.25),LiftingMath.change(emptyList(),15.5,prefs.copy(barKg=15.0))!!.add)
    }
    @Test fun warmups(){
        val ramp=TrainingTools.warmup("15x8,43x5,43x3,64x3,79x2,89x1",140.0,Equipment(),true,listOf(set.copy(weightKg=60.0,tags=1)))
        assertEquals(listOf(90.0,110.0,125.0),ramp.map { it.first })
        assertTrue(TrainingTools.warmup("110x2",140.0,Equipment(),true,emptyList()).isEmpty())
    }
    @Test fun repTargets(){
        val candidate=set.copy(isCompleted=false,reps=8)
        val current=session(2).copy(sets=emptyList())
        fun target(row:ExerciseSetEntity,session:WorkoutWithSets=current)=TrainingTools.repTarget(row,listOf(session(1)),session,"Auto")
        assertEquals(8,target(candidate));assertNull(target(candidate.copy(tags=8)))
        assertNull(target(candidate.copy(tags=1)));assertNull(target(candidate.copy(notes="5-7")))
        assertNull(target(candidate,current.copy(sets=listOf(set.copy(reps=8)))))
        assertNull(target(candidate,current.copy(sets=listOf(set.copy(weightKg=110.0,reps=8)))))
    }
    @Test fun durations(){
        val plan=WorkoutTemplateWithExercises(WorkoutTemplateEntity(1,"Legs"),listOf(TemplateExerciseEntity(1,1,0,"Squat","LEGS",1)))
        val rows=listOf(session(1),session(2,65),session(3,70),session(4,220))
        assertNull(durationEstimate(plan,rows.take(2)))
        assertEquals("≈ 60–70 min",durationEstimate(plan,rows))
    }
}
