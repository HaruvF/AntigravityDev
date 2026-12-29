package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseSetEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.abs

/** Stored on the exact pending rows in the same transaction that applies the advice.
 * Actual reps are outcomes, never a replacement for the prescribed count. */
@Serializable
data class AcceptedTarget(val batch:String, val row:String, val name:String, val load:Double,
    val reps:Int, val role:Int, val count:Int, val step:Double, val equipmentStep:Double,
    val rule:String, val band:String, val sourceTime:Long) {
    companion object {
        fun encode(s:OverloadSuggestion,r:ExerciseSetEntity,i:Int,batch:String):String =
            Json.encodeToString(AcceptedTarget(batch,r.id.toString(),r.exerciseName,s.suggestedWeightKg,
                s.targets[i],r.tags and 95,s.targets.size,abs(s.suggestedWeightKg-s.lastWeightKg),
                s.equipmentStep,s.status.name,s.repRange?.let{"${it.first}-${it.last}"}.orEmpty(),s.observedAt))

        fun attempt(rows:List<ExerciseSetEntity>,time:Long,band:String):Pair<Double,Boolean>? {
            if(rows.isEmpty()) return null
            val targets=rows.map { r ->
                val raw=r.intent ?: return null
                val p=runCatching { Json.decodeFromString<AcceptedTarget>(raw) }.getOrNull() ?: return null
                if (p.row!=r.id.toString() || p.name!=r.exerciseName || p.count!=rows.size ||
                    p.rule!="READY" || p.step<=0 || p.band!=band || p.sourceTime>=time ||
                    !r.isCompleted || r.isWarmup || r.durationSeconds>0 || r.originalExercise!=null ||
                    r.tags and 95!=p.role || abs(r.weightKg-p.load)>.001 || r.targetReps!=p.reps ||
                    OutlierFilter.isExtremeFirstSetTypo(r)) return null
                p
            }
            val first=targets.first()
            if(targets.any { it.batch!=first.batch || it.step!=first.step }) return null
            return first.step to rows.all { !it.missedTarget }
        }
        // Require a majority of misses over at least three attributed trials.
        fun slow(attempts:Int,hits:Int)=attempts>=3 && hits*2<attempts
    }
}
