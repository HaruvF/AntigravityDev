package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.*
import kotlin.math.*

object TrainingTools {
    const val GENERATED=128
    fun generated(s:ExerciseSetEntity)=s.isWarmup && !s.isCompleted && s.tags and GENERATED!=0
    val presets=linkedMapOf("Minimal" to "40x5,75x2","Standard" to "15x8,43x5,64x3,79x2,89x1","Extended" to "12x8,30x6,46x5,60x3,73x2,84x1,91x1")
    // Keep the first plate pairs predictable. Solve every load against the actual inventory.
    fun barRamp(target:Double,prefs:Equipment,test:Boolean=false):List<Pair<Double,Int>> {
        if(target<=prefs.barKg || target>3000 || !target.isFinite())return emptyList()
        val gap=if(test)10.0 else if(target<110)7.5 else 10.0
        val loads=mutableListOf(prefs.barKg,40.0,60.0)
        var next=80.0
        while(next<=target-20){loads.add(next);next+=20}
        if(target>=90){
            if(target<100 && !test)loads.add(75.0)
            loads.add(target-gap)
        }
        return loads.filter{it>=prefs.barKg && it<target}.map{LiftingMath.load(it,prefs).total}
            .filter{it>=prefs.barKg && it<target-.001 && (!test || it<=target-5 || it==prefs.barKg)}
            .distinct().sorted().mapIndexed{i,kg->kg to when(i){0->8;1->5;2->3;3->2;else->1}}
    }
    fun warmup(spec:String,target:Double,prefs:Equipment,bar:Boolean,existing:List<ExerciseSetEntity>):List<Pair<Double,Int>> {
        if(target !in .001..3000.0 || spec.length>150)return emptyList()
        val highest=existing.filter { it.isCompleted || it.isWarmup&&!generated(it) }.maxOfOrNull { it.weightKg } ?: 0.0
        if(bar && highest==0.0 && spec==presets["Standard"])return barRamp(target,prefs)
        return runCatching {
            spec.split(",").also {require(it.size<=12)}.map {
                val percent=it.substringBefore('x').trim().toDouble().also { n->require(n in 0.0..99.99) }
                val reps=it.substringAfter('x',"").trim().toInt().also { n->require(n in 1..20) }
                val raw=percent*target/100
                val kg=if(bar)LiftingMath.load(raw,prefs).total else floor(raw/prefs.incrementKg+.5)*prefs.incrementKg
                kg to reps
            }.let { rows->
                if(!bar || rows.isEmpty())rows else
                    barRamp(target,prefs).filter{it.first<=60}.map{v->rows.find{it.first==v.first}?:v}+rows.filter{it.first>60}
            }.sortedBy { it.first }.distinctBy { it.first }.filter { it.first>highest+.001 && it.first<target-.001 }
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

    /** One immutable lifetime index per emitted history and formula. Only the active lift is copied. */
    class Baseline(val history:List<WorkoutWithSets>,val formula:String){
        private val index=PrEvaluator.Index(formula)
        private val best=mutableMapOf<Triple<String,Int,Long>,Int>()
        private fun slot(s:ExerciseSetEntity)=Triple(s.exerciseName,s.tags and 24,kotlin.math.round(s.weightKg*10000).toLong())
        init {
            for(w in history.sortedWith(compareBy({it.workout.startedAtEpochMs},{it.workout.id}))){
                if(w.workout.finishedAtEpochMs==null) continue
                for(s in w.completedSets.sortedWith(order)){
                    if(index.add(s).estimate>0){
                        val key=slot(s)
                        best[key]=maxOf(best[key]?:0,s.reps)
                    }
                }
            }
        }
        fun bestAt(s:ExerciseSetEntity)=best[slot(s)]?:0
        fun fork(name:String)=index.forLift(name)
        companion object {
            val order=compareBy<ExerciseSetEntity>({it.completedAtEpochMs ?: Long.MAX_VALUE},{it.exerciseOrder},{it.setNumber},{it.id})
        }
    }
    fun repTarget(set:ExerciseSetEntity,history:List<WorkoutWithSets>,session:WorkoutWithSets,formula:String,baseline:Baseline?=null):Int? {
        if(set.isCompleted || set.rpe!=null || set.tags and (1 or 4 or 32 or 64)!=0 || set.weightKg<=0 || LiftingMath.assisted(set.exerciseName))return null
        val notes=session.workout.notes+" "+set.notes
        if(ProgressiveOverloadEngine.special.containsMatchIn(notes)||Regex("(?i)\\b(rpe|rir)\\b").containsMatchIn(notes))return null
        val range=ProgressiveOverloadEngine.range(notes)
        val identity=StatsCalculator.profileKey(set.exerciseName)
        val prior=((if(baseline==null)history else emptyList()).filter { it.workout.finishedAtEpochMs!=null && it.workout.id!=session.workout.id }.sortedBy { it.workout.startedAtEpochMs }+session)
            .flatMap { w->w.completedSets.filter { StatsCalculator.profileKey(it.exerciseName)==identity }
                .sortedWith(compareBy({it.completedAtEpochMs ?: Long.MAX_VALUE},{it.exerciseOrder},{it.setNumber},{it.id})) }
        val index=baseline?.fork(set.exerciseName) ?: PrEvaluator.Index(formula)
        var best=baseline?.bestAt(set) ?: 0
        for(row in prior){
            val rated=index.add(row)
            if(rated.estimate>0 && row.exerciseName==set.exerciseName && (row.tags xor set.tags) and LiftingMath.VARIATIONS==0 &&
                abs(row.weightKg-set.weightKg)<.0001)best=maxOf(best,row.reps)
        }
        val next=best+1
        if(best !in 1..11 || (range!=null && next !in range))return null
        if(range==null && (next>set.reps || set.targetReps?.let { it>0 && next>it }==true))return null
        return next.takeIf { index.add(set.copy(reps=next,isCompleted=true)).mask and 2!=0 }
    }
}
