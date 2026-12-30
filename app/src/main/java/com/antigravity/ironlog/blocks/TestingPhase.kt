package com.antigravity.ironlog.blocks

import androidx.room.withTransaction
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.util.LiftingMath
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import kotlin.math.abs

// The source sheet stays immutable. A slot carries its own versioned replacement rows
// so protected days and pre-upgrade revisions still resolve against their original sheet.
private const val TEST_VERSION=1
fun Program.strengthProgram()=!custom && inputs.isEmpty() && step==null &&
    ((mode=="powerbuilding" && days==40) || (mode=="powerlifting" && days==35)) &&
    lifts.keys.all{base->rows.any{it.base==base && it.key==lifts[base]}}

private fun Block.finishRows(slot:Slot):List<Rx>{
    val n=slot.day
    val power=source.mode=="powerlifting"
    val tests=if(power)mapOf(31 to "squat",33 to "bench",35 to "deadlift")
        else mapOf(37 to "squat",38 to "bench",39 to "deadlift")
    val test=tests[n]
    val taper=if(power)mapOf(29 to "squat",30 to "bench")
        else mapOf(33 to "squat",34 to "bench",35 to "deadlift")
    val base=test?:taper[n]?:return listOf(Rx(n,5,"Recovery","1","Optional mobility","rest",0,""))
    val lift=lifts.getValue(base)
    val title=base.replaceFirstChar{it.uppercase()}
    if(test==null)return listOf(Rx(n,5,"$title · Taper","1",lift,"Technique",2,"3",base,60.0,"4+","2–3 min",key=lift))
    return listOf(90.0,97.5,100.0).mapIndexed{i,pct->
        Rx(n,5,"$title · 1RM test","test${i+1}",lift,"Attempt ${i+1}",1,"1",base,pct,
            rest="4–6 min",cue=if(i==0)"Rate your opener to guide the next attempt" else "Optional · skip after a miss or grind",key=lift)
    }
}

fun Block.upgradeFinish(today:String,protected:Set<String>,e:Equipment,existing:Boolean=true):Block{
    if(finishVersion>=TEST_VERSION || !source.strengthProgram() || status !in listOf("active","paused"))return this
    val first=if(source.mode=="powerbuilding")33 else 29
    val revised=plan.slots.map{s->
        if(s.day<first || s.locked || s.date<today || link(s) in protected || rows(s).any{it.stage!=5})return@map s
        val replacement=finishRows(s)
        if(replacement.any{it.base in lockedLifts} || rows(s).any{it.base in lockedLifts})return@map s
        val weights=replacement.filter{it.percent!=null}.associate{it.order to plan.maxes.getValue(it.base).weight(it.percent!!,e)}
        val original=replacement.filter{it.percent!=null}.associate{it.order to initial.getValue(it.base).weight(it.percent!!,e)}
        s.copy(finish=replacement,weights=weights,original=original)
    }
    val next=plan.copy(slots=revised)
    return (if(existing)revise(next) else copy(plan=next)).copy(finishVersion=TEST_VERSION)
}

suspend fun IronLogDatabase.upgradeStrengthBlock(id:String,today:LocalDate,files:BlockFiles)=withTransaction{
    val dao=workoutDao()
    val b=dao.block(id)?.decode()?:return@withTransaction
    if(b.finishVersion>=TEST_VERSION || !b.source.strengthProgram())return@withTransaction
    val original=files.programs.getValue(b.source.mode).mapped(files.names,emptyList())
    // Edited or substituted final weeks belong to the user.
    if(original.rows.filter{it.stage==5}!=b.source.rows.filter{it.stage==5})return@withTransaction
    val protected=dao.linkedDays().toSet()+b.protectedLinks(dao.manualDates())
    val next=b.upgradeFinish(today.toString(),protected,dao.equipment().first()?:Equipment())
    if(next!=b)savePlan(b,next)
}

fun Block.tested(history:List<WorkoutWithSets>):Map<String,Double>{
    val sessions=plan.slots.filter{it.finish.any{r->r.order=="test1"}}.associate{link(it) to it.finish.first().base}
    return history.mapNotNull{w->
        if(w.workout.finishedAtEpochMs==null)return@mapNotNull null
        val base=sessions[w.workout.exchangeId]?:return@mapNotNull null
        val best=w.completedSets.filter{it.exerciseName==lifts[base] && it.originalExercise==null && it.reps==1 &&
            it.tags and LiftingMath.COMPARISON==2 && !it.missedTarget && it.weightKg>0 && it.targetInfo()?.test==true}
            .maxOfOrNull{it.weightKg}?:return@mapNotNull null
        base to best
    }.groupBy({it.first},{it.second}).mapValues{it.value.max()}
}

// Test-day adjustments are opt-in. Never edit a completed or manually changed attempt.
data class AttemptAdvice(val load:Double?,val message:String)
fun attemptAdvice(rows:List<ExerciseSetEntity>,pending:ExerciseSetEntity,e:Equipment):AttemptAdvice?{
    val t=pending.targetInfo()?:return null
    if(pending.exerciseName!=t.variation || pending.originalExercise!=null || t.order !in listOf("test2","test3") || !t.test || pending.isCompleted)return null
    val prior=rows.filter{it.setNumber<pending.setNumber && it.targetInfo()?.test==true && !it.isWarmup}
    val last=prior.maxByOrNull{it.setNumber}?:return null
    if(prior.size!=t.order.last().digitToInt()-1 || prior.any{!it.isCompleted || it.exerciseName!=t.variation || it.originalExercise!=null || it.tags and LiftingMath.COMPARISON!=2})return null
    if(prior.any{it.weightKg<=0 || it.reps!=1 || it.missedTarget || it.tags and 32!=0 || (it.rpe?:0.0)>=9.5})
        return AttemptAdvice(null,"Stop here · skip remaining attempts")
    val effort=last.rpe?.takeIf{it in 5.0..10.0}?:return AttemptAdvice(null,"Rate your last single for an optional target")
    if(pending.weightKg!=t.plannedKg || pending.reps!=1 || pending.tags and LiftingMath.COMPARISON!=2)return null
    val step=t.stepKg?.takeIf{it>0}?:e.incrementKg
    val cap=last.weightKg*(if(effort<=8.0)1.075 else 1.04)
    val estimate=LiftingMath.estimate(last,e.formula)
    val ceiling=minOf(cap,estimate)
    val next=(1..100).asSequence().map{last.weightKg+it*step}.takeWhile{it<=ceiling+.001}
        .filter{abs(LiftingMath.load(it,e).total-it)<.001}.lastOrNull()
        ?:return AttemptAdvice(null,"No higher load supported · stop or repeat")
    val target=if(t.order=="test2" && pending.weightKg>last.weightKg)minOf(pending.weightKg,next) else next
    return AttemptAdvice(target,if(target>(t.startKg?:Double.MAX_VALUE))"Above starting max" else "Optional single")
}
