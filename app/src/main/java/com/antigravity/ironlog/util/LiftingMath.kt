package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.Equipment
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import kotlin.math.*
import com.antigravity.ironlog.data.model.TemplateSetPlan

object LiftingMath {
    val tagNames = listOf("Warmup", "Top Set", "Backoff", "Paused", "Beltless", "Failure", "Drop set")
    // Drop sets are accessory work. Retain the backoff bit for existing training rules.
    const val DROP = 64
    const val ROLE = 7 or DROP
    const val COMPARISON = ROLE or 24
    const val FAILURE = 32
    const val WARMUP = 1
    const val TOP = 2
    const val BACKOFF = 4
    const val VARIATIONS = 8 or 16

    // RTS-style chart, indexed by repetitions to failure (reps + reps in reserve).
    private val percentages = doubleArrayOf(100.0,95.5,92.2,89.2,86.3,83.7,81.1,78.6,76.2,73.9,70.7,68.0)
    fun fraction(reps: Int, rpe: Double): Double {
        val index = (reps.coerceAtLeast(1) - 1 + 10 - rpe.coerceIn(5.0,10.0))
        val i = index.toInt()
        if (i >= percentages.lastIndex) return 0.68 * 42 / (31 + index)
        return (percentages[i] + (index - i) * (percentages[i+1] - percentages[i])) / 100
    }

    private val assistance = Regex("""\b(assisted|assistance)\b""", RegexOption.IGNORE_CASE)
    fun assisted(name: String) = assistance.containsMatchIn(name)

    fun eligible(set: ExerciseSetEntity) = !set.isWarmup && set.reps > 0 &&
        set.weightKg.isFinite() && set.weightKg > 0 && !assisted(set.exerciseName)

    fun estimate(set: ExerciseSetEntity, formula: String): Double {
        if (!eligible(set)) return 0.0
        val explicit = OneRepMaxFormula.entries.find { it.label == formula }
        val base = StatsCalculator.calculateOneRepMaxKg(set.weightKg, set.reps,
            explicit ?: StatsCalculator.selectOneRepMaxFormula(set.exerciseName), explicit == null)
        // Unknown effort has no adjustment. A failure tag never implies extra reserve.
        val effort = set.rpe?.takeIf { it in 5.0..10.0 && set.tags and FAILURE == 0 && !set.missedTarget }
        val reps = minOf(16, set.reps)
        val estimate = if (effort == null || effort == 10.0) base
            else base * fraction(reps, 10.0) / fraction(reps, effort)
        return estimate.takeIf { it.isFinite() } ?: 0.0
    }

    data class Load(val total: Double, val side: List<Double>)
    // Bounded subset sum. Greedy fails on limited or unusual plate inventories.
    data class Change(val remove:List<Double>,val add:List<Double>,val side:List<Double>)
    // A sleeve is a stack. For every retained inner prefix, find the fewest new plates.
    fun change(current:List<Double>,target:Double,prefs:Equipment):Change? {
        val stock=inventory(prefs).associate { it }.toMutableMap()
        if(current.any { p->stock[p]=stock.getOrDefault(p,0)-1;stock.getValue(p)<0 })return null
        var best:Change?=null
        for(k in current.size downTo 0){
            if(k<current.size) stock[current[k]]=stock.getValue(current[k])+1
            val kept=current.take(k)
            val base=prefs.barKg+2*kept.sum()
            if(base>target+.0001)continue
            val match=solve(target,base,stock.toList())
            if(abs(match.total-target)>.0001)continue
            val cost=current.size-k+match.side.size
            if(best==null || cost<best.remove.size+best.add.size)
                best=Change(current.drop(k).asReversed(),match.side,kept+match.side)
        }
        return best
    }
    fun load(target: Double, prefs: Equipment): Load = solve(target,prefs.barKg,inventory(prefs))
    private fun inventory(prefs:Equipment):List<Pair<Double,Int>> {

        val inventory = prefs.plates.split(",").map {
            it.substringBefore(":").toDouble() to it.substringAfter(":").toInt() / 2
        }.sortedByDescending { it.first }
        return inventory.groupBy { it.first }.map { (p,rows)->p to rows.sumOf { it.second } }
    }
    private fun solve(target:Double,bar:Double,inventory:List<Pair<Double,Int>>):Load {
        val goal = (target - bar).coerceAtLeast(0.0) / 2
        val limit = ((goal + (inventory.firstOrNull()?.first ?: 0.0)) * 1000000).roundToLong()
        val sums = mutableMapOf(0L to emptyList<Double>())
        for ((plate, pairs) in inventory) {
            val grams = (plate * 1000000).roundToLong()
            val before = sums.toMap()
            for ((sum, path) in before) {
                for (n in 1..pairs) {
                    val next = sum + grams * n
                    if (next > limit) break
                    if ((sums[next]?.size ?: Int.MAX_VALUE) > path.size + n)
                        sums[next] = path + List(n) { plate }
                }
            }
        }
        val side = sums.values.minWith(compareBy<List<Double>>({ abs(it.sum() - goal) }, { it.sum() }, { it.size }))
        return Load(bar + 2 * side.sum(), side)
    }

