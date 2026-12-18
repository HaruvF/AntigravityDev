package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.*
import java.time.*
import java.time.temporal.TemporalAdjusters
import kotlin.math.*

object StrengthAnalytics {
    data class Records(val mask: Int, val delta: Double, val estimate: Double)
    fun records(set: ExerciseSetEntity, prior: List<ExerciseSetEntity>, formula: String): Records {
        val max = LiftingMath.estimate(set, formula)
        if (max == 0.0) return Records(0,0.0,0.0)
        var best = 0.0
        var heaviest = 0.0
        var volume = 0.0
        for (old in prior) {
            if (!old.isCompleted || old.isWarmup || old.id == set.id ||
                !old.exerciseName.equals(set.exerciseName,true) || old.reps <= 0) continue
            best = maxOf(best, LiftingMath.estimate(old, formula))
            if (old.reps >= set.reps) heaviest = maxOf(heaviest, old.weightKg)
            volume = maxOf(volume, old.weightKg * old.reps)
        }
        // A lower-rep repeat cannot be a new record even if a different RPE inflates its estimate.
        if (best <= 0 || set.weightKg <= heaviest + 0.0001) return Records(0, 0.0, max)
        val mask = (if (max > best + 0.0001) 1 else 0) or
            (if (set.reps <= 12) 2 else 0) or
            (if (set.weightKg * set.reps > volume + 0.0001) 4 else 0)
        return Records(mask, (max - best).coerceAtLeast(0.0), max)
    }

    fun badges(mask: Int, reps: Int) = listOf("e1RM PR", "${reps}RM PR", "Volume PR")
        .filterIndexed { i, _ -> (i != 1 || reps in 1..12) && mask and (1 shl i) != 0 }

    fun dots(total: Double, bw: Double, female: Boolean): Double {
        if (bw <= 0 || total <= 0) return 0.0
        val w = bw.coerceIn(40.0, if (female) 150.0 else 210.0)
        val divisor = if (female) (((-0.0000010706*w + 0.0005158568)*w - 0.1126655495)*w + 13.6175032)*w - 57.96288
            else (((-0.000001093*w + 0.0007391293)*w - 0.1918759221)*w + 24.0900756)*w - 307.75076
        return 500 * total / divisor
    }

    fun gl(total: Double, bw: Double, female: Boolean, equipped: Boolean): Double {
        val (a,b,c) = when {
            female && equipped -> Triple(758.63878,949.31382,0.02435)
            female -> Triple(610.32796,1045.59282,0.03048)
            equipped -> Triple(1236.25115,1449.21864,0.01644)
            else -> Triple(1199.72839,1025.18162,0.00921)
        }
        val divisor = a - b * exp(-c * bw)
        return if (total > 0 && bw > 0 && divisor > 0) 100 * total / divisor else 0.0
    }

    data class Point(val label: String, val tonnage: Double, val hard: Map<String,Int>,
        val max: Double?, val dots: Double?, val gl: Double?)

    fun trends(workouts: List<WorkoutWithSets>, measurements: List<BodyMeasurementEntity>,
        prefs: Equipment, cycles: Boolean, lift: String?, include: Int, zone: ZoneId = ZoneId.systemDefault()): List<Point> {
        val ordered = workouts.filter { it.workout.finishedAtEpochMs != null && (!cycles || it.workout.sourceTemplateId != null) }
            .sortedWith(compareBy({ it.workout.startedAtEpochMs }, { it.workout.id }))
        val buckets = if (cycles) ordered.chunked(prefs.cycleLength.coerceAtLeast(1)).mapIndexed { i, rows -> "Cycle ${i+1}" to rows }
            else ordered.groupBy { Instant.ofEpochMilli(it.workout.startedAtEpochMs).atZone(zone).toLocalDate()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString() }.toList()
        return buckets.map { (label, sessions) ->
            val rows = sessions.flatMap { it.completedSets }
            val candidates = sessions.flatMap { session ->
                session.completedSets.filter { it.tags and LiftingMath.VARIATIONS and include.inv() == 0 }
                    .map { it to session.workout.startedAtEpochMs }
            }
            val names = if (lift == null) listOf("squat","bench press","deadlift") else listOf(lift)
            val best = names.mapNotNull { name ->
                candidates.filter { (s,_) ->
                    if (lift != null) name == s.exerciseName else competitionLift(s.exerciseName) == name
                }.maxByOrNull { LiftingMath.estimate(it.first, prefs.formula) }
            }
            val max = best.sumOf { LiftingMath.estimate(it.first, prefs.formula) }.takeIf { it > 0 && best.size == names.size }
            val body = best.mapNotNull { (_,time) ->
                measurements.filter { it.weightKg > 0 }.minByOrNull { abs(it.recordedAtEpochMs - time) }?.weightKg
            }.takeIf { it.isNotEmpty() }?.average()
            Point(label, rows.sumOf { it.weightKg * it.reps },
                rows.filter { (it.rpe ?: 7.0) >= 7 }.groupingBy { it.muscleGroup }.eachCount(), max,
                if (max != null && body != null) dots(max, body, prefs.female) else null,
                if (max != null && body != null) gl(max, body, prefs.female, prefs.equipped) else null)
        }
    }

    // Each lift can come from a different day. A newer light session replaces an older PR.
    fun currentMaxes(workouts: List<WorkoutWithSets>, formula: String): Map<String, Double> {
        val latest = mutableMapOf<String, Double>()
        for (session in workouts.filter { it.workout.finishedAtEpochMs != null }
            .sortedByDescending { it.workout.finishedAtEpochMs }) {
            val best = mutableMapOf<String, Double>()
            for (set in session.completedSets) {
                if (set.tags and LiftingMath.VARIATIONS != 0) continue
                val lift = competitionLift(set.exerciseName) ?: continue
                if (lift in latest) continue
                val kg = LiftingMath.estimate(set, formula)
                if (kg.isFinite() && kg > (best[lift] ?: 0.0)) best[lift] = kg
            }
            latest.putAll(best)
            if (latest.size == 3) break
        }
        return latest
    }

    private fun competitionLift(name: String): String? {
        val clean = name.lowercase().replace(Regex("[^a-z]+"), " ").trim()
            .replace("barbell ", "").removeSuffix(" barbell").removeSuffix(" medium grip")

        return when (clean) {
            "back squat","squat","full squat","low bar squat","high bar squat" -> "squat"
            "bench press","bench","bench press powerlifting" -> "bench press"
            "deadlift","conventional deadlift","sumo deadlift" -> "deadlift"
            else -> null
        }
    }
}
