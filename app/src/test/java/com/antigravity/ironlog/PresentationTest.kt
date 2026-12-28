package com.antigravity.ironlog

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.TemplateSetPlan
import com.antigravity.ironlog.ui.screens.*
import com.antigravity.ironlog.util.*
import com.antigravity.ironlog.viewmodel.RestTimerController
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class PresentationTest {
    @Test fun combinedRequiresThreeDifferentDemonstratedLifts() {
        val names=listOf("Barbell Bench Press - Medium Grip","Barbell Squat","Barbell Deadlift")
        val kg=listOf(90.0,140.0,150.0)
        assertEquals(380.0,combined(names,kg)!!,0.0)
        assertNull(combined(names,listOf(null,140.0,150.0)))
        assertNull(combined(names,listOf(0.0,140.0,150.0)))
        assertNull(combined(names.take(2)+"RDL",kg))
        assertNull(combined(names.take(2)+"Squat",kg))
        assertEquals(.75f,LiftGoal("Bench",120.0).progress(90.0),0f)
        assertEquals(1f,LiftGoal("Bench",120.0).progress(140.0),0f)
        assertEquals(0f,LiftGoal("Bench",0.0).progress(90.0),0f)
    }

    @Test fun trendNeedsValidMeasurementsNearBothEndpoints() {
        val day=86400000L
        val now=60*day
        val logs=listOf(now to 91.0,now+day to 100.0,31*day to 92.8,30*day to Double.NaN)
        assertEquals(-1.8,weightSnapshot(logs,now).second!!,.0001)
        assertNull(weightSnapshot(logs.take(2),now).second)
        assertNull(weightSnapshot(logs,now+10*day).second)
        assertNull(weightSnapshot(emptyList(),now).first)
    }

    @Test fun comparisonDoesNotShiftBetweenRolesAndRejectsMissingReps() {
        fun rows(tags:List<Int>)=tags.mapIndexed { i,t ->
            ExerciseSetEntity(i+1L,1,"Squat","LEGS",i+1,5,20.0*(i+1),tags=t,isCompleted=true)
        }
        val previous=WorkoutWithSets(WorkoutEntity(1,"Legs",startedAtEpochMs=1,finishedAtEpochMs=3),
            rows(listOf(1,0,4,0,8,68,0)).map { if(it.id==7L) it.copy(reps=0) else it })
        val active=WorkoutWithSets(WorkoutEntity(2,"Legs",startedAtEpochMs=5,sourceTemplateId=4),
            rows(listOf(0,1,0,68,4,16,0)).map { it.copy(workoutId=2,isCompleted=false) })
        val refs=LiftingMath.references(active,listOf(previous))
        assertEquals(listOf(40.0,20.0,80.0,120.0,60.0,null,null),active.sets.map { refs[it.id]?.weightKg })
        val drop=listOf(TemplateSetPlan(8,50.0,false,68))
        assertEquals(drop,TemplateDefaultsHelper.decodeSetPlans(TemplateDefaultsHelper.encodeSetPlans(drop),1,1,0.0))
    }

    @Test fun pausedTimerCanBeRestoredAdjustedAndSkipped() = runTest {
        val timer=RestTimerController(this)
        timer.start(90,4)
        timer.togglePause()
        timer.adjustSeconds(30)
        val paused=timer.state.value
        assertEquals(120,paused.remainingSeconds)
        assertNull(paused.endsAt)
        timer.restore(null,paused.totalSeconds,paused.remainingSeconds,paused.anchorSetId)
        assertEquals(4L,timer.state.value.anchorSetId)
        timer.togglePause()
        assertNotNull(timer.state.value.endsAt)
        timer.adjustSeconds(-200)
        assertFalse(timer.state.value.isVisible)
        assertEquals(0,timer.state.value.remainingSeconds)
    }
}
