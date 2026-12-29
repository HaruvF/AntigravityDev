package com.antigravity.ironlog.blocks

import androidx.room.withTransaction
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.*
import com.antigravity.ironlog.util.*
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.*

fun WorkoutEntity.programmed()=exchangeId?.startsWith("block:")==true
@Serializable data class BlockTarget(val order:String,val text:String,val seconds:Int?,val deload:Boolean,
    val plannedKg:Double,val plannedReps:Int,val role:Int,val suggestion:Double?=null){
    fun encode()=Json.encodeToString(this)
}
fun ExerciseSetEntity.targetInfo()=blockTarget?.let{raw->
    runCatching{Json.decodeFromString<BlockTarget>(raw)}.getOrElse{BlockTarget("",raw,null,raw.contains("Deload"),weightKg,reps,tags and 95)}
}
fun ExerciseSetEntity.blockRest()=targetInfo()?.seconds
fun ExerciseSetEntity.withoutOffer()=targetInfo()?.copy(suggestion=null)?.encode()

object BlockCoach {
    fun advice(work:WorkoutWithSets?,unit:WeightUnit):String? {
        if(work?.workout?.programmed()!=true)return null
        val rows=work.sets.sortedWith(compareBy({it.exerciseOrder},{it.setNumber})).filter{!it.isCompleted && !it.isWarmup}
        return rows.distinctBy{it.exerciseName to it.blockTarget}.joinToString("\n"){s->
            s.exerciseName+" · "+(if(s.weightKg>0)unit.format(s.weightKg)+" × " else "")+s.reps+" · "+s.targetInfo()?.text.orEmpty()+s.targetInfo()?.suggestion?.let{" · Consider "+unit.format(it)}.orEmpty()
        }.ifEmpty{"Scheduled work complete."}
    }

    fun scheduled(b:Block,s:Slot,unit:WeightUnit,history:List<WorkoutWithSets>,equipment:Equipment):List<OverloadSuggestion>{
        val rows=b.prescribe(s,history,equipment,emptyMap())
        return rows.groupBy{it.exerciseName}.map{(name,g)->
            val first=g.first()
            val headline=g.groupBy{it.blockTarget}.values.joinToString(" · "){group->
                val row=group.first()
                val load=if(row.weightKg>0)unit.format(row.weightKg)+" " else ""
                load+group.size+" × "+row.reps
            }
            OverloadSuggestion(name,MuscleGroup.fromNameOrDefault(first.muscleGroup),SuggestionActionType.DELOAD_CHECK,
                headline,g.mapNotNull{it.targetInfo()?.text}.distinct().joinToString("\n"),b.labelsForCoach(s),
                first.weightKg,first.reps,g.size,0.0,0,canApply=false)
        }
    }
    private fun Block.labelsForCoach(s:Slot)=source.mode+" · Stage "+rows(s).first().stage

    fun outside(mode:String,s:OverloadSuggestion):OverloadSuggestion {
        if(mode !in modes)return s
        if(mode!="bodybuilding" && s.exerciseName in lifts.values) {
            val n=when{ s.top && s.lastAvgReps==1->1;s.lastAvgReps<=3->3;else->5 }
            if(s.status in listOf(Performance.DECLINING,Performance.FATIGUE,Performance.TEMPORARY))return s
            return s.copy(headline="Skill practice · $n reps",rationale="Keep reps in reserve. "+s.rationale,canApply=false)
        }
        if(mode=="powerlifting")return s
        if(s.actionType==SuggestionActionType.INCREASE_WEIGHT &&
            (s.repRange==null || abs(s.suggestedWeightKg-s.lastWeightKg)>s.lastWeightKg*.05))
            return s.copy(headline="Hold load · build reps",rationale="Use the smallest available step after reaching the rep ceiling.",canApply=false)
        return s.copy(rationale="Reps before load. "+s.rationale)
    }

