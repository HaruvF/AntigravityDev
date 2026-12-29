package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import kotlin.math.abs

object SessionRules {
    fun nextInGroup(sets:List<ExerciseSetEntity>, group:String):ExerciseSetEntity? {
        val members=sets.filter { it.supersetGroupId==group }
            .sortedWith(compareBy({it.exerciseOrder},{it.setNumber},{it.id})).groupBy { it.exerciseName }.values
        for(warm in listOf(true,false)) {
            val lanes=members.map { rows -> rows.filter { it.isWarmup==warm } }
            for(i in 0 until (lanes.maxOfOrNull { it.size } ?: 0))
                lanes.firstNotNullOfOrNull { it.getOrNull(i)?.takeUnless { s -> s.isCompleted } }?.let{return it}
        }
        return null
    }

    fun historyExercises(sets: List<ExerciseSetEntity>): List<Pair<String, List<ExerciseSetEntity>>> =
        sets.groupBy { it.exerciseName }.toList().sortedWith(
            compareBy<Pair<String, List<ExerciseSetEntity>>> { (_, rows) ->
                rows.filter { it.isCompleted }.mapNotNull { it.completedAtEpochMs }.minOrNull() ?: Long.MAX_VALUE
            }.thenBy { (_, rows) -> rows.minOf { it.exerciseOrder } }
                .thenBy { (_, rows) -> rows.minOf { it.id } }
        )

    // Rest countdowns and automatic expiry are not user activity.
    fun activityKey(session: WorkoutWithSets): String {
        val w = session.workout
        val content = listOf(w.name, w.notes, session.sets.sortedBy { it.id })
        return "${w.id}:${w.startedAtEpochMs}:${content.hashCode()}"
    }

    private fun ExerciseSetEntity.backoff() = tags and LiftingMath.BACKOFF != 0

    fun backoffCount(remaining: Int, requested: Int?): Int =
        (requested ?: remaining).coerceAtLeast(if (remaining == 1) 2 else 1)

    fun backoffSource(rows: List<ExerciseSetEntity>): Long? {
        if (rows.any { it.backoff() }) return null
        val work = rows.filter { !it.isWarmup && it.weightKg > 0 }
        val heaviest = work.maxOfOrNull { it.weightKg } ?: return null
        return work.filter { it.isCompleted && it.weightKg == heaviest }.maxByOrNull { it.setNumber }?.id
    }

    // Only return writes. Existing completed rows, warmups and later unrelated sets stay untouched.
    fun addSetTargets(rows: List<ExerciseSetEntity>, weight: Double, reps: Int, count: Int): List<ExerciseSetEntity> {
        val work = rows.filter { !it.isWarmup && !it.backoff() }.sortedBy { it.setNumber }
        val source = work.firstOrNull() ?: return emptyList()
        val matches = work.filter { abs(it.weightKg - weight) < 0.001 && it.reps == reps }
        val anchor = matches.firstOrNull()?.setNumber ?: 0
        val available = work.filter { !it.isCompleted && it.setNumber > anchor && it !in matches }
        val last = rows.maxOf { it.setNumber }
        return List((count - matches.size).coerceAtLeast(0)) { i ->
            val old = available.getOrNull(i) ?: source.copy(id = 0, setNumber = last + i - available.size + 1,
                tags = 0, isCompleted = false, completedAtEpochMs = null, isPr = false, prMask = 0, prDelta = 0.0)
            old.copy(weightKg = weight, reps = reps, targetReps = reps, rpe = null)
        }
    }

    data class Effort(val rated: Int, val productive: Int, val high: Int, val recovery: Boolean)

    fun effort(history: List<WorkoutWithSets>): Effort {
        val sessions = history.sortedByDescending { it.workout.finishedAtEpochMs }
            .map { w -> w.sets.filter { it.isCompleted && !it.isWarmup } }
        val averages = sessions.map { sets -> sets.mapNotNull { it.rpe }.average() }
        val high = averages.takeWhile { it in 9.5..10.0 }.size
        // Compare the same lifts across the streak. A higher best load or more reps at that load is progress.
        val seen = mutableMapOf<String, ExerciseSetEntity>()
        var compared = false
        var progressed = false
        // Check the most recent four first. Extend for splits with no repeated lift yet.
        for ((index, session) in sessions.take(high).withIndex()) {
            session.groupBy { it.exerciseName.lowercase() }.forEach { (name, sets) ->
                val best = sets.maxWith(compareBy<ExerciseSetEntity> { it.weightKg }.thenBy { it.reps })
                val prior = seen.put(name, best)
                if (prior != null) {
                    compared = true
                    if (prior.weightKg > best.weightKg || (prior.weightKg == best.weightKg && prior.reps > best.reps)) progressed = true
                }
            }
            if (index >= 3 && compared) break
        }
        return Effort(averages.count { it.isFinite() }, averages.count { it in 7.5..9.0 }, high,
            high >= 4 && compared && !progressed)
    }
}
