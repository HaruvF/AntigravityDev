package com.antigravity.ironlog

import android.app.Application
import androidx.room.Room
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.WorkoutRepository
import com.antigravity.ironlog.data.backup.*
import com.antigravity.ironlog.util.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],manifest=Config.NONE,application=Application::class)
class PhaseSixTest {
    private val row=ExerciseSetEntity(0,0,"Bench","CHEST",1,5,100.0,isCompleted=true,targetReps=5,
        notes="Session only",supersetGroupId="AB",rpe=10.0)
    @Test fun retryResumeAndPortableState()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,IronLogDatabase::class.java).allowMainThreadQueries().build()
        try {
            val dao=db.workoutDao()
            val repo=WorkoutRepository(context,dao)
            val w=WorkoutEntity(name="A",startedAtEpochMs=1000)
            val ids=(1..4).map { async(Dispatchers.IO) {dao.startOnce(w,listOf(row.copy(isCompleted=false)))} }.awaitAll()
            assertEquals(1,ids.toSet().size)
            val id=ids.first()
            assertTrue(runCatching { dao.finishWorkout(id,3000,2) }.isFailure)
            val first=dao.getWorkout(id).sets.single()
            dao.updateSet(first.copy(reps=0,tags=32,isCompleted=true))
            val finished=dao.finishWorkout(id,3000,2)
            assertEquals(finished,dao.finishWorkout(id,5000,4))
            assertTrue(dao.reopen(id,10000))
            assertTrue(dao.reopen(id,11000))
            assertEquals(7000L,dao.getWorkout(id).workout.excludedMs)
            assertEquals(first.id,dao.getWorkout(id).sets.single().id)
            dao.finishWorkout(id,12000,4)
            val repeat=repo.repeatWorkout(finished)
            assertFalse(dao.reopen(id,15000))
            val target=dao.getWorkout(repeat).sets.single()
            assertEquals(5,target.reps)
            assertEquals("",target.notes)
            assertNull(target.rpe)
            assertEquals("AB",target.supersetGroupId)
            val archive=DatabaseArchive(db,context)
            val v14=archive.snapshot().put("schema",14)
            for((table,columns) in IronLogDatabase.additions){
                val records=v14.getJSONArray(table)
                for(i in 0 until records.length())columns.forEach { records.getJSONObject(i).remove(it) }
            }
            archive.restore(v14)
            assertNull(dao.findSet(target.id)?.intent)
            assertNull(dao.getWorkout(id).workout.excludedMs)
            val folder=File(context.cacheDir,"isolated")
            archive.roll(folder)
            val raw=org.json.JSONObject(folder.listFiles()!!.single().readText())
            archive.restore(raw)
            assertEquals(target,dao.findSet(target.id))
            assertEquals(2,dao.getAllWorkoutsOnce().size)
            val rows=raw.getJSONArray("exercise_sets")
            rows.put(rows.getJSONObject(0))
            assertTrue(runCatching { archive.restore(raw) }.isFailure)
            assertEquals(2,dao.getAllWorkoutsOnce().size)
        } finally { db.close() }
    }
    @Test fun csvKeepsDoubleSessionsAndPrecision(){
        val starts=listOf(1712123456789L,1712123756789L)
        val sessions=starts.mapIndexed { i,t->
            WorkoutWithSets(WorkoutEntity(i.toLong()+1,"Push",startedAtEpochMs=t,finishedAtEpochMs=t+123456,
                durationSeconds=123),listOf(row))
        }
        val parsed=CsvWorkoutImporter.parse(BackupManager.exportToCsv(sessions)).getOrThrow()
        assertEquals(starts,parsed.workouts.map {it.workout.startedAtEpochMs}.sorted())
        assertEquals(2,parsed.workouts.map{it.workout.exchangeId}.distinct().size)
        assertEquals(123456L,parsed.workouts.first().workout.finishedAtEpochMs!!-starts.last())
    }
    @Test fun rolesSearchAndRounds() {
        val names=listOf("Romanian Deadlift","Overhead Press","Lat Pulldown","Bench Press - Medium Grip","Custom")
        val index=ExerciseSearchEngine.Index(names.map{ExerciseCatalogEntity(name=it,muscleGroup="CHEST")},emptySet(),mapOf("Custom" to "my rig"))
        listOf("RDL","OHP","lat pull down","medium-grip","my rig").forEachIndexed { i,q->
            assertEquals(names[i],index.search(q,null).first().name)
        }
        val sets=(0..1).flatMap{ lane->(1..3).map{n->row.copy(id=(n*10+lane).toLong(),exerciseName="E$lane",setNumber=n,exerciseOrder=lane,isCompleted=false)}}.toMutableList()
        for(id in listOf(10L,11L,20L,21L,30L,31L)){
            val next=SessionRules.nextInGroup(sets,"AB")!!
            assertEquals(id,next.id)
            assertEquals(id%10==1L,LiftingMath.restAfter(next,sets))
            sets[sets.indexOf(next)]=next.copy(isCompleted=true)
        }
        assertNull(SessionRules.nextInGroup(sets,"AB"))
    }
    @Test fun cachedMatchesReplay() {
        val session=WorkoutWithSets(WorkoutEntity(2,"Now",startedAtEpochMs=7),listOf(row.copy(reps=7,targetReps=7,isCompleted=false,rpe=null)))
        for(reps in listOf(5,6,0,7)){
            val history=if(reps==0) emptyList() else listOf(WorkoutWithSets(WorkoutEntity(1,"Earlier",startedAtEpochMs=1,finishedAtEpochMs=3),listOf(row.copy(reps=reps))))
            val index=TrainingTools.Baseline(history,"Auto")
            val next=session.sets.first()
            assertEquals(TrainingTools.repTarget(next,history,session,"Auto"),TrainingTools.repTarget(next,history,session,"Auto",index))
            assertEquals(PrEvaluator.history(history+session.copy(sets=listOf(row)), "Auto").first().sets.first(),index.fork(row.exerciseName).rate(row))
        }
    }
}
