package com.antigravity.ironlog.blocks

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.util.*
import kotlinx.serialization.Serializable
import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

@Serializable data class Swap(val name:String,val kg:Double,val reps:Int,val equipment:String,val estimated:Boolean=false,val liveFrom:String?=null){
    fun weight(r:Rx,e:Equipment):Double{
        if(kg<=0 || LiftingMath.assisted(name))return kg
        val effort=10-(r.rir.bounds().firstOrNull()?:0.0)
        val ratio=r.percent?.div(100) ?: minOf(1.0,LiftingMath.fraction(r.low,effort)/LiftingMath.fraction(reps,10.0))
        val load=kg*ratio
        val step=e.incrementKg.coerceAtLeast(.01)
        return if(equipment.contains("barbell",true)) {
            if(load<e.barKg && !estimated)0.0 else LiftingMath.load(maxOf(load,e.barKg),e).total
        }else (load/step).roundToInt().coerceAtLeast(1)*step
    }
}
private fun ExerciseSetEntity.validSample()=isCompleted && !isWarmup && reps in 1..100 && !missedTarget &&
    durationSeconds==0 && weightKg>0 && weightKg<=500 && tags and (LiftingMath.VARIATIONS or LiftingMath.DROP)==0 &&
    !OutlierFilter.isExtremeFirstSetTypo(this)

fun replacementReference(x:ExerciseCatalogEntity,history:List<WorkoutWithSets>,catalog:List<ExerciseCatalogEntity>,e:Equipment):Swap {
    val rows=OutlierFilter.cleanWorkouts(history).asSequence().filter{it.workout.finishedAtEpochMs!=null}.flatMap{it.sets.asSequence()}.filter{it.validSample()}
    val best=rows.filter{it.exerciseName==x.name}.maxWithOrNull(compareBy<ExerciseSetEntity>{
        if(LiftingMath.assisted(x.name))-it.weightKg else it.weightKg
    }.thenBy{it.reps})
    if(best!=null)return Swap(x.name,best.weightKg,best.reps,x.equipment)
    val a=ExerciseTaxonomy.classify(x)
    val peers=catalog.filter{it.equipment==x.equipment && it.name!=x.name && it.muscleGroup==x.muscleGroup &&
        a.family!="unknown" && ExerciseTaxonomy.classify(it).let{b->a.family==b.family && a.unilateral==b.unilateral}}.map{it.name}.toSet()
    val samples=rows.filter{it.exerciseName in peers}.map{it.weightKg}.sorted().toList()
    val light=when{
        LiftingMath.assisted(x.name) || x.equipment.contains("body",true) || x.equipment=="none"->0.0
        samples.isNotEmpty()->samples[samples.size/2]*.75
        x.equipment.contains("barbell",true)->e.barKg
        else->e.incrementKg.coerceAtLeast(.01)
    }
    return Swap(x.name,light,12,x.equipment,true)
}

fun Block.swapDays(slot:Slot,key:String,protected:Set<String>)=plan.slots.filter{s->
    s.date>=slot.date && !s.locked && link(s) !in protected && rows(s).any{it.key==key && it.base !in lockedLifts && !it.order.startsWith("test")}
}
fun Block.replaceExercise(slot:Slot,key:String,choice:Swap,tokens:Set<String>,protected:Set<String>,e:Equipment):Block{
    require(status=="active" && slot in plan.slots && slot.token in tokens && key!=choice.name)
    val eligible=swapDays(slot,key,protected).map{it.token}.toSet()
    require(eligible.containsAll(tokens)){"Schedule changed. Reopen this workout."}
    return revise(plan.copy(slots=plan.slots.map{s->
        if(s.token !in tokens)return@map s
        val rows=rows(s)
        require(rows.none{it.key==choice.name}){"Already in "+rows.first().session}
        val affected=rows.filter{it.key==key && it.base !in lockedLifts && !it.order.startsWith("test")}
        s.copy(swaps=s.swaps+affected.associate{it.order to choice},weights=s.weights+affected.associate{it.order to choice.weight(it,e)})
    })).checked()
}