    fun warmups(target: Double, prefs: Equipment, barbell: Boolean = true): List<Pair<Double, Int>> {
        if (!target.isFinite() || target <= 0) return emptyList()
        return listOf(0.2 to 12, 0.4 to 8, 0.6 to 5, 0.8 to 5).mapIndexed { i, (fraction, reps) ->
            val weight = when {
                barbell && i == 0 -> prefs.barKg
                barbell -> load(target * fraction, prefs).total
                else -> kotlin.math.round(target * fraction / prefs.incrementKg) * prefs.incrementKg
            }
            weight to reps
        }.distinctBy { it.first }.filter { it.first > 0 && it.first < target - 0.001 }
    }

    fun rampPlan(top: Double, reps: Int, prefs: Equipment, barbell: Boolean, backoffs: Boolean, drop: Int = 15): List<TemplateSetPlan> {
        val ramp = warmups(top, prefs, barbell)
        if (ramp.isEmpty()) return emptyList()
        val lighter = round(top * (100 - drop) * 10.0) / 1000.0
        if (backoffs && (lighter <= 0 || lighter >= top || (barbell && lighter < prefs.barKg))) return emptyList()
        return ramp.mapIndexed { index, (kg, n) ->
            TemplateSetPlan(if (index >= 3) minOf(n, reps) else n, kg, true)
        } + List(3) { i ->
            when {
                !backoffs -> TemplateSetPlan(reps, top)
                i == 0 -> TemplateSetPlan(reps, top, workTag = TOP)
                else -> TemplateSetPlan(reps, lighter, workTag = BACKOFF)
            }
        }
    }

    // Display history independently of whether the current prescription can be edited.
    fun references(active: WorkoutWithSets, history: List<WorkoutWithSets>): Map<Long, ExerciseSetEntity> {
        fun slot(s: ExerciseSetEntity) = s.exerciseName.trim().lowercase() to (s.tags and COMPARISON)
        val remaining = active.sets.sortedBy { it.setNumber }.groupBy(::slot).toMutableMap()
        return buildMap {
            for (w in history.sortedByDescending { it.workout.finishedAtEpochMs }) {
                if (remaining.isEmpty()) break
                if (w.workout.finishedAtEpochMs == null || w.workout.id == active.workout.id) continue
                for ((role, old) in w.sets.filter { it.isCompleted }.sortedBy { it.setNumber }.groupBy(::slot)) {
                    val rows = remaining.remove(role) ?: continue
                    for ((row, previous) in rows.zip(old)) {
                        if (previous.reps > 0 && previous.weightKg.isFinite() && previous.weightKg >= 0)
                            put(row.id, previous)
                    }
                }
            }
        }
    }

    fun ghosts(active: WorkoutWithSets, history: List<WorkoutWithSets>, templateNames: Set<String>? = null): Map<Long, ExerciseSetEntity> {
        val fromTemplate = active.workout.sourceTemplateId != null
        if (fromTemplate && templateNames == null) return emptyMap()
        val eligible = active.sets.filterNot { set ->
            set.isWarmup || set.isCompleted || (fromTemplate &&
                (set.originalExercise ?: set.exerciseName).lowercase() in templateNames.orEmpty())
        }
        if (eligible.isEmpty()) return emptyMap()
        val past = history.filter { it.workout.finishedAtEpochMs != null }
            .sortedByDescending { it.workout.finishedAtEpochMs }
        return buildMap {
            eligible.groupBy { it.exerciseName }.forEach { (name, pending) ->
                val prior = past.firstNotNullOfOrNull { w ->
                    w.completedSets.filter { it.exerciseName.equals(name, true) }.sortedBy { it.setNumber }.ifEmpty { null }
                } ?: return@forEach
                val slots = active.sets.filter { !it.isWarmup && it.exerciseName == name }.sortedBy { it.setNumber }
                pending.forEach { row ->
                    prior.getOrNull(slots.indexOf(row))?.let { put(row.id, it) }
                }
            }
        }
    }

    fun restSeconds(set: ExerciseSetEntity, sets: List<ExerciseSetEntity>, regular: Int): Int {
        if (!set.isWarmup) return regular
        val earlier = sets.count {
            it.exerciseName == set.exerciseName && it.exerciseOrder == set.exerciseOrder &&
                it.isWarmup && it.setNumber < set.setNumber
        }
        return if (earlier < 3) (regular * 0.75).roundToInt().coerceAtLeast(5) else regular
    }

    fun restAfter(set: ExerciseSetEntity, all: List<ExerciseSetEntity>): Boolean {
        val group = set.supersetGroupId ?: return true
        if (set.isWarmup) return false
        val members = all.filter { it.supersetGroupId == group && !it.isWarmup }.groupBy { it.exerciseName }
        val round = members[set.exerciseName].orEmpty().count { it.setNumber < set.setNumber }
        return members.values.all { rows ->
            val item = rows.sortedBy { it.setNumber }.getOrNull(round)
            item == null || item.id == set.id || item.isCompleted
        }
    }
}
