package com.antigravity.ironlog

import android.app.Application
import androidx.room.Room
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.util.*
import com.antigravity.ironlog.viewmodel.GymActions
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], manifest=Config.NONE, application=Application::class)
class ReplacementTest {
    private val bench = "Barbell Bench Press - Medium Grip"
    private val dbPress = "Dumbbell Bench Press"
    @Test fun rankUsesIdentityAndMovement() {
        fun item(n:String) = ExerciseCatalogEntity(name=n,muscleGroup="CHEST")
        val list=listOf(bench,dbPress,"Smith Machine Bench Press","Cable Fly","Triceps Pushdown","Front Raise","Machine Chest Press").map(::item)
        for (n in listOf(bench,"BB Bench-Press (Medium Grip)")) {
            assertEquals("bench press",ExerciseTaxonomy.classify(item(n)).family)
            assertEquals(setOf(dbPress,"Smith Machine Bench Press","Machine Chest Press"),
                ExerciseTaxonomy.rank(item(n),list,setOf("Cable Fly")).map { it.name }.toSet())
        }
    }

    @Test fun swapReopensWithCorrectAttribution() = runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,IronLogDatabase::class.java).allowMainThreadQueries().build()
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        try {
            val dao=db.workoutDao()
            val gym=GymActions(db,scope,MutableStateFlow(null),MutableStateFlow(emptyList())) { error(it) }
            val past=dao.insertWorkout(WorkoutEntity(name="Import",startedAtEpochMs=1,finishedAtEpochMs=2))
            val id=dao.insertWorkout(WorkoutEntity(name="Active",startedAtEpochMs=3,sourceTemplateId=1))
            val s=ExerciseSetEntity(workoutId=id,exerciseName=bench,muscleGroup="CHEST",setNumber=1,reps=5,weightKg=100.0,exerciseOrder=1)
            dao.insertSet(s.copy(workoutId=past,exerciseName=dbPress,reps=8,weightKg=42.5,isCompleted=true,rpe=10.0))
            val history=(1L..3L).map { i -> WorkoutWithSets(WorkoutEntity(i,"Push",startedAtEpochMs=i,finishedAtEpochMs=i+1),
                listOf(s.copy(notes="5-8",reps=8,isCompleted=true))) }
            val target=ProgressiveOverloadEngine.generateSuggestions(history,nowEpochMs=4).single()
            val pending=dao.insertSet(s.copy(notes="5-8"))
            gym.editValues(pending,100.0,6)
            assertFalse(dao.applyRecommendation(id,target))
            assertEquals(6,dao.findSet(pending)!!.reps)
            dao.deleteSetById(pending)
            val other=dao.insertSet(s.copy(notes="5-8"))
            assertTrue(dao.applyRecommendation(id,target))
            assertEquals(102.5,dao.findSet(other)!!.weightKg,.001)
            assertFalse(dao.applyRecommendation(id,target))
            dao.deleteSetById(other)
            val before=dao.insertSet(s.copy(exerciseName="Row",exerciseOrder=0))
            val first=dao.insertSet(s.copy(isCompleted=true))
            val next=dao.insertSet(s.copy(setNumber=2))
            assertNull(gym.replacePending(dao.findSet(first)!!,dbPress,"CHEST"))
            val row=dao.observeActiveWorkout().first()!!.sets.single { it.id==next }
            assertEquals(dbPress,row.exerciseName)
            assertEquals(42.5,row.weightKg,0.0)
            assertEquals(8,row.reps)
            assertNull(row.rpe)
            assertNull(gym.replacePending(row,"Custom Z","CHEST"))
            assertEquals(0.0,dao.findSet(next)!!.weightKg,0.0)
            assertEquals(bench,dao.findSet(next)!!.originalExercise)
            assertEquals(bench,dao.findSet(first)!!.exerciseName)
            assertEquals("Row",dao.findSet(before)!!.exerciseName)
            assertTrue(dao.getExerciseCatalogOnce().any { it.name=="Custom Z" && it.isCustom })
            val plan=WorkoutTemplateWithExercises(WorkoutTemplateEntity(id=1,title="Active"),
                listOf(TemplateExerciseEntity(templateId=1,exerciseName=bench,muscleGroup="CHEST",orderIndex=1,defaultWeightKg=100.0)))
            val restored=WorkoutPlans.drafts(dao.getWorkout(id),plan)
            assertEquals(listOf("Row",bench),restored.map { it.name })
            assertNull(gym.replacePending(dao.findSet(before)!!,"Cable Row","BACK"))
            assertEquals("Cable Row",dao.findSet(before)!!.exerciseName)
        } finally { scope.cancel(); db.close() }
    }
}
