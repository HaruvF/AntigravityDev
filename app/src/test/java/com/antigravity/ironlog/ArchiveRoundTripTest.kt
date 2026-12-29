package com.antigravity.ironlog

import android.app.Application
import com.antigravity.ironlog.ui.screens.storedGoals
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import com.antigravity.ironlog.data.WorkoutRepository
import com.antigravity.ironlog.data.backup.DatabaseArchive
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.preferences.UserPreferencesRepository
import com.antigravity.ironlog.viewmodel.GymActions
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class ArchiveRoundTripTest {
    @Test fun isolatedDatabaseAndSettingsRoundTrip() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, IronLogDatabase::class.java).allowMainThreadQueries().build()
        val dao = db.workoutDao()
        val archive = DatabaseArchive(db, context)
        val prefs = UserPreferencesRepository(context)
        val goals = context.getSharedPreferences("lift_goals", 0)
        val notes = context.getSharedPreferences("next_workout_notes", 0)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val gym = GymActions(db, scope, MutableStateFlow(null), MutableStateFlow(emptyList())) {}
            val repo = WorkoutRepository(context, dao)
            val old = dao.insertWorkout(WorkoutEntity(name="Old",startedAtEpochMs=1,finishedAtEpochMs=10))
            val active = dao.insertWorkout(WorkoutEntity(name="New",startedAtEpochMs=20,restPaused=40))
            val row = ExerciseSetEntity(workoutId=old,exerciseName="Squat",muscleGroup="LEGS",
                setNumber=1,weightKg=100.0,reps=5,rpe=10.0,tags=32,isCompleted=true,targetReps=5)
            dao.insertSet(row)
            val first = dao.insertSet(row.copy(workoutId=active,isCompleted=false,rpe=null,tags=0))
            val second = dao.insertSet(row.copy(workoutId=active,isCompleted=false,weightKg=110.0,setNumber=2,tags=0))
            val backoff = dao.insertSet(row.copy(workoutId=active,isCompleted=false,weightKg=80.0,setNumber=3,tags=4))
            val manual=dao.insertSet(row.copy(workoutId=active,exerciseName="Press",exerciseOrder=1,tags=1,weightKg=20.0))
            val top=dao.insertSet(row.copy(workoutId=active,exerciseName="Press",exerciseOrder=1,tags=2,setNumber=2,isCompleted=false,rpe=null))
            suspend fun press()=dao.getWorkout(active).sets.filter { it.exerciseName=="Press" }.sortedBy { it.setNumber }
            val originalWarmup=dao.findSet(manual)
            gym.warmup(press(),listOf(40.0 to 5))
            withTimeout(5000){while(press().size!=3)delay(10)}
            assertEquals(originalWarmup,dao.findSet(manual))
            assertEquals(listOf(1,129,2),press().map { it.tags })
            gym.warmup(press(),emptyList())
            withTimeout(5000){while(press().size!=2)delay(10)}
            assertEquals(listOf(manual,top),press().map { it.id })
            dao.deleteSetById(manual);dao.deleteSetById(top)
            gym.editValues(second, 112.5, 4)
            gym.editValues(first, 105.0, 5)
            assertEquals(112.5, dao.findSet(second)!!.weightKg, 0.0)
            assertEquals(80.0, dao.findSet(backoff)!!.weightKg, 0.0)
            assertTrue(gym.complete(first,true)!!.isPr)
            assertTrue(gym.complete(second,true)!!.isPr)
            gym.editValues(first, 120.0, 5)
            assertFalse(dao.findSet(second)!!.isPr)
            gym.complete(first,false)
            assertTrue(dao.findSet(second)!!.isPr)
            repo.deleteSet(dao.findSet(first)!!)
            dao.saveEquipment(Equipment(incrementKg=1.25))
            dao.insertWeightLog(WeightLogEntity(weightKg=82.0,note="test"))
            dao.insertBodyMeasurement(BodyMeasurementEntity(1,1,82.0,175.0,87.0,37.0,estimatedBodyFatPct=15.0,leanBodyMassKg=69.7))
            dao.upsertCatalogExercise(ExerciseCatalogEntity(name="Custom",muscleGroup="LEGS",isCustom=true))
            val plan = dao.insertTemplate(WorkoutTemplateEntity(title="A",folderName="PL"))
            dao.insertTemplateExercises(listOf(TemplateExerciseEntity(templateId=plan,exerciseName="Squat",muscleGroup="LEGS",orderIndex=0)))
            dao.upsertScheduledWorkout(ScheduledWorkoutEntity("2026-01-01",plan))
            prefs.addTemplateFolder("Empty")
            prefs.setAthleteName("Example")
            prefs.setExerciseRestSeconds("Squat", 240)
            prefs.recordTrophies(mapOf("test" to 44L))
            val featured = listOf("Bench","Squat","Deadlift")
            assertTrue(storedGoals(goals,1,featured).isEmpty())
            goals.edit().putString("12.name.0","Retired custom lift").putInt("months",12).putString("12.kg.0","150.0").commit()
            notes.edit().putString(plan.toString(),"test note").commit()
            val views=context.getSharedPreferences("training_views",0)
            val cycle=com.antigravity.ironlog.util.Cycle(java.time.LocalDate.now(),listOf(1L,2L,0L))
            val rotation=com.antigravity.ironlog.util.Rotation(listOf(cycle),preference="Skip").encode()
            views.edit().putString("cue.Squat","Rack 12").putString("warm.Squat","45x5").putString("title","test").putString("rotation",rotation).commit()
            val photo=java.io.File(context.filesDir,"profile.jpg")
            photo.outputStream().use { android.graphics.Bitmap.createBitmap(8,8,android.graphics.Bitmap.Config.ARGB_8888).compress(android.graphics.Bitmap.CompressFormat.JPEG,90,it) }
            val original=photo.readBytes()
            val json = archive.snapshot().toString()
            val file = File(context.cacheDir, "copy.db")
            archive.exportDb(file)
            for (data in listOf(JSONObject(json),archive.validate(file))) {
                dao.clearAllWorkouts()
                goals.edit().clear().commit()
                notes.edit().clear().commit()
                prefs.setAthleteName("Changed")
                views.edit().clear().commit()
                photo.delete()
                archive.restore(data)
                assertArrayEquals(original,photo.readBytes())
                assertEquals("Rack 12",views.getString("cue.Squat",null))
                assertEquals("45x5",views.getString("warm.Squat",null))
                assertEquals("test",views.getString("title",null))
                assertEquals(rotation,views.getString("rotation",null))
                assertEquals("Example",prefs.preferencesFlow.first().athleteName)
                assertTrue("Empty" in prefs.preferencesFlow.first().templateFolders)
                val goal = storedGoals(goals,12,featured).single()
                assertEquals("Retired custom lift",goal.name)
                assertEquals(1f,goal.progress(160.0),0f)
                assertEquals(.8f,goal.progress(120.0),.001f)
                assertEquals("150.0",goals.getString("12.kg.0",null))
                assertEquals("test note",notes.getString(plan.toString(),null))
                assertEquals(2,dao.getAllWorkoutsOnce().size)
                assertEquals(40,dao.activeById(active)!!.restPaused)
                assertEquals(5,dao.findSet(second)!!.targetReps)
                assertEquals(32,dao.getWorkout(old).sets.single().tags)
                assertEquals(1.25,dao.equipment().first()!!.incrementKg,0.0)
                assertEquals(1,dao.observeTemplates().first().single().exercises.size)
                assertEquals(1,dao.observeWeightLogs().first().size)
                assertEquals(1,dao.observeBodyMeasurements().first().size)
                assertEquals(1,dao.observeScheduledWorkouts().first().size)
                assertTrue(dao.getExerciseCatalogOnce().single().isCustom)
            }
            dao.deleteWorkoutById(old)
            dao.refreshActiveRecords(active)
            assertFalse(dao.findSet(second)!!.isPr)

            // Recreate the pre-prescription SQLite layout and open it via both recovery paths.
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use {
                it.execSQL("DROP TABLE portable_data")
                // Android's SQLite may predate DROP COLUMN. Rebuild with the original keys and indices.
                IronLogDatabase.additions.forEach { (table,added) ->
                    val fields=if(table=="exercise_sets") added+listOf("targetReps","manualTarget","blockTarget") else added
                    val definitions=it.rawQuery("SELECT sql FROM sqlite_master WHERE tbl_name=? AND sql IS NOT NULL ORDER BY type DESC", arrayOf(table)).use { c ->
                        buildList { while(c.moveToNext()) add(c.getString(0)) }
                    }
                    val keep=it.rawQuery("SELECT * FROM $table LIMIT 0",null).use { c -> c.columnNames.filterNot(fields::contains).joinToString() }
                    it.execSQL("CREATE TEMP TABLE saved AS SELECT $keep FROM $table")
                    it.execSQL("DROP TABLE $table")
                    it.execSQL(fields.fold(definitions.first()){ sql,f -> sql.replace(", `$f` TEXT","").replace(", `$f` INTEGER","") })
                    it.execSQL("INSERT INTO $table ($keep) SELECT * FROM saved")
                    it.execSQL("DROP TABLE saved")
                    definitions.drop(1).forEach { sql -> it.execSQL(sql) }
                }
                it.execSQL("DROP TABLE training_blocks")
                it.version = 12
            }
            archive.restore(archive.validate(file))
            assertNull(dao.findSet(second)!!.targetReps)
            assertEquals(2,dao.getAllWorkoutsOnce().size)
            val migrated = Room.databaseBuilder(context, IronLogDatabase::class.java, "upgrade-test")
                .createFromFile(file).addMigrations(IronLogDatabase.MIGRATION_12_13, IronLogDatabase.MIGRATION_13_14, IronLogDatabase.MIGRATION_14_15, IronLogDatabase.MIGRATION_15_16)
                .allowMainThreadQueries().build()
            try {
                assertNull(migrated.workoutDao().findSet(second)!!.targetReps)
                assertNull(migrated.workoutDao().findSet(second)!!.manualTarget)
                assertEquals(32,migrated.workoutDao().getWorkout(old).sets.single().tags)
            } finally {
                migrated.close()
                context.deleteDatabase("upgrade-test")
            }
            val v13 = JSONObject(json).put("schema",13)
            val v13Sets = v13.getJSONArray("exercise_sets")
            for (i in 0 until v13Sets.length()) v13Sets.getJSONObject(i).remove("manualTarget")
            archive.restore(v13)
            assertEquals(5,dao.findSet(second)!!.targetReps)
            assertNull(dao.findSet(second)!!.manualTarget)
            val legacy = JSONObject(json).put("schema",12)
            legacy.remove("personal")
            legacy.remove("archiveVersion")
            val sets = legacy.getJSONArray("exercise_sets")
            for (i in 0 until sets.length()) sets.getJSONObject(i).remove("targetReps")
            prefs.setAthleteName("Keep")
            archive.restore(legacy)
            assertNull(dao.findSet(second)!!.targetReps)
            assertEquals("Keep",prefs.preferencesFlow.first().athleteName)
            val bad = JSONObject(json)
            bad.getJSONObject("personal").getJSONObject("lift_goals").put("12.due","invalid")
            assertTrue(runCatching { archive.restore(bad) }.isFailure)
            assertNull(dao.findSet(second)!!.targetReps)
            assertEquals("Keep",prefs.preferencesFlow.first().athleteName)
            assertTrue(runCatching { archive.restore(JSONObject(json).apply { remove("workouts") }) }.isFailure)
            assertEquals(2,dao.getAllWorkoutsOnce().size)
        } finally {
            scope.cancel()
            db.close()
        }
    }
}
