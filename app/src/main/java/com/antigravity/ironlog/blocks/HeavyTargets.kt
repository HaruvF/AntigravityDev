package com.antigravity.ironlog.blocks

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.util.LiftingMath
import kotlin.math.abs
import kotlin.math.min
import kotlinx.serialization.Serializable

@Serializable data class HeavyTarget(val token:String,val order:String,val loads:List<Double>,val reps:Int,
    val evidence:String,val reason:String,val accepted:Boolean=true) {
    fun label()=loads.joinToString(" / ") { it.toString().removeSuffix(".0") }+" kg × "+reps
}

private fun Block.heavy(s:Slot,r:Rx)=s.finish.isEmpty() && !isDeload(s) && r.stage<4 &&
    r.order !in s.swaps && r.base !in lockedLifts && r.key==lifts[r.base] && r.percent!=null &&
    r.low in 2..5 && r.low==r.high && r.tags in listOf(0,2) &&
    Regex("heavy|triples",RegexOption.IGNORE_CASE).containsMatchIn(r.role) &&
    !Regex("volume|tech|taper|deload|peak|test",RegexOption.IGNORE_CASE).containsMatchIn(r.role+" "+r.session)

// Read through linked history so upgrades can resolve plans already in Calendar without rewriting workouts.
fun Block.heavyTarget(slot:Slot,r:Rx,history:List<WorkoutWithSets>,e:Equipment):HeavyTarget? {
    if(adaptive=="Fixed" || slot.locked || !heavy(slot,r))return null
    val current=slot.weights[r.order]?:return null
    if(history.any{it.workout.exchangeId==link(slot)})return null
    val prior=plan.slots.lastOrNull{v->v.date<slot.date && rows(v).any{
        it.key==r.key && it.role==r.role && it.sets==r.sets && it.reps==r.reps && it.tags==r.tags && heavy(v,it)
    }}?:return null
    val id=link(prior)
    val workout=history.find{it.workout.exchangeId==id && it.workout.finishedAtEpochMs!=null}?:return null
    val previous=rows(prior).first{it.key==r.key && it.role==r.role}
    val sets=workout.sets.filter{!it.isWarmup && it.exerciseName==r.key && it.targetInfo()?.order==previous.order}.sortedBy{it.setNumber}
    if(sets.size!=r.sets || sets.any{!it.isCompleted || it.originalExercise!=null || it.tags and 95!=r.tags ||
        it.weightKg !in .01..500.0 || it.targetInfo()?.variation!=r.key ||
        Regex("partial|short rom|reduced rom|half rep",RegexOption.IGNORE_CASE).containsMatchIn(it.notes)})return null
    val best=sets.maxWith(compareBy<ExerciseSetEntity>{it.weightKg}.thenBy{it.reps})
    val priorLoads=sets.map{it.targetInfo()!!.plannedKg}
    val missed=sets.indices.any{sets[it].weightKg<priorLoads[it]-.001 || sets[it].reps<r.low}
    val reserve=previous.rir.bounds().firstOrNull()?:0.0
    val hard=sets.any{it.tags and 32!=0 || (it.rpe?:0.0)>=min(9.5,12.0-reserve)}
    if(best.weightKg>priorLoads.max()*1.35 || priorLoads.any{it<=0.0})return null
    val m=plan.maxes.getValue(r.base)
    val step=m.step/m.factor
    val loads=when {
        missed -> sets.mapIndexed{i,s->min(priorLoads[i],s.weightKg)-if(s.reps<r.low)step else 0.0}
        hard -> sets.mapIndexed{i,s->min(priorLoads[i],s.weightKg)}
        best.reps>r.low && best.weightKg>priorLoads.min() && best.weightKg>=current ->
            List(r.sets){best.weightKg}
        sets.map{it.weightKg}.distinct().size>1 -> {
            val result=sets.map{it.weightKg}.toMutableList()
            val lower=result.indexOfFirst{it<best.weightKg}
            result[lower]=min(best.weightKg,result[lower]+step)
            result
        }
        best.weightKg>priorLoads.max() -> List(r.sets){best.weightKg}
        else -> {
            if(best.weightKg+step<current && sets.none{it.targetInfo()?.detail?.isNotEmpty()==true})return null
            sets.indices.map{best.weightKg+if(it==0)step else 0.0}
        }
    }.map{LiftingMath.load(it,e).total}
    if(loads.all{abs(it-current)<.001} || loads.any{it<e.barKg || it>500})return null
    val reason=if(missed)"Matched completed work" else if(hard)"Hold after high effort" else "Best ${best.weightKg} kg × ${best.reps}"
    return HeavyTarget(slot.token,r.order,loads,r.low,id,reason)
}

fun Block.heavyReviews(id:String,history:List<WorkoutWithSets>,e:Equipment,from:String,protected:Set<String>):List<Adjustment> {
    if(status!="active" || adaptive=="Fixed")return emptyList()
    return plan.slots.filter{it.date>=from && link(it) !in protected}.flatMap{s->
        rows(s).mapNotNull{r->
            val t=heavyTarget(s,r,history,e)?.takeIf{it.evidence==id}?:return@mapNotNull null
            val m=plan.maxes.getValue(r.base)
            Adjustment(r.base,m.value,m.value,t.reason,from,listOf(id),listOf(s.date+" · "+t.label()),m.unit,t)
        }
    }
}
