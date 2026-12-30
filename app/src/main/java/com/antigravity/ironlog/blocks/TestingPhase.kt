package com.antigravity.ironlog.blocks

import androidx.room.withTransaction
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.util.LiftingMath
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import kotlin.math.abs

// The source sheet stays immutable. A slot carries its own versioned replacement rows
// so protected days and pre-upgrade revisions still resolve against their original sheet.
private const val TEST_VERSION=2
fun Program.strengthProgram()=!custom && inputs.isEmpty() && step==null &&
    ((mode=="powerbuilding" && days==40) || (mode=="powerlifting" && days==35)) &&
    lifts.keys.all{base->rows.any{it.base==base && it.key==lifts[base]}}

val goalSteps=mapOf("squat" to 5.0,"bench" to 2.5,"deadlift" to 10.0)
val Rx.easy get()=role=="Light accessory"
fun Rx.planned(m:Max,e:Equipment,goals:Map<String,Double>):Double {
    if(role!="Attempt 2 · goal")return m.weight(percent!!,e)
    val goal=goals[base]?:((m.value/m.factor)+goalSteps.getValue(base))
    return m.copy(value=goal*m.factor).weight(100.0,e)
}

private fun Block.finishRows(slot:Slot):List<Rx>{
    val n=slot.day
    val power=source.mode=="powerlifting"
    val tests=if(power)mapOf(31 to "squat",33 to "bench",35 to "deadlift")
        else mapOf(37 to "squat",38 to "bench",39 to "deadlift")
    val test=tests[n]
    val stage=if(!power && n<=32)4 else 5
    val title=if(test!=null)test.replaceFirstChar{it.uppercase()}+" · 1RM test"
        else if(power)if(n==29)"Squat · Taper" else "Bench · Taper"
        else when(n){
            29->"Legs B · Peak";30->"Push B · Peak";31->"Pull B · Peak"
            33->"Squat · Taper";34->"Bench · Taper";35->"Pull + bench · Taper"
            else->"Recovery"
        }
    fun work(base:String,sets:Int,reps:Int,pct:Double,order:String="1",role:String="Technique")=
        Rx(n,stage,title,order,lifts.getValue(base),role,sets,reps.toString(),base,pct,
            if(pct>=80)"2+" else "4+",if(pct>=80)"4 min" else "2–3 min",
            cue=if(pct>=80)"Cap at RPE 8" else "Easy technique",key=lifts.getValue(base))
    val main=when{
        test!=null->listOf(work(test,1,1,92.5,"test1","Attempt 1").copy(rir="",rest="4–6 min",cue="Rate the opener before deciding"),
            work(test,1,1,100.0,"test2","Attempt 2 · goal").copy(rir="",rest="4–6 min",cue="Optional · skip after a miss or grind"))
        power && n==29->listOf(work("squat",2,3,60.0))
        power && n==30->listOf(work("bench",1,1,90.0),work("deadlift",2,2,60.0,"2"))
        power->emptyList()
        n==29->listOf(work("squat",2,3,80.0))
        n==30->listOf(work("bench",3,3,82.5))
        n==31->listOf(work("deadlift",1,1,90.0))
        n==33->listOf(work("squat",1,1,90.0),work("squat",2,2,65.0,"1B","Backoff"))
        n==34->listOf(work("bench",2,2,82.5))
        n==35->listOf(work("deadlift",2,2,60.0),work("bench",1,1,90.0,"2"))
        else->emptyList()
    }
    if(main.isEmpty())return listOf(Rx(n,stage,"Recovery","1","Optional mobility","rest",0,""))
    val accessoryDay=if(test!=null){
        if(power)mapOf("squat" to 22,"bench" to 25,"deadlift" to 23).getValue(test)
        else mapOf("squat" to 29,"bench" to 30,"deadlift" to 31).getValue(test)
    }else n
    val extras=source.rows.filter{it.day==accessoryDay && it.percent==null && !it.recovery && it.key.isNotBlank() &&
        !Regex("hyperextension|back extension|deadlift",RegexOption.IGNORE_CASE).containsMatchIn(it.exercise) &&
        !(power && test=="bench" && it.exercise.contains("leg",true))}
    return main+extras.mapIndexed{i,r->
        val light=test!=null || stage==5
        r.copy(day=n,stage=stage,session=title,order="acc$i",sets=if(light)1 else
            kotlin.math.round(r.sets*(if(n==31).5 else .7)).toInt().coerceAtLeast(1),
            role=if(light)"Light accessory" else r.role,rir=if(light)"4+" else "3+",
            cue=if(light)"Optional · about half your usual load" else "Leave reps in reserve")
    }
}

