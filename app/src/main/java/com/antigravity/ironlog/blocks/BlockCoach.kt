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
    val plannedKg:Double,val plannedReps:Int,val role:Int,val suggestion:Double?=null,
    val originalKg:Double?=null,val stage:Int?=null,val targetRir:String="",val variation:String="",
    val percent:Double?=null,val reference:Double?=null,val offerReps:Int?=null,val test:Boolean=false,val stepKg:Double?=null,val startKg:Double?=null,val edited:Boolean=false,val detail:String=""){
    fun encode()=Json.encodeToString(this)
}
fun ExerciseSetEntity.targetInfo()=blockTarget?.let{raw->
    runCatching{Json.decodeFromString<BlockTarget>(raw)}.getOrElse{BlockTarget("",raw,null,raw.contains("Deload"),weightKg,reps,tags and 95)}
}
fun ExerciseSetEntity.blockRest()=targetInfo()?.seconds
fun ExerciseSetEntity.effectiveRest(sets: List<ExerciseSetEntity>, regular: Int, overrideSeconds: Int = 0): Int =
    overrideSeconds.takeIf { it in 5..600 }
        ?: blockRest()?.takeIf { it in 5..600 }
        ?: LiftingMath.restSeconds(this, sets, regular).coerceIn(5, 600)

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
        val rows=b.prescribe(s,history,equipment,emptyMap(),true).filterNot{it.isWarmup}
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
                it.originalExercise==null && it.tags and 95==r.tags && it.weightKg in 0.0..500.0 && it.reps in 0..100}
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
        if(hit && load>0) {
            val previous=samples.flatten().filter{it.reps>0 && !it.missedTarget}.take(36).map{it.weightKg}.toList()
            val next=ProgressiveOverloadEngine.nextLoad(r.key,load,e,null,inverse,previous)
            if(next!=null && abs(next-load)<=load*.10)return next to r.low
        }
        val reps=rows.minOf{it.reps}
        val add=rows.all{!it.missedTarget && it.tags and 32==0 && (it.rpe==null || 10-it.rpe>=(effort?:0.0))}
        return load to (reps+if(add)1 else 0).coerceIn(r.low,r.high)
    }

    fun hint(b:Block,base:String,history:List<WorkoutWithSets>,e:Equipment,today:String):Double?{
        return b.evaluate(history,e,today).firstOrNull{it.base==base}?.after
    }
}

