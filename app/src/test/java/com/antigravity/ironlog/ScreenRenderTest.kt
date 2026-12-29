package com.antigravity.ironlog

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.room.Room
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.*
import com.antigravity.ironlog.ui.components.*
import com.antigravity.ironlog.ui.screens.*
import com.antigravity.ironlog.ui.theme.IronLogTheme
import com.antigravity.ironlog.util.*
import com.antigravity.ironlog.viewmodel.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*
import java.io.File
import java.time.LocalDate
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="w390dp-h2420dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenRenderTest {
    @Test fun render() {
        val controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity=controller.get()
        val db=Room.inMemoryDatabaseBuilder(activity,IronLogDatabase::class.java).allowMainThreadQueries().build()
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val names=listOf("Barbell Bench Press - Medium Grip","Barbell Squat","Barbell Deadlift")
        val now=System.currentTimeMillis()
        val day=86400000L
        val old=WorkoutWithSets(WorkoutEntity(1,"Heavy Legs",startedAtEpochMs=now-4*day,finishedAtEpochMs=now-4*day+3600000,sourceTemplateId=2),
            names.mapIndexed { i,n -> ExerciseSetEntity(i+1L,1,n,"LEGS",1,if(i==0) 3 else 1,listOf(90.0,140.0,150.0)[i],isCompleted=true) })
        val active=MutableStateFlow<WorkoutWithSets?>(null)
        val gym=GymActions(db,scope,active,MutableStateFlow(listOf(old))){}
        val timer=MutableStateFlow(RestTimerState())
        val plans=listOf("Heavy Back","Heavy Legs","Heavy Push").mapIndexed { i,n ->
            WorkoutTemplateWithExercises(WorkoutTemplateEntity(i+1L,n,folderName="Heavy"),
                listOf("Barbell Squat","Hack Squat","Dumbbell RDL","Back Extensions").mapIndexed { j,l -> TemplateExerciseEntity(j+1L,i+1L,j,l,"LEGS") })
        }
        val awards=listOf("Unbreakable Discipline","RPE 11 Veteran","Million-Kilo Titan").mapIndexed { i,it -> AchievementItem(specialMedals[i],it,"",AchievementCategory.STRENGTH,TrophyTier.PLATINUM,"","",1f,true,now) }
        val prefs=activity.getSharedPreferences("lift_goals",0)
        activity.getSharedPreferences("training_views",0).edit().putString("title","cnt_250").commit()
        val collection=AchievementsEngine.evaluate(listOf(old),weeklyGoal=4,stepsToday=4230)
            .withTrophyDates(specialMedals.associateWith { now })
        val scenes=listOf("collection-forge","collection-abyss","collection-light","collection-alternate","profile","no-goals","scheduled","unscheduled","folder","active","timer","collapsed","alternate","abyss","light","large-font","small","tiers")
        // Share one activity and Compose clock for standard and tall captures.
        val tall = scenes.filter { it.startsWith("collection") || it in listOf("profile","light","alternate","abyss") }
        fun height(key: String) = when {
            key.startsWith("full-collection") -> 2420
            key.startsWith("full-") -> 1120
            else -> 844
        }
        var capture by mutableStateOf("")
        activity.setContent {
            val session by active.collectAsState()
            key(capture) {
                val scene = capture.removePrefix("full-")
                val profile=scene in listOf("profile","no-goals","alternate","abyss","light","tiers")
                val config=android.content.res.Configuration(LocalConfiguration.current)
                config.screenHeightDp = height(capture)
                if(scene=="small") config.screenWidthDp=320
                val density=Density(1f,if(scene=="large-font") 1.4f else 1f)
                IronLogTheme(if(scene.endsWith("abyss")) ThemeMode.ABYSSAL_METAL else if(scene.endsWith("alternate")) ThemeMode.CYBERPUNK else if(scene.endsWith("light")) ThemeMode.PASTEL_POP else ThemeMode.FORGE) {
                    CompositionLocalProvider(LocalGym provides gym, LocalConfiguration provides config, LocalDensity provides density) {
                        Surface(Modifier.width(config.screenWidthDp.dp).height(config.screenHeightDp.dp)) {
                            Column(Modifier.widthIn(max=config.screenWidthDp.dp)) {
                                CyberCompactTopBar(if(scene.startsWith("collection")) SidebarTab.ACHIEVEMENTS else if(profile) SidebarTab.PROFILE else SidebarTab.TEMPLATES,session!=null,{})
                                if(scene.startsWith("collection")) AchievementsScreen(collection)
                                else if(profile) ProfileScreen(listOf(old),{},{}, "Athlete",
                                    listOf(BodyMeasurementEntity(weightKg=91.0,heightCm=180.0,waistCm=84.0,neckCm=38.0,estimatedBodyFatPct=18.2,leanBodyMassKg=74.0)),
                                    listOf(WeightLogEntity(recordedAtEpochMs=now-30*day,weightKg=92.8)),StatsCalculator.heaviestSets(listOf(old)),emptyList(),
                                    AchievementsOverview(5,1,0,0,3,3,3,0,0,0,if(scene=="tiers") awards.mapIndexed { i,t -> t.copy(tier=listOf(TrophyTier.BRONZE,TrophyTier.SILVER,TrophyTier.GOLD)[i]) } else awards),names,emptyList(),WeightUnit.KG,CalorieGoalMode.MAINTENANCE,1,{},{},{},{})
                                else WorkoutScreen(listOf(old),{_,_,_->},emptyMap(),session,plans,
                                    if(scene=="scheduled") listOf(ScheduledWorkoutEntity(LocalDate.now().toString(),2)) else emptyList(),
                                    false,listOf("Heavy","Default","Hypertrophy"),emptyList(),emptyList(),91.0,emptyList(),UserPreferences(),timer,
                                    {},{},{},{_,_->},{_,_,_,_->},{},{},{},{_,_,_,_->},{_,_,_,_,_->},{},{},{_,_->},{},{},{},{},{},{},
                                    {_,_->},{_,_->},{},{_,_->},{_,_->},{_,_->},{_,_->},{_,_,_->},{},{},{},{},{},{},{},{},{})
                            }
                        }
                    }
                }
            }
        }
        try {
            for(id in scenes + tall.map { "full-$it" }) {
                val name = id.removePrefix("full-")
                val full = id != name
                prefs.edit().clear().apply {
                    if(name!="no-goals") listOf(120,180,220).forEachIndexed { i,v -> putString("1.kg.$i",v.toString()) }
                }.commit()
                active.value=if(name in listOf("active","timer","collapsed","small","large-font")) WorkoutWithSets(WorkoutEntity(2,"Hypertrophy Legs",startedAtEpochMs=now-765000),
                    listOf(40,60,100,130,110,100,90).mapIndexed { i,v -> ExerciseSetEntity(i+10L,2,if(i==6)"Hack Squat" else names[1],"LEGS",if(i==6)1 else i+1,
                        listOf(8,8,5,3,3,5,8)[i],v.toDouble(),isCompleted=i<(if(name=="collapsed")6 else 3),tags=listOf(1,1,0,0,4,0,0)[i],exerciseOrder=i/6) }) else null
                timer.value=if(name in listOf("timer","small","large-font")) RestTimerState(120,102,true,true,12) else RestTimerState()
                capture=id
                Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(720))
                if(name.startsWith("collection") || full){
                    runBlocking { delay(if(full) 450 else 120) }
                    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
                }
                val view=activity.window.decorView
                if(name=="folder") {
                    val time=android.os.SystemClock.uptimeMillis()
                    for(action in listOf(android.view.MotionEvent.ACTION_DOWN,android.view.MotionEvent.ACTION_UP)) {
                        val event=android.view.MotionEvent.obtain(time,time,action,60f,380f,0)
                        view.dispatchTouchEvent(event)
                        event.recycle()
                    }
                    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
                }
                val bitmap=Bitmap.createBitmap(if(name=="small") 320 else view.width,height(id),Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
                check(bitmap.width>=320 && bitmap.height>=600)
                // The routine panel must appear beneath the opened folder.
                if(name=="folder") check(bitmap.getPixel(90,550)!=bitmap.getPixel(2,550))
                val folder = if (full) "art311" else "phase3"
                val out=File("build/$folder/native-"+activity.packageName,"$name.png")
                out.parentFile!!.mkdirs()
                out.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
                bitmap.recycle()
            }
        } finally {
            controller.pause().stop().destroy()
            scope.cancel()
            db.close()
        }
    }
}
