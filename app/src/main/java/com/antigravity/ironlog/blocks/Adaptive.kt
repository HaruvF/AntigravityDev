package com.antigravity.ironlog.blocks

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.util.LiftingMath
import kotlinx.serialization.Serializable
import kotlin.math.*
import java.time.LocalDate

@Serializable data class Adjustment(
    val base:String,val before:Double,val after:Double,val reason:String,val date:String,
    val evidence:List<String> = emptyList(),val changes:List<String> = emptyList(),val unit:String="kg"
)
fun Block.isDeload(s:Slot):Boolean {
    val row=rows(s).first()
    return if(source.custom) listOf(row.role,row.session).any{it.contains("deload",true)}
        else row.stage>=when(source.mode){"powerbuilding","powerlifting"->5;else->6}
}
fun Block.phase(s:Slot):String {
    val row=rows(s).first()
    return when {
        isDeload(s)->"Deload"
        row.recovery->"Recovery"
        !source.custom && source.mode!="bodybuilding" && row.stage==4->"Peak"
        else->"Stage "+row.stage
    }
}
fun Block.position(s:Slot):String {
    val stage=rows(s).first().stage
    val label=if(source.mode=="powerlifting")"Week" else "Cycle"
    return "$label $stage of "+source.rows.maxOf{it.stage}+" · "+phase(s)+" · Day "+(plan.slots.indexOf(s)+1)+" of "+plan.slots.size
}

private data class Signal(val key:String,val change:Double,val link:String,val estimate:Double,val tags:Int,val reps:String)
private fun Block.signal(s:Slot,r:Rx,w:WorkoutWithSets,m:Max,e:Equipment):Signal? {
    val pct=r.percent?:return null
    if(listOf(r.session,r.role).any{it.contains("taper",true) || it.contains("deload",true)})return null
    val kg=s.weights[r.order]?:return null
    val reserve=r.rir.bounds()
    if(kg<=0 || pct !in 40.0..95.0 || reserve.isEmpty() || r.low!=r.high || r.low>12)return null
    if(w.completedSets.any{it.exerciseName==r.key && it.missedTarget && it.targetInfo()?.order!=r.order})return null
    val rows=w.sets.filter{!it.isWarmup && it.targetInfo()?.order==r.order}
    if(rows.size!=r.sets || rows.any{a->
        val t=a.targetInfo()
        !a.isCompleted || a.originalExercise!=null || a.exerciseName!=r.key || a.tags and LiftingMath.COMPARISON!=r.tags ||
        t==null || t.plannedKg!=kg || t.plannedReps!=r.low || t.reference!=null && t.reference!=m.value ||
        Regex("partial|short rom|reduced rom|half rep|half squat",RegexOption.IGNORE_CASE).containsMatchIn(a.notes)
    })return null
    val key=listOf(r.key,r.role,r.tags,r.reps,r.sets).joinToString("|")
    val estimate=rows.map{LiftingMath.estimate(it,e.formula)}.average()
    fun result(delta:Double)=Signal(key,delta,link(s),estimate,r.tags,r.reps)
    if(rows.any{it.reps<r.low || it.weightKg<kg || it.missedTarget})return result(-1.0)
    if(rows.any{it.rpe==null || it.rpe !in 5.0..10.0 || it.weightKg>kg*1.15 || it.reps>r.high+2})return null
    if(rows.any{10-it.rpe!!<reserve.first() || it.tags and 32!=0})
        return result(if(rows.all{it.weightKg<=kg && it.reps<=r.high && 10-it.rpe!!<=reserve.first()-1})-1.0 else 0.0)
    val gains=rows.map{a->
        val target=LiftingMath.estimate(a.copy(weightKg=kg,reps=r.low,rpe=10-reserve.first()),e.formula)
        when {
            a.reps==r.low && a.weightKg>kg -> a.weightKg*m.factor*100/pct-m.value
            (a.reps>r.high || 10-a.rpe!!>=reserve.last()+1) && target>0 ->
                if(LiftingMath.estimate(a,e.formula)>target)m.step*2 else 0.0
            else->0.0
        }
    }
    return result(gains.min())
}

