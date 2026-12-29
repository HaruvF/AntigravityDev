package com.antigravity.ironlog

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.util.*
import org.junit.Assert.*
import org.junit.Test

class AdaptiveTest {
    private val day=86400000L
    private val row=ExerciseSetEntity(1,1,"Bench","CHEST",1,8,100.0,isCompleted=true,targetReps=5,notes="5-8")
    private fun work(t:Long,rows:List<ExerciseSetEntity>)=WorkoutWithSets(
        WorkoutEntity(t,"A",startedAtEpochMs=t,finishedAtEpochMs=t+1),rows)

    @Test fun acceptedEvidence() {
        val rec=ProgressiveOverloadEngine.generateSuggestions((1..3).map { work(it*day,listOf(row)) },nowEpochMs=4*day).single()
        val intent=AcceptedTarget.encode(rec.copy(targets=listOf(8),suggestedWeightKg=102.5,status=Performance.READY),row,0,"batch")
        javaClass.getResourceAsStream("/accepted.csv")!!.bufferedReader().readLines().drop(1).forEach {
            val (r,w,t,result)=it.split(",")
            val actual=row.copy(intent=intent,reps=r.toInt(),weightKg=w.toDouble(),tags=t.toInt(),targetReps=8,rpe=10.0)
            assertEquals(result,AcceptedTarget.attempt(listOf(actual),5*day,"5-8")?.let{ if(it.second) "hit" else "miss" } ?: "exclude")
            assertNull(AcceptedTarget.attempt(listOf(actual),day,"5-8"))
        }
        assertFalse(AcceptedTarget.slow(2,0))
        assertTrue(AcceptedTarget.slow(3,1))
    }

    @Test fun sharedProgressions() {
        javaClass.getResourceAsStream("/progression.csv")!!.bufferedReader().readLines().drop(1).forEach { line ->
            val f=line.split(',')
            val sessions=f[3].split(';').mapIndexed { i,r ->
                work((i+1)*f[7].toLong()*day,r.mapIndexed { n,ch ->
                    row.copy(exerciseName=f[1],notes=f[2],reps=ch.digitToInt(),setNumber=n+1,
                        rpe=f[4].toDouble().takeIf { it>0 },tags=f[5].toInt(),targetReps=f[6].toInt(),weightKg=f[8].toDouble())
                })
            }
            val equipment=when(f[0]) {
                "limited" -> Equipment(plates="20:4")
                "micro" -> Equipment(plates="20:4,0.5:2",incrementKg=1.0)
                else -> Equipment()
            }
            val cut=f[0]=="cut"
            val result=ProgressiveOverloadEngine.generateSuggestions(sessions,nowEpochMs=sessions.last().workout.startedAtEpochMs+1,
                equipment=equipment,cutting=cut,weights=if(cut) listOf(7*day to 85.0,28*day to 82.0) else emptyList()).singleOrNull()
            assertEquals(line,f[9],result?.status?.name?:"INSUFFICIENT")
            if(result!=null){
                assertEquals(line,f[10].toDouble(),result.suggestedWeightKg,.0001)
                assertEquals(line,f[11],result.targets.joinToString(""))
                if(cut)assertTrue(result.headline.contains("body weight"))
            }
        }
    }

    @Test fun editsAndVariationInvalidateReadiness() {
        val history=(1L..3L).map { work(it*day,listOf(row)) }
        fun status(h:List<WorkoutWithSets>)=ProgressiveOverloadEngine.generateSuggestions(h,nowEpochMs=4*day).singleOrNull()
        val ready=status(history)!!
        assertTrue(ready.canApply)
        assertFalse(status(history.drop(1))!!.canApply)
        assertNull(status(history.take(2)+work(3*day,listOf(row.copy(tags=8)))))
        assertEquals(Performance.TEMPORARY,status(history.take(2)+work(3*day,listOf(row.copy(reps=4))))!!.status)
        val pending=row.copy(isCompleted=false)
        for (locked in listOf(row,pending.copy(manualTarget=true),pending.copy(manualTarget=null),
            pending.copy(tags=8),pending.copy(notes="3x5"),pending.copy(weightKg=90.0))) {
            assertTrue(ProgressiveOverloadEngine.applicable(ready,listOf(locked),true).isEmpty())
        }
        assertEquals(listOf(pending),ProgressiveOverloadEngine.applicable(ready,listOf(pending),true))
    }

    @Test fun supportingSetsAndEffortChangeTheRecommendation() {
        val engine=ProgressiveOverloadEngine
        assertNull(engine.range("RPE 7-9"))
        assertNull(engine.range("rest 2-3 min"))
        val h=(1L..3L).map { i ->
            work(i*day,listOf(row.copy(tags=1),row.copy(tags=2,setNumber=2),
                row.copy(tags=4,weightKg=80.0,setNumber=3)))
        }
        fun review(h:List<WorkoutWithSets>)=engine.generateSuggestions(h,nowEpochMs=4*day).single()
        assertEquals(Performance.READY,review(h).status)
        val bad=h.last().copy(sets=h.last().sets.map { if(it.tags==4)it.copy(reps=3) else it })
        assertFalse(review(h.take(2)+bad).canApply)
        val pending=h.last().sets.map { it.copy(isCompleted=false) }
        assertEquals(2,engine.applicable(review(h),pending,true).single().tags)
        assertTrue(engine.applicable(review(h),pending.map { it.copy(notes="8-12 reps") },true).isEmpty())
        assertEquals(Performance.IMPROVING,review(listOf(work(day,listOf(row.copy(rpe=10.0))),
            work(2*day,listOf(row.copy(rpe=9.0))))).status)
        val across=(1L..3L).map { i -> work(i*day,listOf(row,row.copy(exerciseName="Squat")).map { it.copy(reps=9-i.toInt()) }) }
        assertTrue(engine.generateSuggestions(across,nowEpochMs=4*day).all { it.status==Performance.FATIGUE })
        assertTrue(engine.generateSuggestions(h,nowEpochMs=40*day).isEmpty())
    }
}