    // Accessory loads come only from the same exercise, never from an SBD max.
    fun accessory(r:Rx,history:List<WorkoutWithSets>,e:Equipment,deload:Boolean,baseline:Boolean=false):Pair<Double,Int>{
        val samples=history.asSequence().map{w->
            w.sets.filter{it.exerciseName==r.key && it.isCompleted && !it.isWarmup && it.durationSeconds==0 &&
                it.tags and 95==r.tags && it.weightKg in 0.0..500.0 && it.reps in 0..100}
        }
        val rows=samples.firstOrNull{it.isNotEmpty()}?:return 0.0 to r.low
        if(rows.none{it.reps>0})return 0.0 to r.low
        val load=rows.first{it.reps>0}.weightKg
        if(baseline)return load to rows.minOf{it.reps}.coerceIn(r.low,r.high)
        val inverse=LiftingMath.assisted(r.key)
        if(deload){
            if(rows.any{it.targetInfo()?.deload==true} || load==0.0 || inverse)return load to r.low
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
        if(stage>=4 || target.locked || b.source.custom)return null
        val done=history.associateBy{it.workout.exchangeId}
        val exposures=b.plan.slots.filter{it.date<target.date}.asReversed().mapNotNull{s->
            val w=done[b.link(s)]?:return@mapNotNull null
            val r=b.rows(s).firstOrNull{it.base==base && it.key==lifts[base]}?:return@mapNotNull null
            val rows=w.sets.filter{it.exerciseName==r.key && it.tags and 95==r.tags && !it.isWarmup}
            val rir=r.rir.bounds()
            val outcome=when{
                w.completedSets.any{it.exerciseName==r.key && it.missedTarget}->-1
                rows.any{it.originalExercise!=null}->0
                rows.any{it.isCompleted && (it.missedTarget || (it.rpe!=null && rir.isNotEmpty() && 10-it.rpe<rir.first()))}->-1
                rows.size==r.sets && rir.isNotEmpty() && rows.all{it.isCompleted && it.targetReps==r.low && it.weightKg==s.weights[r.order] && it.rpe!=null && 10-it.rpe>=rir.last()+1 && it.tags and 32==0}->1
                else->0
            }
            (r.role to r.reps) to outcome
        }
        val last=exposures.firstOrNull()?:return null
        val pair=exposures.takeWhile{it.second*last.second>=0}.filter{it.first==last.first && it.second==last.second}
        if(pair.size<2 || last.second==0)return null
        val next=m.value+m.step*last.second
        if(next<=0 || abs(LiftingMath.load(next/m.factor,e).total-next/m.factor)>.001)return null
        return next
    }
}

fun Block.prescribe(slot:Slot,history:List<WorkoutWithSets>,e:Equipment,groups:Map<String,String>,awaitAcceptance:Boolean=false):List<ExerciseSetEntity>{
    val newest=history.sortedByDescending{it.workout.startedAtEpochMs}
    val names=mutableMapOf<String,Int>()
    val counts=mutableMapOf<String,Int>()
    return rows(slot).filterNot{it.recovery}.flatMap{r->
        val bodyDrop=source.mode=="bodybuilding" && !source.custom && r.stage==6
        val (kg,reps)=slot.weights[r.order]?.let{it to r.low}?:if(r.percent!=null)0.0 to r.low else BlockCoach.accessory(r,newest,e,bodyDrop)
        val note=listOfNotNull(r.role,if(kg==0.0 && r.percent!=null)"Check plates · load unset" else null,r.reps+" reps",r.rir.takeIf{it.isNotBlank()}?.let{if(it.equals("Pump",true))it else "$it RIR"},
            r.rest.takeIf{it.isNotBlank()}?.let{"Rest $it"},if(bodyDrop)"Deload" else null,
            if((r.percent?:0.0)>=97.5)"Optional · lower or skip after a hard warmup" else null,
            r.cue.ifBlank{cues[r.base].orEmpty()}.takeIf{it.isNotEmpty()}).joinToString(" · ")
        val prior=if(awaitAcceptance && r.load==null && r.percent==null)
            BlockCoach.accessory(r,newest,e,bodyDrop,true) else kg to reps
        val pending=abs(prior.first-kg)>.001
        val target=BlockTarget(r.order,note,r.seconds,bodyDrop,kg,reps,r.tags,if(pending)kg else null).encode()
        val actualReps=if(pending)prior.second else reps
        List(r.sets){
            val n=(counts[r.key]?:0)+1
            counts[r.key]=n
            ExerciseSetEntity(workoutId=0,exerciseName=r.key,muscleGroup=groups[r.key]?:extraLifts[r.key]?:"FULL_BODY",
                setNumber=n,reps=actualReps,targetReps=actualReps,weightKg=prior.first,blockTarget=target,exerciseOrder=names.getOrPut(r.key){names.size},
                manualTarget=true,tags=r.tags)
        }
    }
}
fun List<ExerciseSetEntity>.drafts()=groupBy{it.exerciseName}.map{(name,g)->
    TemplateExerciseDraft(name,MuscleGroup.fromNameOrDefault(g.first().muscleGroup),setPlans=g.map{TemplateSetPlan(it.reps,it.weightKg,workTag=it.tags)},
        notes=g.map{it.targetInfo()?.text.orEmpty()}.distinct().joinToString("\n"))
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