fun Block.prescribe(slot:Slot,history:List<WorkoutWithSets>,e:Equipment,groups:Map<String,String>,awaitAcceptance:Boolean=false,warmups:Map<String,String> = emptyMap()):List<ExerciseSetEntity>{
    val newest=history.sortedByDescending{it.workout.startedAtEpochMs}
    val names=mutableMapOf<String,Int>()
    val counts=mutableMapOf<String,Int>()
    val work=rows(slot).filterNot{it.recovery}.flatMap{r->
        val bodyDrop=source.mode=="bodybuilding" && !source.custom && r.stage==6
        val (normal,reps)=slot.weights[r.order]?.let{it to r.low}?:if(r.percent!=null)0.0 to r.low else BlockCoach.accessory(r,newest,e,bodyDrop,adaptive=="Fixed" && !bodyDrop)
        val kg=if(bodyDrop && r.order in slot.swaps && !LiftingMath.assisted(r.key)) (normal*.85/e.incrementKg).roundToInt()*e.incrementKg else if(r.easy && !LiftingMath.assisted(r.key) && normal>0){
            val step=e.incrementKg.coerceAtLeast(.01)
            if(r.key.contains("Barbell",true)) LiftingMath.load(maxOf(e.barKg,normal*.5),e).total
            else (normal*.5/step).roundToInt()*step
        }else normal
        val note=listOfNotNull(r.role,if(slot.swaps[r.order]?.estimated==true)"Estimated · adjust in logger" else null,if(kg==0.0 && r.percent!=null)"Check plates · load unset" else null,r.reps+" reps",r.rir.takeIf{it.isNotBlank()}?.let{if(it.equals("Pump",true))it else "$it RIR"},
            r.rest.takeIf{it.isNotBlank()}?.let{"Rest $it"},if(bodyDrop)"Deload" else null,
            if(slot.finish.isEmpty() && (r.percent?:0.0)>=97.5)"Optional · lower or skip after a hard warmup" else null,
            r.cue.ifBlank{if(r.order in slot.swaps)"" else cues[r.base].orEmpty()}.takeIf{it.isNotEmpty()}).joinToString(" · ")
        val prior=if(awaitAcceptance && r.order !in slot.swaps && !r.easy && !bodyDrop && r.load==null && r.percent==null)
            BlockCoach.accessory(r,newest,e,bodyDrop,true) else kg to reps
        val pending=abs(prior.first-kg)>.001 && !bodyDrop && adaptive!="Fixed"
        val prescribed=if(pending || adaptive=="Fixed" && !bodyDrop)prior.first else kg
        val target=BlockTarget(r.order,note,r.seconds,isDeload(slot),prescribed,if(pending)prior.second else reps,r.tags,if(pending)kg else null,
            if(r.order in slot.swaps)prescribed else slot.original[r.order]?:r.percent?.let{initial[r.base]?.weight(it,e)}?:prescribed,r.stage,r.rir,r.key,r.percent,plan.maxes[r.base]?.value,if(pending)reps else null,
            slot.finish.isNotEmpty() && r.order.startsWith("test"),
            if(slot.finish.isEmpty())null else plan.maxes[r.base]?.let{it.step/it.factor},
            if(slot.finish.isEmpty())null else initial[r.base]?.let{it.value/it.factor}).encode()
        val actualReps=if(pending)prior.second else reps
        val step=heavyTarget(slot,r,newest,e)
        val choice=step?.let{t->adjustments.lastOrNull{it.heavy?.token==slot.token && it.heavy.order==r.order}?.heavy?.accepted}
        val use=choice?: (adaptive=="Automatic")
        List(r.sets){i->
            val next=step?.loads?.get(i)
            val actual=if(use && next!=null)next else prescribed
            val info=if(step==null || choice==false)target else Json.decodeFromString<BlockTarget>(target).copy(
                plannedKg=actual,suggestion=if(use)null else next,
                detail=step.reason+" · "+step.label()).encode()
            val n=(counts[r.key]?:0)+1
            counts[r.key]=n
            ExerciseSetEntity(workoutId=0,exerciseName=r.key,muscleGroup=groups[r.key]?:extraLifts[r.key]?:"FULL_BODY",
                setNumber=n,reps=actualReps,targetReps=actualReps,weightKg=actual,blockTarget=info,exerciseOrder=names.getOrPut(r.key){names.size},
                manualTarget=true,tags=r.tags)
        }
    }
    return work.groupBy{it.exerciseName}.flatMap{(name,sets)->
        val first=sets.first()
        if(first.targetInfo()?.test==true)return@flatMap testRamp(sets,e)
        if(name !in lifts.values || sets.any{it.isWarmup} || first.weightKg<=e.barKg)return@flatMap sets
        val standard=TrainingTools.presets.getValue("Standard")
        val spec=warmups[name]?.takeIf{it.isNotBlank()}?:standard
        val ramp=TrainingTools.warmup(spec,first.weightKg,e,true,emptyList()).ifEmpty{
            TrainingTools.warmup(standard,first.weightKg,e,true,emptyList())
        }
        val warm=ramp.mapIndexed{i,(kg,n)->first.copy(setNumber=i+1,tags=LiftingMath.WARMUP or TrainingTools.GENERATED,
            weightKg=kg,reps=n,targetReps=n,blockTarget=BlockTarget("warm$i","Warmup · $n reps",90,false,kg,n,1).encode())}
        warm+sets.map{it.copy(setNumber=it.setNumber+warm.size)}
    }
}

private fun testRamp(work:List<ExerciseSetEntity>,e:Equipment):List<ExerciseSetEntity>{
    val first=work.first()
    if(first.targetInfo()?.test!=true || first.weightKg<=e.barKg)return work
    val warm=TrainingTools.barRamp(first.weightKg,e,true)
        .mapIndexed{i,(kg,n)->first.copy(setNumber=i+1,tags=1,weightKg=kg,reps=n,targetReps=n,
            blockTarget=BlockTarget("warm$i","Warmup · $n reps",90,false,kg,n,1).encode())}
    return warm+work.map{it.copy(setNumber=it.setNumber+warm.size)}
}
fun List<ExerciseSetEntity>.drafts()=groupBy{it.exerciseName}.map{(name,g)->
    TemplateExerciseDraft(name,MuscleGroup.fromNameOrDefault(g.first().muscleGroup),setPlans=g.map{TemplateSetPlan(it.reps,it.weightKg,isWarmup=it.isWarmup,workTag=if(it.isWarmup)0 else it.tags)},
        notes=g.map{it.targetInfo()?.text?:it.notes}.distinct().joinToString("\n"))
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
        require(s.date !in dao.manualDates()){"Move the session to a free date first"}
    }
    val link=b.link(s)
    require(link !in dao.linkedDays() && dao.activeId()==null){"Already started. Check the active session or History."}
    dao.startOnce(WorkoutEntity(name=b.rows(s).first().session,startedAtEpochMs=System.currentTimeMillis(),exchangeId=link),sets)
}
