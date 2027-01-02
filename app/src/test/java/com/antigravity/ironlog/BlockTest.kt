package com.antigravity.ironlog

import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import com.antigravity.ironlog.ui.screens.canDismissBlock
import android.app.Application
import androidx.room.Room
import com.antigravity.ironlog.blocks.*
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.backup.DatabaseArchive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import com.antigravity.ironlog.data.resolveSets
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
    @Test fun heavyStepsFromLinkedHistory(){
        val b=plan("powerbuilding").copy(adaptive="Automatic")
        val bench=lifts.getValue("bench")
        fun work(b:Block,i:Int,h:List<WorkoutWithSets>)=b.prescribe(b.plan.slots[i],h,e,emptyMap(),true).filter{it.exerciseName==bench && !it.isWarmup}
        fun log(i:Int,history:List<WorkoutWithSets>,weights:List<Double>,reps:List<Int>):WorkoutWithSets {
            val rows=work(b,i,history).mapIndexed{n,s->s.copy(weightKg=weights[n],reps=reps[n],isCompleted=true)}
            return WorkoutWithSets(WorkoutEntity(i+1L,"Heavy",startedAtEpochMs=i+1L,finishedAtEpochMs=i+2L,exchangeId=b.link(b.plan.slots[i])),rows)
        }
        val a=log(1,emptyList(),listOf(80.0,90.0,92.5),listOf(5,3,4))
        val h=listOf(a)
        assertEquals(List(3){92.5},work(b,9,h).map{it.weightKg})
        assertEquals(List(3){82.5},work(b.copy(adaptive="Fixed"),9,h).map{it.weightKg})
        assertEquals(List(3){92.5},work(b.copy(adaptive="Assisted"),9,h).map{it.targetInfo()?.suggestion})
        val review=b.review(b.link(b.plan.slots[1]),h,e,today.toString(),emptySet()).single()
        assertTrue(review.applied)
        val restored=review.block.record().decode()
        assertEquals(List(3){92.5},work(restored,9,h).map{it.weightKg})
        val undo=restored.revert(review.change,today.toString(),emptySet(),e)
        assertEquals(List(3){82.5},work(undo,9,h).map{it.weightKg})
        val atLimit=listOf(a.copy(sets=a.sets.map{it.copy(rpe=10.0)}))
        assertTrue(work(b,9,atLimit).none{it.weightKg>82.5})
        assertEquals(82.5,work(b.toggleLock(b.plan.slots[9]),9,h).first().weightKg,.001)
        val z=log(9,h,listOf(92.5,90.0,90.0),List(3){3})
        assertEquals(listOf(92.5,90.0,90.0),work(b,17,listOf(a,z)).map{it.weightKg})
        assertEquals(work(b,5,emptyList()),work(b,5,h))
        val base=work(b,9,emptyList())
        val edited=base.first().copy(weightKg=90.0)
        assertTrue(com.antigravity.ironlog.viewmodel.canApplyWeight(edited,base[1]))
        assertFalse(com.antigravity.ironlog.viewmodel.canApplyWeight(edited,base[1].copy(weightKg=80.0)))
        assertFalse(com.antigravity.ironlog.viewmodel.canApplyWeight(edited,base[1].copy(tags=4)))
    }
    @Test fun generatedBarbellAnchors(){
        for((kg,expected) in mapOf(50.0 to listOf(20.0,40.0),80.0 to listOf(20.0,40.0,60.0),
            92.5 to listOf(20.0,40.0,60.0,75.0,85.0),140.0 to listOf(20.0,40.0,60.0,80.0,100.0,120.0,130.0))){
            assertEquals(expected,com.antigravity.ironlog.util.TrainingTools.barRamp(kg,e).map{it.first})
        }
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
        val day=pb.prescribe(pb.plan.slots[25],emptyList(),e,emptyMap()).filterNot{it.isWarmup}.take(3)
        assertEquals(listOf(92.5,82.5,82.5),day.map{it.weightKg})
        assertEquals(listOf(2,3,3),day.map{it.reps})
        assertEquals((day.first().setNumber..day.first().setNumber+2).toList(),day.map{it.setNumber})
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
        assertEquals(142.5,hint(work(0,5.0))!!,.01)
        assertEquals(142.5,hint(work(0,null),work(8,5.0))!!,.01)
        assertEquals(142.5,hint(work(0,5.0),work(8,5.0))!!,.01)
        assertEquals(137.5,hint(work(0,10.0),work(8,10.0))!!,.01)
        val sets=work(0,6.0).completedSets
        assertEquals(300,sets[0].blockRest())
        assertEquals(120,sets[1].blockRest())
        val replacement=com.antigravity.ironlog.util.WorkoutPlans.replace(listOf(sets[0].copy(isCompleted=false)),"Other","LEGS",emptyList()).single()
        assertEquals("3-4",replacement.targetInfo()?.targetRir)
        assertEquals(300,replacement.blockRest())
        assertEquals("Other",replacement.targetInfo()?.variation)
        assertNull(replacement.targetInfo()?.percent)
        assertFalse(replacement.targetInfo()!!.text.contains("Brace"))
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
    private fun benchPlan():Block{
        val rx=Rx(1,1,"Bench","1","Bench","volume",3,"5","bench",80.0,"2","2 min",key=lifts.getValue("bench"))
        val program=Program(mode="powerlifting",days=6,rotationDays=7,rows=(1..6).map{rx.copy(day=it,stage=if(it<=3)it else minOf(it,5),percent=if(it==6)75.0 else 80.0)})
        return Block.create(program,today,mapOf("bench" to Max(100.0,2.5,"kg","typed")),e)
    }
    private fun Block.lift(i:Int,kg:Double=85.0,rpe:Double?=8.0,reps:Int=5):WorkoutWithSets {
        val s=plan.slots[i]
        val recorded=prescribe(s,emptyList(),e,emptyMap(),true).filterNot{it.isWarmup}.map{it.copy(isCompleted=true,reps=reps,rpe=rpe,weightKg=kg)}
        return WorkoutWithSets(WorkoutEntity(i+1L,"Bench",startedAtEpochMs=i+1L,finishedAtEpochMs=i+2L,exchangeId=link(s)),recorded)
    }
    @Test fun assistedAutomaticAndUndo(){
        val b=benchPlan()
        val a=b.lift(0);val z=b.lift(1)
        val links=setOf(b.link(b.plan.slots[0]),b.link(b.plan.slots[1]))
        fun review(plan:Block)=plan.review(links.last(),listOf(z,a),e,today.toString(),links)
        assertTrue(review(b.copy(adaptive="Fixed")).isEmpty())
        assertTrue(review(b.copy(lockedLifts=setOf("bench"))).isEmpty())
        val assisted=review(b).single()
        assertFalse(assisted.applied)
        assertEquals(b.plan,assisted.block.plan)
        val auto=review(b.copy(adaptive="Automatic")).single()
        assertTrue(auto.applied)
        val changed=auto.block
        assertEquals(106.25,auto.change.after,.001)
        assertEquals(80.0,a.sets.first().targetInfo()!!.plannedKg,.01)
        assertEquals(85.0,a.sets.first().weightKg,.01)
        assertEquals(b.plan.slots.take(2),changed.plan.slots.take(2))
        val next=changed.prescribe(changed.plan.slots[2],listOf(a,z),e,emptyMap(),true).first{!it.isWarmup}
        assertEquals(80.0,next.targetInfo()!!.originalKg!!,.001)
        assertEquals(85.0,next.weightKg,.001)
        assertEquals(next.weightKg,next.targetInfo()!!.plannedKg,.001)
        assertEquals(b.plan,changed.revert(auto.change,today.toString(),links,e).plan)
        assertEquals(changed,changed.record().decode())
        assertTrue(review(changed).isEmpty())
        val revised=changed.modify(mapOf("bench" to Max(105.0,2.5,"kg","manual")),today.toString(),links,e)
        assertEquals(85.0,revised.plan.slots[2].weights.getValue("1"),.001)
        assertEquals(80.0,revised.plan.slots.last().weights.getValue("1"),.001)
        assertEquals(80.0,review(b.toggleLock(b.plan.slots[2]).copy(adaptive="Automatic")).single().block.plan.slots[2].weights.getValue("1"),.001)
    }
    @Test fun confidenceGates(){
        val b=benchPlan()
        val a=b.lift(0);val z=b.lift(1)
        fun suggest(vararg sessions:WorkoutWithSets)=b.evaluate(sessions.toList(),e,today.toString())
        assertEquals(106.25,suggest(a).single().after,.001)
        assertEquals(1,suggest(a,a).single().evidence.size)
        assertTrue(suggest(a,b.lift(1,rpe=null)).isEmpty())
        assertTrue(suggest(a,b.lift(1,rpe=10.0)).isEmpty())
        assertTrue(suggest(a,b.lift(1,kg=120.0)).isEmpty())
        assertTrue(suggest(a,z.copy(sets=z.sets.map{it.copy(tags=8)})).isEmpty())
        assertTrue(suggest(a,z.copy(sets=z.sets.map{it.copy(notes="partial ROM")})).isEmpty())
        assertTrue(suggest(a,b.lift(3)).isEmpty())
        assertTrue(suggest(a,b.lift(4)).isEmpty())
        assertTrue(suggest(a,b.lift(1,reps=3)).isEmpty())
        assertEquals(97.5,suggest(b.lift(0,reps=3),b.lift(1,reps=4)).single().after,.001)
        assertEquals(102.5,suggest(b.lift(0,80.0,8.0,6),b.lift(1,80.0,8.0,6)).single().after,.001)
        assertTrue(b.evaluate(listOf(a,z),e.copy(plates="20:2"),today.toString()).isEmpty())
    }
    @Test fun historyAndCalendar(){
        val b=benchPlan()
        val date=today.plusDays(1)
        val s=b.day(date)!!
        val w=b.lift(1)
        val t=WorkoutTemplateWithExercises(WorkoutTemplateEntity(12,"Manual"),emptyList())
        val agenda=Agenda(b,com.antigravity.ironlog.util.Rotation(),mapOf(date.toString() to 12L),mapOf(12L to t),listOf(w),java.time.ZoneId.of("UTC"))
        assertEquals("Manual",agenda.day(date).title)
        assertTrue(agenda.day(date).pending)
        assertFalse(agenda.day(date).missed(date))
        assertTrue(agenda.day(date).missed(date.plusDays(1)))
        assertEquals(w,agenda.day(date,true).completed)
        assertFalse(agenda.copy(manual=emptyMap()).day(date).pending)
        assertTrue(agenda.day(today.plusDays(5)).deload)
        assertTrue(runCatching{b.moveOne(s,today,emptySet())}.isFailure)
        assertEquals(s.token,b.moveOne(s,today.plusDays(12),emptySet()).plan.slots.last().token)
        assertTrue(runCatching{b.moveOne(s,today.plusDays(12),setOf(b.link(s)))}.isFailure)
        val r=agenda.copy(block=null,manual=emptyMap(),rotation=com.antigravity.ironlog.util.Rotation(listOf(com.antigravity.ironlog.util.Cycle(today,listOf(0L,12L)))))
        assertTrue(r.day(today).rest)
        assertEquals("Manual",r.day(date).title)
        assertTrue(agenda.copy(live=w).activeOn(date))
    }
    @Test fun previewHasNoWritesAndEarlyStartIsUnique()=runBlocking{
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,IronLogDatabase::class.java).allowMainThreadQueries().build()
        try{
            val dao=db.workoutDao()
            val b=benchPlan().copy(adaptive="Automatic")
            val auto=b.review(b.link(b.plan.slots[1]),listOf(b.lift(0),b.lift(1)),e,today.toString(),b.plan.slots.take(2).map{b.link(it)}.toSet()).single().block
            db.savePlan(null,auto)
            val slot=auto.plan.slots[2]
            val preview=auto.prescribe(slot,emptyList(),e,emptyMap(),true)
            assertNull(dao.activeId())
            assertTrue(dao.getAllWorkoutsOnce().isEmpty())
            val id=db.launchDay(auto,slot,preview,false)
            val actual=dao.getWorkout(id)
            assertEquals(preview.map{it.weightKg to it.reps},actual.sets.map{it.weightKg to it.reps})
            assertTrue(runCatching{db.launchDay(auto,slot,preview,false)}.isFailure)
            val archive=DatabaseArchive(db,context)
            archive.restore(archive.snapshot())
            assertEquals(auto,dao.block(b.id)!!.decode())
            assertEquals(auto.link(slot),dao.getWorkout(id).workout.exchangeId)
        }finally{db.close()}
    }
    @Test fun accessoryBaselines(){
        val row=plan("bodybuilding").source.rows.first().copy(key="Dumbbell Incline Press",sets=3,reps="8-12",rir="1-2")
        fun next(reps:List<Int>,name:String=row.key):Pair<Double,Int>{
            val w=WorkoutWithSets(WorkoutEntity(1,"Push",startedAtEpochMs=1,finishedAtEpochMs=2),
                reps.mapIndexed{i,n->ExerciseSetEntity(0,1,name,"CHEST",i+1,n,32.0,rpe=8.0,isCompleted=true)})
            return BlockCoach.accessory(row,listOf(w),e.copy(incrementKg=2.0),false)
        }
        assertEquals(34.0 to 8,next(listOf(12,12,12)))
        assertEquals(32.0 to 9,next(listOf(10,9,8)))
        assertEquals(0.0 to 8,next(listOf(12,12,12),"Other"))
    }

    @Test fun copiesRespectAllManagedAndManualDays(){
        val b=benchPlan()
        val rotation=com.antigravity.ironlog.util.Rotation(listOf(com.antigravity.ironlog.util.Cycle(today.plusDays(10),listOf(0L,3L))))
        fun entries(vararg offset:Long)=offset.map{ScheduledWorkoutEntity(today.plusDays(it).toString(),1)}
        val manual=setOf(today.plusDays(8).toString())
        assertTrue(canCopyCalendar(entries(6,7),manual,b,rotation))
        for(n in listOf(0L,5L,6L,8L,10L,11L))assertFalse(canCopyCalendar(entries(6,n),manual,b,rotation))
        assertEquals(setOf(b.link(b.plan.slots.first())),b.protectedLinks(listOf(today.toString())))
    }

    @Test fun localDateAndIdentity(){
        val date=LocalDate.parse("2027-01-01")
        val session=WorkoutWithSets(WorkoutEntity(10,"Morning",startedAtEpochMs=java.time.Instant.parse("2027-01-01T00:30:00Z").toEpochMilli(),
            sourceTemplateId=12,exchangeId=calendarId(date.plusDays(1),12)),emptyList())
        val agenda=Agenda(null,com.antigravity.ironlog.util.Rotation(),mapOf(date.plusDays(1).toString() to 12L),
            mapOf(12L to WorkoutTemplateWithExercises(WorkoutTemplateEntity(12,"Morning"),emptyList())),listOf(session),java.time.ZoneId.of("UTC"))
        assertEquals(session,agenda.day(date).sessions.single())
        assertEquals(session,agenda.day(date.plusDays(1)).completed)
        assertFalse(agenda.day(date.plusDays(1)).pending)
        assertEquals(session,agenda.copy(zone=java.time.ZoneId.of("America/New_York")).day(date.minusDays(1)).sessions.single())
    }

    @Test fun libraryPrescriptionsAndFolderRoundTrip()=runBlocking{
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,IronLogDatabase::class.java).allowMainThreadQueries().build()
        try{
            val dao=db.workoutDao()
            val repo=com.antigravity.ironlog.data.WorkoutRepository(context,dao)
            val b=plan("powerbuilding")
            val one=b.source.quick(1,"Legs A")
            assertEquals(listOf("squat"),one.required)
            val quick=Block.create(one,today,b.initial.filterKeys{it=="squat"},e)
            val preview=quick.prescribe(quick.plan.slots.first(),emptyList(),e,emptyMap(),true)
            val id=repo.createCustomTemplate("Legs A","Powerbuilding",preview.drafts(),"Personal")
            val saved=dao.observeTemplates().first().first{it.template.id==id}
            assertEquals("Personal",saved.template.folderName)
            assertEquals(preview.map{it.weightKg to it.reps},saved.resolveSets().map{it.weightKg to it.reps})
            val work=dao.getWorkout(repo.startFromTemplate(saved))
            assertEquals(preview.map{it.tags and 127},work.sets.map{it.tags})
            assertNull(dao.runningBlock())
        }finally{db.close()}
    }

    @Test fun swapOnlyUnlockedRecovery(){
        val b=plan("powerlifting")
        val first=b.plan.slots.first()
        val rest=b.plan.slots[2]
        val to=today.plusDays(2)
        val swapped=b.moveOne(first,to,emptySet())
        assertEquals(first.token,swapped.day(to)!!.token)
        assertEquals(rest.token,swapped.day(today)!!.token)
        assertEquals(b.plan.slots[1],swapped.plan.slots[1])
        assertEquals(b.plan,swapped.undo(today.toString(),emptySet()).plan)
        assertTrue(runCatching{b.toggleLock(rest).moveOne(first,to,emptySet())}.isFailure)
        assertTrue(runCatching{b.moveOne(first,to,b.protectedLinks(setOf(rest.date)))}.isFailure)
    }

    @Test fun oneRatedSetAfterAnEasyOpener(){
        val b=benchPlan().copy(adaptive="Automatic")
        val a=b.lift(0)
        val link=b.link(b.plan.slots.first())
        fun review(w:WorkoutWithSets)=b.review(link,listOf(w),e,today.toString(),setOf(link))
        val mixed=a.copy(sets=a.sets.mapIndexed{i,s->if(i==0)s.copy(weightKg=80.0,rpe=5.0) else s})
        val updated=review(mixed).single()
        assertTrue(updated.applied)
        assertEquals(106.25,updated.change.after,.0001)
        val m=updated.block.plan.maxes.getValue("bench")
        assertEquals(listOf(75.0,80.0,85.0,90.0,95.0,100.0,107.5),listOf(70,75,80,85,90,95,100).map{m.weight(it.toDouble(),e)})
        assertTrue(review(b.lift(0,rpe=9.5)).isEmpty())
        assertTrue(review(b.lift(0,rpe=null)).isEmpty())
        assertTrue(review(b.lift(0,80.0,5.0)).single().applied)
        val big=review(b.lift(0,87.5)).single()
        assertFalse(big.applied)
        assertEquals(109.375,big.change.after,.001)
        assertEquals(b.plan,big.block.plan)
    }
    @Test fun taperAndTestDays(){
        for((mode,days) in mapOf("powerbuilding" to listOf(37,38,39),"powerlifting" to listOf(31,33,35))){
            val old=plan(mode)
            val b=old.upgradeFinish(today.toString(),emptySet(),e).checked()
            val tests=b.plan.slots.filter{b.phase(it)=="1RM test"}
            assertEquals(days,tests.map{it.day})
            assertEquals(old.plan,b.undo(today.toString(),emptySet()).plan)
            assertEquals(b,b.record().decode())
            val slot=tests.first()
            val all=b.prescribe(slot,emptyList(),e,emptyMap(),true)
            assertTrue(all.first().isWarmup)
            val singles=all.filter{it.targetInfo()?.test==true}
            assertEquals(listOf(130.0,145.0),singles.map{it.weightKg})
            assertEquals(listOf(20.0,40.0,60.0,80.0,100.0,120.0),all.filter{it.isWarmup}.map{it.weightKg})
            assertTrue(all.any{!it.isWarmup && it.targetInfo()?.test==false})
            val attempts=singles.map{it.copy(isCompleted=true,rpe=7.0)}
            assertEquals(150.0,extraAttempt(attempts,e)!!.second,.001)
            assertEquals(145.0,extraAttempt(attempts.dropLast(1)+attempts.last().copy(weightKg=140.0),e)!!.second,.001)
            assertEquals(145.0,attemptAdvice(listOf(attempts.first()),singles.last(),e)!!.load!!,.001)
            assertNull(extraAttempt(attempts.map{it.copy(rpe=10.0)},e))
            assertNull(extraAttempt(attempts.map{it.copy(reps=0)},e))
            assertNull(extraAttempt(attempts.map{it.copy(rpe=null)},e))
            assertNull(extraAttempt(attempts.map{it.copy(tags=34)},e))
            val missed=attempts.first().copy(reps=0)
            assertNull(attemptAdvice(listOf(missed),singles.last(),e)!!.load)
            val workout=WorkoutWithSets(WorkoutEntity(1L,"Test",startedAtEpochMs=1,finishedAtEpochMs=2,exchangeId=b.link(slot)),attempts)
            assertEquals(mapOf("squat" to singles[1].weightKg),b.tested(listOf(workout)))
            val protected=old.upgradeFinish(today.toString(),setOf(b.link(slot)),e)
            assertEquals(old.plan.slots[slot.day-1],protected.plan.slots[slot.day-1])
            assertEquals(old.plan,old.copy(source=old.source.copy(step=2.5)).upgradeFinish(today.toString(),emptySet(),e).plan)
        }
        val bb=plan("bodybuilding")
        assertEquals(bb,bb.upgradeFinish(today.toString(),emptySet(),e))
    }
    @Test fun upgradeExistingCalendarOnce()=runBlocking{
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,IronLogDatabase::class.java).allowMainThreadQueries().build()
        try{
            val old=plan("powerbuilding")
            db.savePlan(null,old)
            val slot=old.plan.slots[32]
            db.launchDay(old,slot,old.prescribe(slot,emptyList(),e,emptyMap(),true),false)
            db.upgradeStrengthBlock(old.id,today,files)
            suspend fun read()=db.workoutDao().block(old.id)!!.decode()
            val b=read()
            assertEquals(2,b.finishVersion)
            assertEquals(slot,b.plan.slots[32])
            assertEquals("1RM test",b.phase(b.plan.slots[36]))
            val archive=DatabaseArchive(db,context)
            archive.restore(archive.snapshot())
            assertEquals(b,read())
            val original=b.undo(today.toString(),setOf(b.link(slot)))
            db.savePlan(b,original)
            db.upgradeStrengthBlock(old.id,today,files)
            assertEquals(old.plan,read().plan)
        }finally{db.close()}
    }

    @Test fun laterWorkCanQualifyButNeverOverrulesAMiss(){
        val original=benchPlan()
        val b=original.copy(source=original.source.copy(rows=original.source.rows.flatMap{listOf(it,it.copy(order="2",role="Backoff"))}),
            plan=original.plan.copy(slots=original.plan.slots.map{it.copy(weights=it.weights+("2" to 80.0))}))
        val workout=b.lift(0)
        fun rated(first:Double,second:Double,effort:Double)=workout.copy(sets=workout.sets.map{
            if(it.targetInfo()!!.order=="1")it.copy(weightKg=first) else it.copy(weightKg=second,rpe=effort)
        })
        fun check(w:WorkoutWithSets)=b.evaluate(listOf(w),e,today.toString())
        assertEquals(106.25,check(rated(80.0,85.0,8.0)).single().after,.001)
        assertTrue(check(rated(85.0,80.0,9.0)).isEmpty())
        assertTrue(check(rated(85.0,75.0,8.0)).isEmpty())
    }

    @Test fun calendarSwapsAndRecalibration(){
        val b=benchPlan()
        val first=b.plan.slots.first()
        val key=lifts.getValue("bench")
        val pick=ExerciseCatalogEntity(name="Machine Chest Press",muscleGroup="CHEST",equipment="machine")
        val w=b.lift(0)
        val history=w.copy(sets=w.sets.mapIndexed{i,s->s.copy(exerciseName=pick.name,weightKg=if(i==0)60.0 else 50.0)})
        val choice=replacementReference(pick,listOf(w,history),listOf(pick),e)
        assertEquals(60.0,choice.kg,.001)
        assertTrue(replacementReference(pick,listOf(w),listOf(pick),e).estimated)
        val only=b.replaceExercise(first,key,choice,setOf(first.token),emptySet(),e)
        assertEquals(b.plan.slots.drop(1),only.plan.slots.drop(1))
        val changed=b.replaceExercise(first,key,choice,b.plan.slots.map{it.token}.toSet(),emptySet(),e)
        assertEquals(47.5,changed.plan.slots.first().weights.getValue("1"),.001)
        assertEquals(45.0,changed.plan.slots.last().weights.getValue("1"),.001)
        assertEquals(changed,changed.record().decode().checked())
        val perf=changed.lift(0,70.0)
        val revised=changed.calibrate(perf,today.toString(),setOf(b.link(b.plan.slots[1])),e)
        assertEquals(changed.plan.slots.take(2),revised.plan.slots.take(2))
        assertEquals(52.5,revised.plan.slots.last().weights.getValue("1"),.001)
        assertEquals(55.0,revised.plan.slots[2].weights.getValue("1"),.001)
        assertEquals(changed.plan.maxes,revised.plan.maxes)
        assertTrue(changed.evaluate(listOf(perf),e,today.toString()).isEmpty())
        assertEquals(changed.plan,changed.modify(mapOf("bench" to Max(110.0,2.5,"kg","manual")),today.toString(),emptySet(),e).plan.copy(maxes=changed.plan.maxes))
        assertTrue(runCatching{b.replaceExercise(first,key,choice,setOf(first.token),setOf(b.link(first)),e)}.isFailure)
    }
    @Test fun peakBuffersAndTestGoalProtection(){
        val old=plan("powerbuilding")
        val b=old.copy(finishVersion=1,adaptive="Automatic").upgradeFinish(today.toString(),emptySet(),e)
        assertEquals(40,b.plan.slots.size)
        assertEquals(old.plan.slots.take(28),b.plan.slots.take(28))
        assertEquals(listOf(145.0,102.5,160.0),b.plan.slots.slice(36..38).map{it.weights["test2"]})
        assertEquals(listOf(60.0,90.0),b.rows(b.plan.slots[34]).mapNotNull{it.percent})
        assertEquals(listOf(1,2),b.rows(b.plan.slots[32]).filter{it.percent!=null}.map{it.sets})
        val revised=b.modify(b.plan.maxes+("squat" to Max(150.0,2.5,"kg","typed")),today.toString(),emptySet(),e)
        assertEquals(155.0,revised.plan.slots[36].weights.getValue("test2"),.001)
        val manual=old.copy(plan=old.plan.copy(goals=mapOf("squat" to 147.5))).upgradeFinish(today.toString(),emptySet(),e)
        assertEquals(147.5,manual.plan.slots[36].weights.getValue("test2"),.001)
        val hard=b.lift(32,125.0,9.5,1)
        val updated=b.adaptTest(hard,today.toString(),emptySet(),e)
        assertEquals(140.0,updated.plan.slots[36].weights.getValue("test2"),.001)
        assertEquals(b.plan.slots.take(36),updated.plan.slots.take(36))
        assertEquals(b,b.adaptTest(hard,today.toString(),setOf(b.link(b.plan.slots[36])),e))
        assertEquals(45,b.recoveryDays(5).plan.slots.size)
        assertEquals(b.plan,b.recoveryDays(5).undo(today.toString(),emptySet()).plan)
    }

    @Test fun automaticWarmupsRespectTheWorkingPrescription(){
        for(mode in listOf("powerbuilding","powerlifting")){
            val b=plan(mode).upgradeFinish(today.toString(),emptySet(),e,false)
            for(slot in b.plan.slots){
                val rows=b.prescribe(slot,emptyList(),e,emptyMap(),true)
                assertEquals(b.rows(slot).filterNot{it.recovery}.sumOf{it.sets},rows.count{!it.isWarmup})
                for((name,sets) in rows.groupBy{it.exerciseName}){
                    if(name !in lifts.values)continue
                    val first=sets.first{!it.isWarmup}
                    if(first.weightKg<=e.barKg)continue
                    val warm=sets.takeWhile{it.isWarmup}
                    assertTrue("$name at ${slot.date}",warm.isNotEmpty())
                    assertEquals(warm.map{it.weightKg}.distinct().sorted(),warm.map{it.weightKg})
                    assertTrue(warm.all{it.weightKg<first.weightKg && it.reps>0 && it.rpe==null && !it.isCompleted})
                }
            }
        }
        val b=benchPlan()
        val warm=b.prescribe(b.plan.slots.first(),emptyList(),e,emptyMap(),true,mapOf(lifts.getValue("bench") to "50x4")).filter{it.isWarmup}
        assertEquals(listOf(20.0 to 8,40.0 to 4,60.0 to 3),warm.map{it.weightKg to it.reps})
    }

    @Test fun scrollOwnershipAtTouchDown(){
        assertFalse(canDismissBlock(false,false,300f,0f,80f))
        assertTrue(canDismissBlock(true,false,100f,0f,80f))
        assertTrue(canDismissBlock(false,true,100f,0f,80f))
        assertFalse(canDismissBlock(true,true,-100f,0f,80f))
        assertFalse(canDismissBlock(true,true,100f,120f,80f))
    }

    @Test fun resetPreservesProtectedDates(){
        val b=plan("powerbuilding").upgradeFinish(today.toString(),emptySet(),e,false)
        val first=b.plan.slots.first()
        val altered=b.toggleLock(first).toggleLock(b.plan.slots[1]).copy(adaptive="Fixed")
        val reset=altered.resetSchedule(today,setOf(b.link(first)),e)
        assertEquals(altered.plan.slots.first(),reset.plan.slots.first())
        assertEquals(b.plan.slots.drop(1),reset.plan.slots.drop(1))
        assertEquals("Assisted",reset.adaptive)
    }

    @Test fun liveReplacementIsOptInAndScoped()=runBlocking{
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),IronLogDatabase::class.java).allowMainThreadQueries().build()
        val scope=kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob()+kotlinx.coroutines.Dispatchers.Default)
        try{
            val gym=com.antigravity.ironlog.viewmodel.GymActions(db,scope,MutableStateFlow(null),MutableStateFlow(emptyList())){error(it)}
            val base=benchPlan()
            val b=base.toggleLock(base.plan.slots[2])
            val slot=b.plan.slots.first()
            db.savePlan(null,b)
            val id=db.launchDay(b,slot,b.prescribe(slot,emptyList(),e,emptyMap(),true),false)
            val dao=db.workoutDao()
            val rows=dao.getWorkout(id).sets
            val first=rows.first{!it.isWarmup}.copy(isCompleted=true)
            dao.updateSet(first)
            val set=rows.first()
            assertNull(gym.replacePending(set,"Example","CHEST"))
            val request=requireNotNull(db.futureSwap(set,"Example",today.toString()))
            assertEquals(b,dao.block(b.id)!!.decode())
            assertFalse(request.days.any{it==slot || it.locked})
            db.applyFutureSwap(request,setOf(request.days.first().token),emptyList())
            val updated=dao.block(b.id)!!.decode()
            assertEquals(slot,updated.plan.slots.first())
            assertEquals("Example",updated.rows(updated.plan.slots[1]).first().key)
            assertEquals(first,dao.findSet(first.id))
            val w=dao.getWorkout(id)
            val finished=w.copy(workout=w.workout.copy(finishedAtEpochMs=123L),sets=w.sets.map{if(it.exerciseName=="Example")it.copy(weightKg=50.0,isCompleted=true) else it})
            val result=updated.calibrate(finished,today.toString(),setOf(b.link(slot)),e)
            assertEquals(40.0,result.plan.slots[1].weights.getValue("1"),.001)
            assertEquals(b.plan.slots.drop(2),result.plan.slots.drop(2))
            db.savePlan(updated,updated.cancelSchedule())
            assertNull(dao.runningBlock())
            assertEquals(id,dao.activeId())
        }finally{scope.cancel();db.close()}
    }
}
