package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.*
import kotlin.math.*

object TrainingTools {
    const val GENERATED=128
    fun generated(s:ExerciseSetEntity)=s.isWarmup && !s.isCompleted && s.tags and GENERATED!=0
    val presets=linkedMapOf("Minimal" to "40x5,75x2","Standard" to "15x8,43x5,64x3,79x2,89x1","Extended" to "12x8,30x6,46x5,60x3,73x2,84x1,91x1")
    fun warmup(spec:String,target:Double,prefs:Equipment,bar:Boolean,existing:List<ExerciseSetEntity>):List<Pair<Double,Int>> {
        if(target !in .001..3000.0 || spec.length>150)return emptyList()
        val floor=existing.filter { it.isCompleted || it.isWarmup&&!generated(it) }.maxOfOrNull { it.weightKg } ?: 0.0
        return runCatching {
            spec.split(",").also {require(it.size<=12)}.map {
                val percent=it.substringBefore('x').trim().toDouble().also { n->require(n in 0.0..99.99) }
                val reps=it.substringAfter('x',"").trim().toInt().also { n->require(n in 1..20) }
                val raw=percent*target/100
                val kg=if(bar)LiftingMath.load(raw,prefs).total else floor(raw/prefs.incrementKg+.5)*prefs.incrementKg
                kg to reps
            }.sortedBy { it.first }.distinctBy { it.first }.filter { it.first>floor+.001 && it.first<target-.001 }
        }.getOrDefault(emptyList())
    }

    fun movement(name:String)=ExerciseTaxonomy.classify(ExerciseCatalogEntity(name=name,muscleGroup="")).movement
    fun preference(name:String,history:List<WorkoutWithSets>,session:WorkoutWithSets?):String{
        val movement=movement(name)
        if(movement.isNotEmpty() && session?.sets?.any { it.isCompleted && it.reps>0 && it.exerciseName!=name && movement(it.exerciseName)==movement }==true)return presets.getValue("Minimal")
        for(w in history.sortedByDescending { it.workout.startedAtEpochMs }){
            val same=w.sets.filter { it.exerciseName==name && it.isCompleted && it.reps>0 }
            val top=same.firstOrNull { !it.isWarmup && it.weightKg>0 }?.weightKg ?: continue
            val warm=same.filter { it.isWarmup && it.weightKg>0 && it.weightKg<top }.sortedBy { it.weightKg }
            if(warm.isNotEmpty())return warm.take(8).joinToString(","){ "${(100*it.weightKg/top).roundToInt().coerceIn(1,99)}x${it.reps.coerceAtMost(10)}" }
            break
        }
        return presets.getValue("Standard")
    }
}
