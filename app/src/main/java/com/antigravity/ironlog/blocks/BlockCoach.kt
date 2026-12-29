package com.antigravity.ironlog.blocks

import androidx.room.withTransaction
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.*
import com.antigravity.ironlog.util.*
import java.time.LocalDate
import kotlin.math.*

fun WorkoutEntity.programmed()=exchangeId?.startsWith("block:")==true
fun ExerciseSetEntity.blockRest()=blockTarget?.substringAfter("Rest ","")?.substringBefore(" · ")?.substringBefore("\n")?.let(::restSeconds)

object BlockCoach {
    fun advice(work:WorkoutWithSets?,unit:WeightUnit):String? {
        if(work?.workout?.programmed()!=true)return null
        val rows=work.sets.sortedWith(compareBy({it.exerciseOrder},{it.setNumber})).filter{!it.isCompleted && !it.isWarmup}
        return rows.distinctBy{it.exerciseName to it.blockTarget}.joinToString("\n"){s->
            s.exerciseName+" · "+(if(s.weightKg>0)unit.format(s.weightKg)+" × " else "")+s.reps+" · "+s.blockTarget.orEmpty()
        }.ifEmpty{"Scheduled work complete."}
    }

    fun outside(mode:String,s:OverloadSuggestion):OverloadSuggestion {
        if(mode !in modes)return s
        if(mode!="bodybuilding" && s.exerciseName in lifts.values) {
            val n=when{ s.top && s.lastAvgReps==1->1;s.lastAvgReps<=3->3;else->5 }
            if(s.status in listOf(Performance.DECLINING,Performance.FATIGUE,Performance.TEMPORARY))return s
            return s.copy(headline="Skill practice · $n reps",rationale="Keep reps in reserve. "+s.rationale,canApply=false)
        }
        return if(mode=="powerlifting")s else s.copy(rationale="Reps before load. "+s.rationale)
    }

    // Accessory loads come only from the same exercise, never from an SBD max.
    fun accessory(r:Rx,history:List<WorkoutWithSets>,e:Equipment,deload:Boolean):Pair<Double,Int>{
        val samples=history.sortedByDescending{it.workout.startedAtEpochMs}.asSequence().map{w->
            w.sets.filter{it.exerciseName==r.key && it.isCompleted && !it.isWarmup && it.durationSeconds==0 &&
                it.tags and 95==r.tags && it.weightKg in 0.0..500.0 && it.reps in 0..100}
        }
        val rows=samples.firstOrNull{g->g.any{it.reps>0}}?:return 0.0 to r.low
        val load=rows.first{it.reps>0}.weightKg
        val inverse=LiftingMath.assisted(r.key)
        if(deload){
            if(rows.any{"Deload" in it.blockTarget.orEmpty()} || load==0.0 || inverse)return load to r.low
            return (load*.85/e.incrementKg).roundToInt()*e.incrementKg to r.low
        }
        val effort=r.rir.bounds().firstOrNull()
        val hit=rows.size==r.sets && rows.all{it.reps>=r.high && it.weightKg==load && effort!=null &&
            it.rpe!=null && 10-it.rpe>=effort && !it.missedTarget && it.tags and 32==0}
        val step=e.incrementKg
        if(hit && load>0 && step<=load*.05) {
            val next=load+if(inverse)-step else step
            if(!r.key.contains("barbell",true) || abs(LiftingMath.load(next,e).total-next)<.001)return next to r.low
        }
        val reps=rows.minOf{it.reps}
        val add=rows.all{!it.missedTarget && it.tags and 32==0 && (it.rpe==null || 10-it.rpe>=(effort?:0.0))}
        return load to (reps+if(add)1 else 0).coerceIn(r.low,r.high)
    }

    fun hint(b:Block,base:String,history:List<WorkoutWithSets>,e:Equipment,today:String):Double?{
        val m=b.plan.maxes[base]?:return null
        val target=b.plan.slots.firstOrNull{it.date>=today && b.rows(it).any{r->r.base==base}}?:return null
        val stage=b.rows(target).first().stage
        if(stage>=4)return null
        val done=history.associateBy{it.workout.exchangeId}
        val exposures=b.plan.slots.filter{it.date<target.date}.asReversed().mapNotNull{s->
            val w=done[b.link(s)]?:return@mapNotNull null
            val r=b.rows(s).firstOrNull{it.base==base && it.key==lifts[base]}?:return@mapNotNull null
            val rows=w.sets.filter{it.exerciseName==r.key && it.tags and 95==r.tags && !it.isWarmup}
            val rir=r.rir.bounds()
            val outcome=when{
                rows.any{it.isCompleted && (it.missedTarget || (it.rpe!=null && rir.isNotEmpty() && 10-it.rpe<rir.first()))}->-1
                rows.size==r.sets && rir.isNotEmpty() && rows.all{it.isCompleted && it.targetReps==r.low && it.weightKg==s.weights[r.order] && it.rpe!=null && 10-it.rpe>=rir.last()+1 && it.tags and 32==0}->1
                else->0
            }
            (r.role to r.reps) to outcome
        }
        val last=exposures.firstOrNull()?:return null
        val pair=exposures.takeWhile{it.second==last.second}.filter{it.first==last.first}
        if(pair.size<2 || last.second==0)return null
        val next=m.value+m.step*last.second
        if(next<=0 || abs(LiftingMath.load(next/m.factor,e).total-next/m.factor)>.001)return null
        return next
    }
}