fun Block.upgradeFinish(today:String,protected:Set<String>,e:Equipment,existing:Boolean=true):Block{
    if(finishVersion>=TEST_VERSION || !source.strengthProgram() || status !in listOf("active","paused"))return this
    val first=29
    val revised=plan.slots.map{s->
        if(s.day<first || s.locked || s.date<today || link(s) in protected || s.swaps.isNotEmpty() || rows(s).any{it.stage !in 4..5})return@map s
        val replacement=finishRows(s)
        if(replacement.any{it.base in lockedLifts} || rows(s).any{it.base in lockedLifts})return@map s
        val weights=replacement.filter{it.percent!=null}.associate{it.order to it.planned(plan.maxes.getValue(it.base),e,plan.goals)}
        val original=replacement.filter{it.percent!=null}.associate{it.order to it.planned(initial.getValue(it.base),e,plan.goals)}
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
    if(original.rows.filter{it.day>=29}!=b.source.rows.filter{it.day>=29})return@withTransaction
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
    val goal=t.text.startsWith("Attempt 2 · goal")
    val cap=last.weightKg*(if(goal && effort<=7.0)1.125 else if(effort<=8.0)1.075 else 1.04)
    val estimate=LiftingMath.estimate(last,e.formula)
    val ceiling=minOf(cap,estimate)
    val next=(1..100).asSequence().map{last.weightKg+it*step}.takeWhile{it<=ceiling+.001}
        .filter{abs(LiftingMath.load(it,e).total-it)<.001}.lastOrNull()
        ?:return AttemptAdvice(null,"No higher load supported · stop or repeat")
    val target=if(t.order=="test2" && pending.weightKg>last.weightKg )minOf(pending.weightKg,next) else next
    return AttemptAdvice(target,if(goal && target<pending.weightKg)"Lower goal instead" else if(target>(t.startKg?:Double.MAX_VALUE))"Above starting max" else "Optional single")
}

// Only a rated, successful final single may open another attempt. The database
// transaction rechecks this decision so a double tap cannot insert two rows.
fun extraAttempt(sets:List<ExerciseSetEntity>,e:Equipment):Pair<ExerciseSetEntity,Double>?{
    val attempts=sets.filter{it.blockTarget!=null && it.targetInfo()?.test==true}.sortedBy{it.setNumber}
    if(attempts.size !in 2..4 || attempts.any{!it.isCompleted || it.reps!=1 || it.missedTarget ||
        it.weightKg<=0 || it.tags and (LiftingMath.COMPARISON or LiftingMath.FAILURE)!=LiftingMath.TOP ||
        it.originalExercise!=null || it.targetInfo()?.variation!=it.exerciseName || (it.rpe?:0.0)>=9.5})return null
    val last=attempts.last()
    if(sets.any{it.exerciseName==last.exerciseName && it.setNumber>last.setNumber})return null
    val effort=last.rpe?.takeIf{it in 5.0..9.0}?:return null
    val ceiling=minOf(last.weightKg*(if(effort<=8)1.075 else 1.04),LiftingMath.estimate(last,e.formula))
    val step=last.targetInfo()?.stepKg?.takeIf{it>0}?:e.incrementKg
    val preferred=if(effort<=8)goalSteps[lifts.entries.find{it.value==last.exerciseName}?.key]?:step else step
    val target=(1..100).asSequence().map{last.weightKg+step*it}.takeWhile{it<=ceiling+.001}
        .filter{abs(LiftingMath.load(it,e).total-it)<.001}.minByOrNull{abs(it-last.weightKg-preferred)}?:return null
    return last to target
}

fun Block.recoveryDays(days:Int):Block {
    require(days in 4..7 && plan.slots.none{it.day==0 && it.date>plan.slots.last{slot->slot.day!=0}.date})
    val end=LocalDate.parse(plan.slots.last().date)
    return revise(plan.copy(slots=plan.slots+(1..days).map{Slot(end.plusDays(it.toLong()).toString(),0)})).checked()
}

// A rated peak single can move the goal by one loadable step. Keep technical
// touches and the training reference untouched, including after a hard single.
fun Block.adaptTest(w:WorkoutWithSets,today:String,protected:Set<String>,e:Equipment):Block{
    if(adaptive!="Automatic" || status!="active" || w.workout.finishedAtEpochMs==null)return this
    val current=plan.slots.find{link(it)==w.workout.exchangeId}?:return this
    if(current.locked || current.finish.isEmpty() || current.finish.any{it.order=="test1"})return this
    val targets=mutableMapOf<String,Double>()
    for(r in rows(current).filter{it.reps=="1" && (it.percent?:0.0)>=85 && it.key==lifts[it.base]}){
        if(r.base in lockedLifts || r.base in plan.goals || r.order in current.swaps)continue
        val single=w.completedSets.singleOrNull{it.targetInfo()?.order==r.order && it.exerciseName==r.key && it.originalExercise==null}?:continue
        val effort=single.rpe?:continue
        if(effort !in 5.0..10.0 || single.tags and LiftingMath.COMPARISON!=r.tags || single.reps!=1 || single.weightKg<=0)continue
        val m=plan.maxes.getValue(r.base)
        val ref=m.value/m.factor
        val step=m.step/m.factor
        val goal=ref+goalSteps.getValue(r.base)
        val next=when{
            effort>=9 || single.tags and LiftingMath.FAILURE!=0->ref
            effort<=7.5 && single.weightKg>=current.weights.getValue(r.order) && LiftingMath.estimate(single,e.formula)>=goal+step->goal+step
            else->continue
        }
        targets[r.base]=LiftingMath.load(next,e).total
    }
    if(targets.isEmpty())return this
    return revise(plan.copy(slots=plan.slots.map{s->
        val target=targets[s.finish.firstOrNull()?.base]
        if(target==null || s.date<=current.date || s.date<today || s.locked || link(s) in protected || s.finish.firstOrNull()?.order!="test1")s
        else s.copy(weights=s.weights+("test2" to target))
    }))
}
