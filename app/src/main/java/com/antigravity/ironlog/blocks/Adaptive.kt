package com.antigravity.ironlog.blocks

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.util.LiftingMath
import kotlinx.serialization.Serializable
import kotlin.math.*
import java.time.LocalDate

@Serializable data class Adjustment(
    val base:String,val before:Double,val after:Double,val reason:String,val date:String,
    val evidence:List<String> = emptyList(),val changes:List<String> = emptyList(),val unit:String="kg",val heavy:HeavyTarget?=null
)
fun Block.isDeload(s:Slot):Boolean {
    if(s.finish.isNotEmpty())return false
    val row=rows(s).first()
    return if(source.custom) listOf(row.role,row.session).any{it.contains("deload",true)}
        else row.stage>=when(source.mode){"powerbuilding","powerlifting"->5;else->6}
}
fun Block.phase(s:Slot):String {
    val row=rows(s).first()
    return when {
        s.finish.isNotEmpty() && !row.recovery->if(row.order=="test1")"1RM test" else if(row.stage==4)"Peak" else "Taper"
        isDeload(s)->"Deload"
        row.recovery->"Recovery"
        !source.custom && source.mode!="bodybuilding" && row.stage==4->"Peak"
        else->"Stage "+row.stage
    }
}
fun Block.position(s:Slot):String {
    if(s.day==0)return "Recovery · "+s.date
    val stage=rows(s).first().stage
    val label=if(source.mode=="powerlifting")"Week" else "Cycle"
    return "$label $stage of "+source.rows.maxOf{it.stage}+" · "+phase(s)+" · Day "+(plan.slots.indexOf(s)+1)+" of "+plan.slots.size
}

private data class Signal(val key:String,val change:Double,val link:String,val tags:Int,val reps:String)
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
    fun result(delta:Double)=Signal(key,delta,link(s),r.tags,r.reps)
    if(rows.any{it.reps<r.low || it.weightKg<kg || it.missedTarget})return result(-1.0)
    if(rows.any{it.rpe?.let{effort->effort !in 5.0..10.0}==true || it.weightKg>kg*1.15 || it.reps>r.high+2})return null
    if(rows.any{it.rpe!=null && 10-it.rpe<reserve.first() || it.tags and 32!=0})
        return result(if(rows.all{it.weightKg<=kg && it.reps<=r.high && it.rpe!=null && 10-it.rpe<=reserve.first()-1})-1.0 else 0.0)
    // A heavier rated set can establish the new baseline even if earlier sets
    // followed the original target. Unrated sets cannot supply evidence.
    val rated=rows.filter{it.rpe!=null}
    val heavier=rated.filter{it.weightKg>kg && it.reps==r.low}.map{it.weightKg*m.factor*100/pct}.sorted()
    if(heavier.isNotEmpty()){
        val implied=heavier[(heavier.size-1)/2]
        return result((implied-m.value).coerceAtLeast(0.0))
    }
    val gains=rated.mapNotNull{a->
        if(a.reps==r.low && 10-a.rpe!!<reserve.last()+1)return@mapNotNull null
        val target=LiftingMath.estimate(a.copy(weightKg=kg,reps=r.low,rpe=10-reserve.first()),e.formula)
        if(target<=0)return@mapNotNull null
        val ratio=LiftingMath.estimate(a,e.formula)/target
        if(ratio<=1.0)null else minOf(m.value*(ratio-1),m.step)
    }
    return result(gains.maxOrNull()?:0.0)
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
        val used=adjustments.filter{it.base==base && it.heavy==null}.flatMap{it.evidence}.toSet()
        val observations=mutableListOf<Signal>()
        for(w in sessions){
            val s=byLink.getValue(w.workout.exchangeId!!)
            val segments=rows(s).filter{it.order !in s.swaps && it.base==base && it.key==lifts[base]}
            val row=segments.firstOrNull()?:continue
            if(link(s) in used || (row.stage>=4 && !(source.mode=="powerbuilding" && s.day in 25..28)) || isDeload(s) || s.locked)break
            if(observations.isNotEmpty() && (row.tags!=observations.first().tags || row.reps!=observations.first().reps)){
                if(w.completedSets.any{it.exerciseName==row.key && it.missedTarget})break
                continue
            }
            // Consider later prescribed work too. Do not let a good top set
            // override a missed or harder-than-planned backoff on the same lift.
            val signals=segments.mapNotNull{signal(s,it,w,m,e)}
            val point=signals.firstOrNull{it.change<0} ?: signals.filter{it.change>0}.minByOrNull{it.change}
                ?: signals.firstOrNull() ?: break
            if(point.change>0 && (signals.size!=segments.size || w.completedSets.any{a->
                val segment=segments.find{it.order==a.targetInfo()?.order}?:return@any false
                a.tags and LiftingMath.FAILURE!=0 || a.rpe?.let{10-it<(segment.rir.bounds().firstOrNull()?:0.0)}==true
            }))break
            if(observations.isNotEmpty() && observations.first().change*point.change<0)break
            if(observations.isEmpty() || point.key==observations.first().key)observations.add(point)
            if(point.change>0 || observations.size==2)break
        }
        val recent=observations.firstOrNull()?:return@mapNotNull null
        val up=recent.change>0
        if(!up && (observations.size<2 || observations.any{it.change>=0}))return@mapNotNull null
        val next=plan.slots.firstOrNull{it.date>=from && link(it) !in done && rows(it).any{r->r.base==base}}?:return@mapNotNull null
        if(isDeload(next) || next.finish.isNotEmpty() && rows(next).first().stage==5 || rows(next).any{it.session.contains("taper",true)})return@mapNotNull null
        // Keep the precise inferred reference. Only the individual bar loads get rounded.
        val value=if(up)m.value+recent.change else m.value-m.step
        if(value !in 1.0..2000.0)return@mapNotNull null
        val proposed=modify(plan.maxes+(base to m.copy(value=value)),from,done,e)
        val changes=plan.slots.zip(proposed.plan.slots).flatMap{(a,b)->
            rows(a).filter{it.base==base && a.weights[it.order]!=b.weights[it.order]}.map{
                val kg=b.weights.getValue(it.order)
                if(kg<=0 || abs(kg-LiftingMath.load(kg,e).total)>.001)return@mapNotNull null
                a.date+" · "+it.role+" · "+a.weights[it.order]+" → "+kg+" kg"
            }
        }
        if(changes.isEmpty())return@mapNotNull null
        Adjustment(base,m.value,value,if(value>m.value*1.075)"Above 7.5% · approval required" else if(up)"Ahead of target at comparable effort" else "Repeated misses or high effort · consider recovery",from,observations.map{it.link},changes,m.unit)
    }
}

