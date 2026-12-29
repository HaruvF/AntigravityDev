package com.antigravity.ironlog

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.*
import com.antigravity.ironlog.util.*
import com.antigravity.ironlog.ui.screens.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class TrainingWindowTest {
    val today=LocalDate.of(2027,1,2)
    val utc=ZoneOffset.UTC
    val now=today.plusDays(1).atStartOfDay(utc).toInstant().toEpochMilli()
    fun session(id:Long,ago:Long,name:String="Bench Press"):WorkoutWithSets {
        val time=today.minusDays(ago).atStartOfDay(utc).toInstant().toEpochMilli()
        return WorkoutWithSets(WorkoutEntity(id,"Imported",startedAtEpochMs=time,finishedAtEpochMs=time+1000),
            listOf(0,32,1,32).mapIndexed { i,t->ExerciseSetEntity(i+1L,id,name,"CHEST",i+1,if(i==3)0 else 5,120.0,isCompleted=true,tags=t) })
    }
    @Test fun windows(){
        val h=listOf(session(1,6),session(2,6),session(3,7))
        fun count(key:String,z:ZoneId=utc)=muscleTotals(h,emptyList(),TrainingWindow.select(key,today),z,now)[BodyHeatmapRegion.TRICEPS]
        val t=count("7D")!!
        assertEquals(3.2,t.total,.0001)
        assertEquals(1,t.days);assertEquals(2,t.sessions.size);assertEquals(2,t.failures);assertEquals(4,t.indirect.size)
        assertEquals(1.2,count("28D AVG")!!.total,.0001)
        assertNull(count("WEEK"));assertNull(count("7D",ZoneId.of("America/New_York")))
        assertTrue(muscleTotals(emptyList(),emptyList(),TrainingWindow.select("7D",today)).isEmpty())
        val stats=periodStats(TrainingWindow.select("7D",today)!!,h,emptyList(),emptySet(),Equipment(),listOf(now-2000 to 90.0),now,utc)
        assertEquals(120.0,stats.metrics["Bench Press · best"]!!,.0)
        assertEquals(120.0/90,stats.metrics["Bench Press · relative"]!!,.0001)
    }
    @Test fun rotations(){
        val start=today.minusDays(3)
        val r=Rotation(listOf(Cycle(start,listOf(1,2,0))))
        assertEquals(1L,r.at(today));assertEquals(0L,r.at(today.minusDays(1)))
        assertEquals(14.0,r.closed(today)!!.factor*6,.0001)
        val shift=r.shift(start.plusDays(1))
        assertEquals(2L,shift.at(start.plusDays(2)))
        assertNull(shift.closed(today))
        assertEquals(1.75,shift.closed(today.plusDays(1))!!.factor,.001)
        val pause=r.change(Cycle(today,listOf(1,2,0),paused=true))
        assertNull(pause.at(today));assertEquals(0L,pause.at(today.minusDays(1)))
        assertEquals(2L,pause.change(Cycle(today.plusDays(3),listOf(1,2),1)).at(today.plusDays(3)))
        assertEquals(1L,Cycle(start,List(9){it+1L}).at(start.plusDays(9)))
        assertNull(Cycle(start,listOf(1,0),repeat=false).at(today))
    }
    @Test fun artwork(){
        val ids = AchievementsEngine.evaluate(emptyList(), 4).items.map { it.id }
        val paths = ThemeMode.entries.flatMap { theme -> ids.map { emblemPath(theme.dataThemeId, it) } }
        assertEquals(160, paths.toSet().size)
        paths.forEach { assertTrue(it, java.io.File("src/main/assets", it).isFile) }
        assertEquals("achievements/forge/ohp_60.png",emblemPath("forge","ohp_60"))
    }
}