// Compare one segment per distinct session. A miss on another role interrupts a run.
fun Block.evaluate(history:List<WorkoutWithSets>,e:Equipment,from:String,protected:Set<String> = emptySet()):List<Adjustment>{
    if(status!="active" || adaptive=="Fixed")return emptyList()
    val byLink=plan.slots.associateBy{link(it)}
    val sessions=history.filter{it.workout.finishedAtEpochMs!=null && it.workout.exchangeId in byLink}
        .sortedByDescending{it.workout.startedAtEpochMs}.distinctBy{it.workout.exchangeId}
    val done=sessions.mapNotNull{it.workout.exchangeId}.toSet()+protected
    return plan.maxes.mapNotNull{(base,m)->
        if(base in lockedLifts)return@mapNotNull null
        val used=adjustments.filter{it.base==base}.flatMap{it.evidence}.toSet()
        val observations=mutableListOf<Signal>()
        for(w in sessions){
            val s=byLink.getValue(w.workout.exchangeId!!)
            val row=rows(s).firstOrNull{it.base==base && it.key==lifts[base]}?:continue
            if(link(s) in used || row.stage>=4 || isDeload(s) || s.locked)break
            if(observations.isNotEmpty() && (row.tags!=observations.first().tags || row.reps!=observations.first().reps)){
                if(w.completedSets.any{it.exerciseName==row.key && it.missedTarget})break
                continue
            }
            val point=signal(s,row,w,m,e)?:break
            if(observations.isNotEmpty() && observations.first().change*point.change<0)break
            if(observations.isEmpty() || point.key==observations.first().key)observations.add(point)
            if(observations.size==2)break
        }
        if(observations.size<2)return@mapNotNull null
        val (recent,prior)=observations
        val up=recent.change>0 && prior.change>0 && recent.estimate>=prior.estimate*.98
        if(!up && !(recent.change<0 && prior.change<0))return@mapNotNull null
        val next=plan.slots.firstOrNull{it.date>=from && link(it) !in done && rows(it).any{r->r.base==base}}?:return@mapNotNull null
        if(rows(next).first().stage>=4 || isDeload(next) || rows(next).any{it.session.contains("taper",true)})return@mapNotNull null
        val limit=if(base=="bench")2.5 else 5.0
        val smoothed=if(up)(recent.change+prior.change)/4 else m.step
        val step=m.step/m.factor
        if(step>limit+.001 || smoothed<m.step*.5)return@mapNotNull null
        val n=min(floor(limit/step+.0001).toInt(),(smoothed/m.step).roundToInt().coerceAtLeast(1))
        val value=(n downTo 1).map{m.value+it*m.step*(if(up)1 else -1)}.firstOrNull{
            it in 1.0..2000.0 && abs(LiftingMath.load(it/m.factor,e).total-it/m.factor)<.001
        }?:return@mapNotNull null
        val proposed=modify(plan.maxes+(base to m.copy(value=value)),from,done,e)
        val changes=plan.slots.zip(proposed.plan.slots).flatMap{(a,b)->
            rows(a).filter{it.base==base && a.weights[it.order]!=b.weights[it.order]}.map{
                val kg=b.weights.getValue(it.order)
                if(kg<=0)return@mapNotNull null
                a.date+" · "+it.role+" · "+a.weights[it.order]+" → "+kg+" kg"
            }
        }
        if(changes.isEmpty())return@mapNotNull null
        Adjustment(base,m.value,value,if(up)"Two comparable sessions ahead of target" else "Repeated misses or high effort · consider recovery",from,observations.map{it.link},changes,m.unit)
    }
}

fun Block.applyAdjustment(a:Adjustment,done:Set<String>,e:Equipment):Block {
    val m=plan.maxes.getValue(a.base)
    require(m.value==a.before && a.base !in lockedLifts && adaptive!="Fixed")
    return modify(plan.maxes+(a.base to m.copy(value=a.after)),a.date,done,e).copy(adjustments=adjustments+a)
}
fun Block.moveOne(s:Slot,date:LocalDate,done:Set<String>):Block {
    val other=day(date)
    require(s in plan.slots && !s.locked && link(s) !in done && !rows(s).first().recovery)
    require(other==null || !other.locked && rows(other).first().recovery && link(other) !in done){"Choose a free date or unlocked recovery day"}
    return revise(plan.copy(slots=plan.slots.map{
        when(it){s->it.copy(date=date.toString());other->it.copy(date=s.date);else->it}
    }.sortedBy{it.date})).checked()
}

data class Review(val block:Block,val change:Adjustment,val applied:Boolean)

fun Block.review(finished:String,history:List<WorkoutWithSets>,e:Equipment,today:String,protected:Set<String>):List<Review> {
    val slot=plan.slots.find{link(it)==finished}?:return emptyList()
    if(finished in reviewed || isDeload(slot) || rows(slot).first().stage>=4)return emptyList()
    val start=maxOf(today,LocalDate.parse(slot.date).plusDays(1).toString())
    val proposals=evaluate(history,e,start,protected).filter{it.evidence.first()==finished}
    val updated=proposals.fold(copy(reviewed=reviewed+finished)){b,a->
        if(adaptive=="Automatic" && a.after>a.before)b.applyAdjustment(a,protected,e) else b
    }
    return proposals.map{Review(updated,it,it in updated.adjustments)}
}

fun Block.revert(a:Adjustment,from:String,done:Set<String>,e:Equipment):Block {
    val m=plan.maxes.getValue(a.base)
    require(m.value==a.after && m.unit==a.unit)
    val revised=modify(plan.maxes+(a.base to m.copy(value=a.before)),from,done,e)
    return revised.copy(adjustments=adjustments+Adjustment(a.base,a.after,a.before,"Undo · "+a.reason,from,unit=m.unit))
}