fun Block.applyAdjustment(a:Adjustment,done:Set<String>,e:Equipment):Block {
    val m=plan.maxes.getValue(a.base)
    require((a.heavy!=null || m.value==a.before) && a.base !in lockedLifts && adaptive!="Fixed")
    if(a.heavy!=null){
        val s=plan.slots.single{it.token==a.heavy.token}
        require(!s.locked && link(s) !in done && s.date>=a.date)
        return copy(adjustments=adjustments+a)
    }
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
    if(finished in reviewed || isDeload(slot) || (rows(slot).first().stage>=4 && !(source.mode=="powerbuilding" && slot.day in 25..28)))return emptyList()
    val start=maxOf(today,LocalDate.parse(slot.date).plusDays(1).toString())
    val steps=heavyReviews(finished,history,e,start,protected)
    val proposals=steps+evaluate(history,e,start,protected).filter{it.evidence.first()==finished}
    val updated=proposals.fold(copy(reviewed=reviewed+finished)){b,a->
        if(adaptive=="Automatic" && (a.heavy!=null || a.after>a.before && a.after<=a.before*1.075+1e-8))b.applyAdjustment(a,protected,e) else b
    }
    return proposals.map{Review(updated,it,it in updated.adjustments)}
}

fun Block.revert(a:Adjustment,from:String,done:Set<String>,e:Equipment):Block {
    val m=plan.maxes.getValue(a.base)
    require(a.heavy!=null || m.value==a.after && m.unit==a.unit)
    if(a.heavy!=null)return applyAdjustment(a.copy(date=from,reason="Undo · "+a.reason,heavy=a.heavy.copy(accepted=false)),done,e)
    val revised=modify(plan.maxes+(a.base to m.copy(value=a.before)),from,done,e)
    return revised.copy(adjustments=adjustments+Adjustment(a.base,a.after,a.before,"Undo · "+a.reason,from,unit=m.unit))
}
