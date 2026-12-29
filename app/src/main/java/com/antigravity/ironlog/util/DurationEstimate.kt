package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.*
import kotlin.math.*

/** Compare actual elapsed minutes, including transitions. Adjust small set-count
 * changes only using measured within-exercise gaps, never a universal rest time. */
fun durationEstimate(plan:WorkoutTemplateWithExercises,history:List<WorkoutWithSets>):String? {
    val exercises=plan.exercises.map { it.exerciseName }.sorted()
    val sets=plan.exercises.flatMap { TemplateDefaultsHelper.decodeSetPlans(it.setPlanSpec,it.defaultSets,it.defaultReps,it.defaultWeightKg) }
    val work=sets.count { !it.isWarmup }
    val warm=sets.size-work
    return durationEstimate(exercises,work,warm,history.filter{it.workout.sourceTemplateId==plan.template.id})
}

fun durationEstimate(exercises:List<String>,work:Int,warm:Int,history:List<WorkoutWithSets>):String? {
    if(work==0)return null
    val minutes=history.asSequence().sortedByDescending { it.workout.startedAtEpochMs }.mapNotNull { w->
        val start=w.workout.startedAtEpochMs
        val end=w.workout.finishedAtEpochMs ?: return@mapNotNull null
        val elapsed=(end-start-(w.workout.excludedMs ?: 0L))/60000.0
        if(elapsed !in 5.0..300.0 || end>System.currentTimeMillis())return@mapNotNull null
        val done=w.sets.filter { it.isCompleted && (it.reps>0 || it.durationSeconds>0) }
        if(done.map { it.exerciseName }.distinct().sorted()!=exercises)return@mapNotNull null
        val diff=work-done.count { !it.isWarmup }
        val ramp=warm-done.count { it.isWarmup }
        if(abs(diff)>work*.25 || abs(ramp)>maxOf(3,warm))return@mapNotNull null
        val timed=done.filter { (it.completedAtEpochMs ?: Long.MIN_VALUE) in start..end }.sortedBy { it.completedAtEpochMs }
        val gaps=timed.zipWithNext().map { (a,b)->Triple((b.completedAtEpochMs!!-a.completedAtEpochMs!!)/60000.0,a.exerciseName==b.exerciseName,b.isWarmup) }
        if(gaps.any { it.first>if(it.second)15 else 25 } || timed.lastOrNull()?.completedAtEpochMs?.let { end-it>1200000 }==true)return@mapNotNull null
        fun gap(flag:Boolean)=gaps.filter { it.second&&it.third==flag&&it.first>0 }.map { it.first }.median() ?: 0.0
        elapsed+(diff*gap(false)+ramp*gap(true)).coerceIn(-elapsed*.2,elapsed*.2)
    }.take(12).toList()
    val center=minutes.median() ?: return null
    val mad=minutes.map { abs(it-center) }.median()!!
    val clean=minutes.filter { abs(it-center)<=maxOf(10.0,3*mad) }.sorted()
    if(clean.size<3)return null
    val low=floor(clean[clean.size/5]/5).toInt()*5
    val high=ceil(clean[clean.lastIndex-clean.size/5]/5).toInt()*5
    return if(low==high)"≈ $low min" else "≈ $low–$high min"
}
