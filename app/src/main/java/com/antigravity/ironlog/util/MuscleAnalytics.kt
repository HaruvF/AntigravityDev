package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.*
import java.time.*
import java.time.temporal.ChronoUnit

data class TrainingWindow(val start:LocalDate,val end:LocalDate,val factor:Double=1.0){
    val days=ChronoUnit.DAYS.between(start,end)
    init { require(days>0) }
    fun previous()=TrainingWindow(start.minusDays(days),start,factor)
    companion object {
        fun select(key:String,today:LocalDate,week:LocalDate?=null,rotation:TrainingWindow?=null):TrainingWindow? {
            val monday=week ?: today.minusDays(today.dayOfWeek.value-1L)
            return when(key){
                "WEEK" -> TrainingWindow(monday,monday.plusDays(7))
                "28D AVG" -> TrainingWindow(today.minusDays(27),today.plusDays(1),.25)
                "ROTATION" -> rotation
                else -> TrainingWindow(today.minusDays(6),today.plusDays(1))
            }
        }
    }
}

data class Credit(val session:WorkoutEntity,val date:LocalDate,val set:ExerciseSetEntity,val weight:Double) {
    val working get()=!set.isWarmup && (set.reps>0 || set.durationSeconds>0)
}
class MuscleTotals(val rows:List<Credit>,val factor:Double) {
    val work=rows.filter { it.working }
    val sessions=work.map { it.session }.distinctBy { it.id }.sortedBy { it.startedAtEpochMs }
    val days=work.map { it.date }.distinct().size
    val direct=work.count { it.weight>=.85 }
    val indirect=work.filter { it.weight<.85 }
    val total=work.sumOf { it.weight }*factor
    val failures=work.count { it.set.tags and LiftingMath.FAILURE!=0 }
    val rpe=work.mapNotNull { it.set.rpe?.takeIf { v -> v in 1.0..10.0 } }.average()
    fun value(mode:String)=when(mode){
        "Direct" -> direct*factor
        "Frequency" -> sessions.size*factor
        else -> total
    }
}

fun muscleTotals(history:List<WorkoutWithSets>,catalog:List<ExerciseCatalogEntity>,window:TrainingWindow?,
                 zone:ZoneId=ZoneId.systemDefault(),now:Long=System.currentTimeMillis()):Map<BodyHeatmapRegion,MuscleTotals> {
    window ?: return emptyMap()
    val names=catalog.associateBy { it.name.lowercase() }
    val result=mutableMapOf<BodyHeatmapRegion,MutableList<Credit>>()
    val cache=mutableMapOf<Pair<String,String>,Map<BodyHeatmapRegion,Double>>()
    for((session,sets) in history){
        if((session.finishedAtEpochMs ?: continue)>now) continue
        val date=Instant.ofEpochMilli(session.startedAtEpochMs).atZone(zone).toLocalDate()
        if(date<window.start || date>=window.end) continue
        for(set in sets) if(set.isCompleted){
            val weights=cache.getOrPut(set.exerciseName to set.muscleGroup) {
                BodyHeatmapRegion.classifyWeighted(set.exerciseName,names[set.exerciseName.lowercase()]?.primaryMuscle.orEmpty(),
                    MuscleGroup.fromNameOrDefault(set.muscleGroup)).groupBy({it.first},{it.second}).mapValues { it.value.max() }
            }
            for((region,weight) in weights) result.getOrPut(region){mutableListOf()}.add(Credit(session,date,set,weight))
        }
    }
    return result.mapValues { MuscleTotals(it.value,window.factor) }
}
