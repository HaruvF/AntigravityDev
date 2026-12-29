package com.antigravity.ironlog

import android.app.Application
import androidx.room.Room
import com.antigravity.ironlog.blocks.*
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.backup.DatabaseArchive
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],manifest=Config.NONE,application=Application::class)
class BlockTest {
    private val files=BlockFiles{ File("src/main/assets/blocks",it).readText() }
    private val e=Equipment()
    private val today=LocalDate.now()
    private fun plan(name:String):Block{
        val p=files.programs.getValue(name).mapped(files.names,emptyList())
        return Block.create(p,today,p.required.associateWith{Max(when(it){"squat"->140.0;"bench"->100.0;else->150.0},2.5,"kg","manual")},e)
    }
    @Test fun sources(){
        for((name,counts) in mapOf("powerlifting" to listOf(134,35,20),"powerbuilding" to listOf(165,40,30),"bodybuilding" to listOf(202,42,32))){
            val p=files.programs.getValue(name)
            val csv=files.read(javaClass.getResourceAsStream("/blocks/$name.csv")!!,name)
            assertEquals(p.rows,csv.rows)
            assertEquals(p.rows,files.read(files.export(p).byteInputStream(),name).rows)
            val b=plan(name)
            assertEquals(counts,listOf(p.rows.size,b.plan.slots.size,b.plan.slots.count{!b.rows(it).first().recovery}))
            assertEquals(today.plusDays(counts[1]-1L).toString(),b.plan.slots.last().date)
            assertTrue(b.source.rows.all{it.recovery || it.key.isNotEmpty()})
            assertEquals(b,b.record().decode())
            assertEquals(if(name=="powerbuilding")33 else if(name=="powerlifting")29 else 36,p.rows.first{it.stage==p.rows.last().stage}.day)
        }
    }
    @Test fun workbooks(){
        val folder=System.getenv("BLOCK_FIXTURES")
        org.junit.Assume.assumeNotNull(folder)
        for(mode in modes){
            val x=File(folder,"$mode.xlsx").inputStream().use{files.read(it,mode)}
            val expected=files.programs.getValue(mode).rows
            assertEquals(expected.size,x.rows.size)
            for((a,b) in expected.zip(x.rows))assertEquals(a,b)
        }
    }
    @Test fun examples(){
        val pl=plan("powerlifting")
        val pb=plan("powerbuilding")
        assertEquals(listOf(97.5,72.5),pl.plan.slots[0].weights.values.toList())
        assertEquals(137.5,pl.plan.slots[24].weights["1A"]!!,.001)
        val day=pb.prescribe(pb.plan.slots[25],emptyList(),e,emptyMap()).take(3)
        assertEquals(listOf(92.5,82.5,82.5),day.map{it.weightKg})
        assertEquals(listOf(2,3,3),day.map{it.reps})
        assertEquals(listOf(1,2,3),day.map{it.setNumber})
        assertEquals(1,day.distinctBy{it.exerciseName}.size)
        val bb=plan("bodybuilding")
        assertTrue(bb.rows(bb.plan.slots[7]).single().recovery)
        assertEquals(2,bb.rows(bb.plan.slots[7]).single().stage)
        val done=setOf(pl.link(pl.plan.slots.first()))
        val change=pl.modify(pl.initial+("bench" to Max(110.0,2.5,"kg","typed")),today.toString(),done,e)
        assertEquals(pl.plan.slots.first(),change.plan.slots.first())
        assertEquals(pl.plan,change.undo(today.toString(),done).plan)
        assertEquals(pl.plan,pl.shift(today.toString(),1,done).undo(today.toString(),done).plan)
        assertEquals(7,pl.stage(today.toString(),true,emptySet()).plan.slots.size)
        assertEquals(42,pl.stage(today.toString(),false,emptySet()).plan.slots.size)
    }
    @Test fun restoreAndRetry()=runBlocking{
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,IronLogDatabase::class.java).allowMainThreadQueries().build()
        try{
            val dao=db.workoutDao()
            val b=plan("powerlifting")
            val s=b.plan.slots.first()
            db.savePlan(null,b)
            assertTrue(runCatching{db.savePlan(null,b.copy(id="second"))}.isFailure)
            val sets=b.prescribe(s,emptyList(),e,emptyMap())
            val id=db.launchDay(b,s,sets,false)
            val archive=DatabaseArchive(db,context)
            val snapshot=archive.snapshot()
            archive.restore(snapshot)
            assertEquals(b,dao.block(b.id)!!.decode())
            assertEquals(id,dao.activeId())
            assertEquals(b.link(s),dao.getWorkout(id).workout.exchangeId)
            assertTrue(runCatching{db.launchDay(b,s,sets,false)}.isFailure)
            assertEquals(1,dao.getAllWorkoutsOnce().size)
        }finally{db.close()}
    }
    @Test fun filesArePlansOnly(){
        val header=files.header+",load,unit\n"
        val fixed="1,1,Push,1A,Bench,volume,3,8–12,,,4+,1.5–2 min,\"Stack, brace\",110,lb"
        fun parse(line:String)=files.read((header+line).byteInputStream(),"powerbuilding")
        val p=parse(fixed)
        assertEquals("Stack, brace",p.rows.single().cue)
        assertEquals(90,p.rows.single().seconds)
        val b=Block.create(p,today,emptyMap(),e)
        assertEquals(49.895,b.plan.slots.single().weights.getValue("1A"),.001)
        assertTrue(runCatching{parse(fixed+"\n"+fixed)}.isFailure)
        assertTrue(runCatching{parse(fixed.replace(",,,4+",",bench,75,4+"))}.isFailure)
        assertTrue(runCatching{parse(fixed.replace("110,lb","110,t"))}.isFailure)
        assertTrue(runCatching{parse(fixed.replace("8–12","=A1"))}.isFailure)
        assertTrue(files.export(p.copy(rows=listOf(p.rows.single().copy(cue="=A1")))).contains("'=A1"))
        assertTrue(runCatching{files.read(ByteArray(4000001).inputStream(),"powerlifting")}.isFailure)
    }
    @Test fun accessoryEffort(){
        val r=plan("bodybuilding").source.rows.first()
        fun sample(rpe:Double?,name:String=r.key,deload:Boolean=false)=listOf(WorkoutWithSets(
            WorkoutEntity(1,"Push",startedAtEpochMs=100,finishedAtEpochMs=110),
            List(r.sets){ ExerciseSetEntity(0,1,name,"CHEST",it+1,r.high,100.0,rpe=rpe,isCompleted=true,blockTarget=if(deload)"Deload" else null) }))
        assertEquals(102.5 to r.low,BlockCoach.accessory(r,sample(7.0),e,false))
        assertEquals(100.0,BlockCoach.accessory(r,sample(null),e,false).first,.01)
        assertEquals(100.0,BlockCoach.accessory(r,sample(10.0),e,false).first,.01)
        assertEquals(85.0,BlockCoach.accessory(r,sample(7.0),e,true).first,.01)
        assertEquals(100.0,BlockCoach.accessory(r,sample(7.0,deload=true),e,true).first,.01)
        assertEquals(0.0,BlockCoach.accessory(r,sample(7.0,"Other"),e,false).first,.01)
        val assisted="Assisted Pull-Up"
        assertEquals(97.5,BlockCoach.accessory(r.copy(key=assisted),sample(7.0,assisted),e,false).first,.01)
    }
    @Test fun twoComparableExposuresAndProtectedRows(){
        val b=plan("powerbuilding")
        fun work(i:Int,rpe:Double?):WorkoutWithSets{
            val s=b.plan.slots[i]
            return WorkoutWithSets(WorkoutEntity(i+1L,"Legs",startedAtEpochMs=i+1L,finishedAtEpochMs=i+2L,exchangeId=b.link(s)),
                b.prescribe(s,emptyList(),e,emptyMap()).map{it.copy(isCompleted=true,rpe=rpe)})
        }
        val due=b.plan.slots[16].date
        fun hint(vararg w:WorkoutWithSets)=BlockCoach.hint(b,"squat",w.toList(),e,due)
        assertNull(hint(work(0,5.0)))
        assertNull(hint(work(0,null),work(8,5.0)))
        assertEquals(142.5,hint(work(0,5.0),work(8,5.0))!!,.01)
        assertEquals(137.5,hint(work(0,10.0),work(8,10.0))!!,.01)
        val sets=work(0,6.0).sets
        assertEquals(300,sets[0].blockRest())
        assertEquals(120,sets[1].blockRest())
        val replacement=com.antigravity.ironlog.util.WorkoutPlans.replace(listOf(sets[0].copy(isCompleted=false)),"Other","LEGS",emptyList()).single()
        assertNull(replacement.blockTarget)
        assertEquals(0.0,replacement.weightKg,.01)
        val first=b.plan.slots.first()
        val locked=b.toggleLock(first)
        val change=locked.modify(b.initial+("squat" to Max(155.0,2.5,"kg","typed")),first.date,emptySet(),e)
        assertEquals(first.weights,change.plan.slots.first().weights)
        val recovery=b.recovery(first.date,emptySet())
        assertTrue(recovery.rows(recovery.plan.slots.first()).single().recovery)
        assertEquals(b.plan,recovery.undo(first.date,emptySet()).plan)
    }
    @Test fun collisionsAndLegacy()=runBlocking{
        val app=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(app,IronLogDatabase::class.java).allowMainThreadQueries().build()
        try{
            val dao=db.workoutDao()
            val archive=DatabaseArchive(db,app)
            val legacy=archive.snapshot().put("schema",15)
            legacy.remove("training_blocks")
            val b=plan("bodybuilding")
            dao.upsertScheduledWorkout(ScheduledWorkoutEntity(today.toString(),999))
            assertTrue(runCatching{db.savePlan(null,b)}.isFailure)
            assertNull(dao.runningBlock())
            dao.deleteScheduledWorkout(today.toString())
            db.savePlan(null,b)
            assertTrue(runCatching{db.savePlan(null,b)}.isFailure)
            val paused=b.copy(status="paused",paused=today.toString())
            db.savePlan(b,paused)
            val resume=paused.shift(today.toString(),3,emptySet()).copy(paused=null,status="active")
            db.savePlan(paused,resume)
            assertEquals(today.plusDays(3).toString(),dao.block(b.id)!!.decode().plan.slots.first().date)
            val broken=archive.snapshot()
            broken.getJSONArray("training_blocks").getJSONObject(0).put("payload","{}")
            assertTrue(runCatching{archive.restore(broken)}.isFailure)
            assertEquals(b.id,dao.runningBlock())
            archive.restore(legacy)
            assertNull(dao.runningBlock())
        }finally{db.close()}
    }
    @Test fun editedSpreadsheetAndUntrustedFormula(){
        val folder=System.getenv("BLOCK_FIXTURES")
        org.junit.Assume.assumeNotNull(folder)
        fun edited(value:String):java.io.InputStream{
            val result=java.io.ByteArrayOutputStream()
            java.util.zip.ZipOutputStream(result).use{out->
                java.util.zip.ZipInputStream(File(folder,"powerlifting.xlsx").inputStream()).use{zip->
                    while(true){
                        val entry=zip.nextEntry?:break
                        out.putNextEntry(java.util.zip.ZipEntry(entry.name))
                        val bytes=zip.readBytes()
                        if(entry.name=="xl/worksheets/sheet2.xml")
                            out.write(bytes.decodeToString().replaceFirst("<v>0.7</v>",value).toByteArray())
                        else out.write(bytes)
                        out.closeEntry()
                    }
                }
            }
            return result.toByteArray().inputStream()
        }
        assertEquals(75.0,files.read(edited("<v>0.75</v>"),"powerlifting").rows.first().percent!!,.001)
        assertTrue(runCatching{files.read(edited("<f>SUM(A1:A3)</f><v>0.7</v>"),"powerlifting")}.exceptionOrNull()?.message.orEmpty().contains("H5"))
    }
    @Test fun simpleXlsx(){
        val output=java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(output).use{zip->
            fun add(name:String,value:String){
                zip.putNextEntry(java.util.zip.ZipEntry(name))
                zip.write(value.toByteArray())
                zip.closeEntry()
            }
            add("xl/workbook.xml","""<workbook xmlns:r="urn:rel"><sheets><sheet name="Block" r:id="id1"/></sheets></workbook>""")
            add("xl/_rels/workbook.xml.rels","""<Relationships><Relationship Id="id1" Target="worksheets/sheet1.xml"/></Relationships>""")
            val rows=listOf(files.header,"1,1,Day,1B,Curl,volume,3,8–12,,,2,90 sec,cue")
            val contents=rows.mapIndexed{i,line->"<row>"+line.split(",").mapIndexed{k,text->
                """<c r="${'A'+k}${i+1}" t="inlineStr"><is><t>$text</t></is></c>"""
            }.joinToString("")+"</row>"}.joinToString("")
            add("xl/worksheets/sheet1.xml","<worksheet><sheetData>$contents</sheetData></worksheet>")
        }
        val row=files.read(output.toByteArray().inputStream(),"bodybuilding").rows.single()
        assertEquals("1B",row.order)
        assertEquals(12,row.high)
        assertEquals(90,row.seconds)
    }
    @Test fun accessoryIncreaseNeedsConsent(){
        val b=plan("bodybuilding")
        val today=b.plan.slots.first()
        val work=b.prescribe(today,emptyList(),e,emptyMap())
        val history=listOf(WorkoutWithSets(WorkoutEntity(1,"Push",startedAtEpochMs=1,finishedAtEpochMs=2),work.map{
            it.copy(isCompleted=true,reps=8,rpe=7.0,weightKg=100.0)
        }))
        val proposed=b.prescribe(today,history,e,emptyMap(),true).first()
        assertEquals(100.0,proposed.weightKg,.001)
        assertEquals(102.5,proposed.targetInfo()!!.suggestion!!,.001)
        assertNull(proposed.copy(blockTarget=proposed.withoutOffer()).targetInfo()!!.suggestion)
        assertEquals(150,proposed.blockRest())
        assertNull(proposed.rpe)
    }
}