// Rebase only block replacements, never the corresponding competition lift.
fun Block.calibrate(w:WorkoutWithSets,from:String,protected:Set<String>,e:Equipment):Block{
    val slot=plan.slots.find{link(it)==w.workout.exchangeId}?:return this
    if(status!="active" || isDeload(slot) || slot.locked || w.workout.finishedAtEpochMs==null)return this
    val samples=w.sets.filter{a->
        val source=a.originalExercise
        a.validSample() && rows(slot).none{it.key==(source?:a.exerciseName) && it.easy} &&
            (if(source==null)slot.swaps[a.targetInfo()?.order]?.name==a.exerciseName
             else rows(slot).any{it.key==source})
    }
        .groupBy{it.exerciseName}.mapValues{it.value.maxBy{a->a.weightKg}}.filterValues{it.targetInfo()?.plannedKg!=it.weightKg}
    if(samples.isEmpty())return this
    val next=plan.slots.map{s->
        if(s.date<=slot.date || s.date<from || link(s) in protected || s.locked)return@map s
        val loads=s.weights.toMutableMap()
        val changes=s.swaps.mapValues{(order,swap)->
            val a=samples[swap.name]?:return@mapValues swap
            if(a.originalExercise!=null && swap.liveFrom!=link(slot))return@mapValues swap
            val r=rows(s).first{it.order==order}
            if(r.base in lockedLifts)return@mapValues swap
            swap.copy(kg=a.weightKg,reps=a.reps,estimated=false,liveFrom=null).also{loads[order]=it.weight(r,e)}
        }
        s.copy(swaps=changes,weights=loads)
    }
    return revise(plan.copy(slots=next))
}

data class FutureSwap(val workoutId:Long,val block:Block,val key:String,val replacement:ExerciseCatalogEntity,val days:List<Slot>)

suspend fun IronLogDatabase.futureSwap(set:ExerciseSetEntity,name:String,today:String):FutureSwap? {
    val dao=workoutDao()
    val link=dao.activeById(set.workoutId)?.exchangeId?:return null
    if(!link.startsWith("block:"))return null
    val b=dao.runningBlock()?.let{dao.block(it)?.decode()}?:return null
    val current=b.plan.slots.find{b.link(it)==link}?:return null
    val key=set.originalExercise?:set.exerciseName
    if(b.status!="active" || b.rows(current).none{it.key==key && !it.order.startsWith("test")})return null
    val entry=dao.getExerciseCatalogOnce().find{it.name.equals(name,true)}?:return null
    val protected=dao.linkedDays().toSet()+b.protectedLinks(dao.manualDates())
    val days=b.swapDays(current,key,protected).filter{s->s.date>current.date && s.date>=today &&
        b.rows(s).none{it.key.equals(entry.name,true)}}
    return if(days.isEmpty())null else FutureSwap(set.workoutId,b,key,entry,days)
}

suspend fun IronLogDatabase.applyFutureSwap(request:FutureSwap,tokens:Set<String>,history:List<WorkoutWithSets>){
    val b=request.block
    val dao=workoutDao()
    require(tokens.isNotEmpty() && request.days.map{it.token}.containsAll(tokens))
    val first=request.days.first{it.token in tokens}
    val gear=dao.equipment().first()?:Equipment()
    val link=requireNotNull(dao.activeById(request.workoutId)?.exchangeId)
    val ref=replacementReference(request.replacement,history,dao.getExerciseCatalogOnce(),gear).copy(liveFrom=link)
    val protected=dao.linkedDays().toSet()+b.protectedLinks(dao.manualDates())
    val updated=b.replaceExercise(first,request.key,ref,tokens,protected,gear)
    withTransaction{
        require(dao.activeById(request.workoutId)?.exchangeId==link){"Workout already finished"}
        require(dao.getWorkout(request.workoutId).sets.any{it.originalExercise==request.key && it.exerciseName==request.replacement.name}){"Replacement changed"}
        savePlan(b,updated)
    }
}
