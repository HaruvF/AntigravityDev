package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.*
import java.time.*

fun List<Double>.median():Double? {
    if(isEmpty())return null
    val s=sorted()
    return (s[(size-1)/2]+s[size/2])/2
}
data class PeriodStats(val metrics:Map<String,Double>,val daysWeighed:Int,val records:Map<String,String>,val prior:Map<String,Double>)
fun periodStats(range:TrainingWindow,history:List<WorkoutWithSets>,catalog:List<ExerciseCatalogEntity>,
                excluded:Set<Long>,equipment:Equipment,weights:List<Pair<Long,Double>>,now:Long=System.currentTimeMillis(),
                zone:ZoneId=ZoneId.systemDefault()):PeriodStats {
    fun date(ms:Long)=Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    fun inside(ms:Long)=ms<=now && date(ms)>=range.start && date(ms)<range.end
    val sessions=history.filter { inside(it.workout.startedAtEpochMs) && (it.workout.finishedAtEpochMs ?: Long.MAX_VALUE)<=now }.sortedBy { it.workout.startedAtEpochMs }
    val logs=weights.filter { inside(it.first)&&it.second.isFinite()&&it.second>0 }.groupBy { date(it.first) }.values.mapNotNull { rows->rows.map { it.second }.median() }
    val body=logs.median()
    val m=linkedMapOf<String,Double>()
    val records=mutableMapOf<String,String>()
    val sets=sessions.flatMap { it.completedSets }.filter { it.id !in excluded && it.reps>0 }
    if(body!=null)m["Body weight"]=body
    if(sessions.isNotEmpty()){
        m["Sessions / week"]=sessions.size*range.factor
        sets.mapNotNull { it.rpe?.takeIf { v->v in 1.0..10.0 } }.average().takeIf { it.isFinite() }?.let {m["Mean RPE"]=it}
        if(sets.isNotEmpty())m["Failure %"]=100.0*sets.count { it.tags and LiftingMath.FAILURE!=0 }/sets.size
    }
    val best=linkedMapOf<String,Double>()
    val achieved=mutableMapOf<String,Long>()
    val prior=mutableMapOf<String,Double>()
    val orderedWeights=weights.filter { it.second.isFinite() && it.second>0 && it.first<=now }.sortedBy { it.first }
    for(w in history){
        if(date(w.workout.startedAtEpochMs)>=range.start || w.workout.finishedAtEpochMs==null)continue
        for(set in w.completedSets){
            if(set.id in excluded || !LiftingMath.eligible(set) || set.tags and LiftingMath.VARIATIONS!=0)continue
            val name=set.exerciseName
            fun earlier(k:String,v:Double){if(v>(prior[k] ?: 0.0))prior[k]=v}
            earlier("$name · best",set.weightKg)
            earlier("$name · e1RM",LiftingMath.estimate(set,equipment.formula))
            if(set.reps<=12)earlier("$name · ${set.reps}RM",set.weightKg)
        }
    }
    for(w in sessions)for(set in w.completedSets){
        if(set.id in excluded || !LiftingMath.eligible(set) || set.tags and LiftingMath.VARIATIONS!=0) continue
        val name=set.exerciseName
        fun improve(label:String,value:Double){
            if(value>0 && value>(best[label] ?: 0.0)){
                val d=date(w.workout.startedAtEpochMs)
                records[label]="$d · ${java.time.temporal.ChronoUnit.DAYS.between(d,date(now))}d ago"
                val start=w.workout.startedAtEpochMs
                achieved[label]=set.completedAtEpochMs?.takeIf { it in start..(w.workout.finishedAtEpochMs ?: start) } ?: start
                best[label]=value
            }
        }
        improve("$name · best",set.weightKg)
        improve("$name · e1RM",LiftingMath.estimate(set,equipment.formula))
        if(set.reps<=12) improve("$name · ${set.reps}RM",set.weightKg)
    }
    val lifts=best.filterKeys { it.endsWith(" · e1RM") }.mapNotNull { (key,v)->
        StrengthAnalytics.competitionLift(key.substringBeforeLast(" · "))?.let { it to (key to v) }
    }.groupBy({it.first},{it.second})
    if(lifts.size==3 && lifts.values.all { it.size==1 }){
        val label=lifts.toSortedMap().values.joinToString(" + "){it.single().first.substringBeforeLast(" · ")}
        val total=lifts.values.sumOf { it.single().second }
        m["Estimated total · $label"]=total
        val weighIns=lifts.values.mapNotNull { rows->
            orderedWeights.lastOrNull { it.first<=achieved.getValue(rows.single().first) }?.second
        }
        if(weighIns.size==3){
            val scoreWeight=weighIns.average()
            m["DOTS est · $label"]=StrengthAnalytics.dots(total,scoreWeight,equipment.female)
            m["IPF GL est · $label"]=StrengthAnalytics.gl(total,scoreWeight,equipment.female,equipment.equipped)
        }
    }
    for((k,v) in best.toSortedMap()){
        m[k]=v
        if(body!=null && k.endsWith(" · best"))m[k.removeSuffix("best")+"relative"]=v/body
    }
    muscleTotals(sessions,catalog,range,zone,now).forEach { (region,t)->if(t.total>0)m[region.displayName+" eq / week"]=t.total }
    return PeriodStats(m,logs.size,records,prior)
}
