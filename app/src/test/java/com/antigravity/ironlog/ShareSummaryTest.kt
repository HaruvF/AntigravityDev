package com.antigravity.ironlog

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.util.ShareSummary
import org.junit.Assert.*
import org.junit.Test

class ShareSummaryTest {
    private val top = ExerciseSetEntity(1,1,"Bench Press","CHEST",1,5,80.0,isCompleted=true,tags=2)
    private val workout = WorkoutWithSets(WorkoutEntity(2,"Push",startedAtEpochMs=2,finishedAtEpochMs=3,sourceTemplateId=7),
        listOf(top,top.copy(id=2,tags=0,weightKg=70.0,isPr=true,prMask=5,prDelta=2.5),
            top.copy(id=3,tags=1),top.copy(id=4,isCompleted=false)))
    @Test fun includesAllRecordsAndSkipsWarmups() {
        val rows = ShareSummary.rows(workout,WeightUnit.KG)
        assertEquals(2, rows.size)
        assertEquals("Top set", rows.first().detail)
        assertTrue(rows.last().detail.contains("+2.5 kg e1RM"))
        assertTrue(rows.last().detail.contains("Volume PR"))
    }
    @Test fun freeSessionDoesNotAdvanceTheCycle() {
        val previous = workout.copy(workout=workout.workout.copy(id=1,startedAtEpochMs=1))
        val quick = previous.copy(workout=previous.workout.copy(sourceTemplateId=null))
        assertEquals("Cycle 1  ·  Day 2",ShareSummary.rotation(workout,listOf(quick,previous,workout),2))
    }
}