fun Block.prescribe(slot:Slot,history:List<WorkoutWithSets>,e:Equipment,groups:Map<String,String>):List<ExerciseSetEntity>{
    val names=mutableMapOf<String,Int>()
    val counts=mutableMapOf<String,Int>()
    return rows(slot).filterNot{it.recovery}.flatMap{r->
        val bodyDrop=source.mode=="bodybuilding" && !source.custom && r.stage==6
        val (kg,reps)=slot.weights[r.order]?.let{it to r.low}?:if(r.percent!=null)0.0 to r.low else BlockCoach.accessory(r,history,e,bodyDrop)
        val note=listOfNotNull(r.role,r.reps+" reps",r.rir.takeIf{it.isNotBlank()}?.let{if(it.equals("Pump",true))it else "$it RIR"},
            r.rest.takeIf{it.isNotBlank()}?.let{"Rest $it"},if(bodyDrop)"Deload" else null,
            if((r.percent?:0.0)>=97.5)"Optional · lower or skip after a hard warmup" else null,
            r.cue.ifBlank{cues[r.base].orEmpty()}.takeIf{it.isNotEmpty()}).joinToString(" · ")
        List(r.sets){
            val n=(counts[r.key]?:0)+1
            counts[r.key]=n
            ExerciseSetEntity(workoutId=0,exerciseName=r.key,muscleGroup=groups[r.key]?:extraLifts[r.key]?:"FULL_BODY",
                setNumber=n,reps=reps,targetReps=reps,weightKg=kg,blockTarget=note,exerciseOrder=names.getOrPut(r.key){names.size},
                manualTarget=true,tags=r.tags)
        }
    }
}
fun List<ExerciseSetEntity>.drafts()=groupBy{it.exerciseName}.map{(name,g)->
    TemplateExerciseDraft(name,MuscleGroup.fromNameOrDefault(g.first().muscleGroup),setPlans=g.map{TemplateSetPlan(it.reps,it.weightKg,workTag=it.tags)},
        notes=g.map{it.blockTarget.orEmpty()}.distinct().joinToString("\n"))
}

suspend fun IronLogDatabase.savePlan(old:Block?,b:Block)=withTransaction{
    val dao=workoutDao()
    b.checked()
    require(dao.block(b.id)?.decode()==old){"Block changed. Reopen the preview."}
    if(b.status in listOf("active","paused")){
        require(dao.runningBlock()?.let{it==b.id}!=false){"End the existing block first"}
        val manual=dao.manualDates().toSet()
        require(b.plan.slots.none{it.date in manual && it !in old?.plan?.slots.orEmpty()}){"Calendar conflict. Choose another date."}
        require(b.source.required.all{it in b.plan.maxes} && b.source.rows.all{it.recovery || it.key.isNotBlank()})
    }
    if(old!=null){
        val linked=dao.linkedDays().toSet()
        require(old.plan.slots.filter{old.link(it) in linked}.all{it in b.plan.slots}){"Completed or active sessions are locked"}
    }
    val record=b.record()
    require(record.payload.toByteArray().size<1_500_000){"Block too large. Split it or archive and repeat."}
    dao.writeBlock(record)
}
suspend fun IronLogDatabase.launchDay(b:Block,s:Slot,sets:List<ExerciseSetEntity>,standalone:Boolean)=withTransaction{
    val dao=workoutDao()
    require(sets.isNotEmpty())
    if(!standalone){
        require(dao.block(b.id)?.decode()==b && b.status=="active" && s in b.plan.slots)
        require(s.date==LocalDate.now().toString() && s.date !in dao.manualDates()){"Move the session to a free date first"}
    }
    val link=b.link(s)
    require(link !in dao.linkedDays() && dao.activeId()==null){"Already started. Check the active session or History."}
    dao.startOnce(WorkoutEntity(name=b.rows(s).first().session,startedAtEpochMs=System.currentTimeMillis(),exchangeId=link),sets)
}

