package com.antigravity.ironlog.util

import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.WeightUnit
import java.util.Locale
import kotlin.math.abs
import com.antigravity.ironlog.data.local.Equipment
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import kotlin.math.round

enum class Performance { INSUFFICIENT, IMPROVING, READY, MAINTAINING, TEMPORARY, PLATEAU, DECLINING, FATIGUE }

enum class SuggestionActionType(val badge: String) {
    INCREASE_WEIGHT("LOAD UP"),
    TOP_SET_BACKOFF("TOP SET"),
    ADD_REPS("PUSH REPS"),
    ADD_SET("ADD SET"),
    TEMPO_PAUSE("PAUSE / TEMPO"),
    AMRAP_FINISHER("AMRAP FINISH"),
    DELOAD_CHECK("REVIEW"),
    RPE11_FAILURE("RPE 11 // FAILURE")
}

data class OverloadSuggestion(
    val exerciseName: String,
    val muscleGroup: MuscleGroup,
    val actionType: SuggestionActionType,
    val headline: String,
    val rationale: String,
    val lastSummary: String,
    val suggestedWeightKg: Double,
    val suggestedReps: Int,
    val suggestedSets: Int,
    val lastWeightKg: Double,
    val lastAvgReps: Int,
    val backOffWeightKg: Double? = null,
    val backOffReps: Int? = null,
    val isRpe11Mode: Boolean = false,
    val priorityScore: Int = 50,
    val status: Performance = Performance.INSUFFICIENT,
    val variation: Int = 0,
    val targets: List<Int> = emptyList(),
    val top: Boolean = false,
    val canApply: Boolean = true
)

object ProgressiveOverloadEngine {

    /**
     * Normalizes an exercise name into order-independent root tokens so e.g.
     * "Barbell Bench Press" matches "Bench Press (Barbell)" and "Pull-Ups" matches "Pull Up".
     */
    fun normalizeExerciseTokens(name: String): Set<String> =
        name.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .split(" ")
            .filter { it.isNotEmpty() }
            .map { token ->
                if (token.endsWith("s") && token.length > 3 && token != "press" && token != "abs") {
                    token.dropLast(1)
                } else {
                    token
                }
            }
            .toSet()

    fun findSuggestionFor(exerciseName: String, suggestions: List<OverloadSuggestion>) =
        suggestions.firstOrNull { it.exerciseName.equals(exerciseName, true) }
            ?: suggestions.singleOrNull { normalizeExerciseTokens(it.exerciseName) == normalizeExerciseTokens(exerciseName) }

    private const val DAY = 86400000L
    private val rangePattern = Regex("""(?<![\d.])(\d{1,2})\s*[-–—]\s*(\d{1,2})(?!\d|\s*(?:kg|lb|s\b|sec|min|%))""")
    internal val special = Regex("""\b(deload|de-load|maintenance|recovery|technique|amrap|drops? ?sets?|tempo|speed work|fixed|test day|1rm)\b|%|\d+\s*[x×]\s*\d+(?!\d|\s*[-–—])""",RegexOption.IGNORE_CASE)
    fun range(notes: String): IntRange? {
        val m = rangePattern.find(notes.lowercase()) ?: return null
        val low = m.groupValues[1].toInt()
        val high = m.groupValues[2].toInt()
        return (low..high).takeIf { low >= 1 && high in (low+1)..30 }
    }

    data class Exposure(val time: Long, val rows: List<ExerciseSetEntity>, val body: Double?,
        val volume: Int, val estimate: Double, val range: IntRange?, val fixed: Boolean,
        val structure: String, val spacing: Double?) {
        val weight = rows.first().weightKg
        val reps = rows.map { it.reps }
        val total = reps.sum()
        val missed = rows.any { it.missedTarget }
        val failure = rows.any { it.tags and LiftingMath.FAILURE != 0 }
        val effort = rows.mapNotNull { it.rpe?.takeIf { v -> v in 5.0..10.0 } }.takeIf { it.size == rows.size }?.average()
        val order = rows.first().exerciseOrder
    }

    private fun exposure(w: WorkoutWithSets, sets: List<ExerciseSetEntity>, body: Double?, formula: String): Exposure? {
        val work = sets.sortedBy { it.setNumber }
        val top = work.filter { it.tags and LiftingMath.TOP != 0 }
        val main = top.ifEmpty { work.filter { it.tags and LiftingMath.BACKOFF == 0 } }
        val notes = work.first().notes
        if (main.isEmpty() || special.containsMatchIn(w.workout.name+" "+notes) ||
            main.any { !it.weightKg.isFinite() || it.weightKg < 0 || it.reps !in 0..100 ||
                it.durationSeconds > 0 || it.weightKg != main.first().weightKg }) return null
        val range = range(notes)
        val spacing = main.zipWithNext().mapNotNull { (a,b) ->
            val t = a.completedAtEpochMs ?: return@mapNotNull null
            val end = b.completedAtEpochMs ?: return@mapNotNull null
            (end-t).takeIf { it in 10000..1800000 }
        }.takeIf { it.isNotEmpty() }?.average()
        val fixed = range == null && w.workout.sourceTemplateId != null
        val structure = work.joinToString(",") { (it.tags and 6).toString() } +
            "/$range/$fixed/" + if (fixed) main.map { it.targetReps }.toString() else ""
        return Exposure(w.workout.startedAtEpochMs,main,body,w.completedSets.size,
            main.maxOf { LiftingMath.estimate(it,formula) },range,fixed,structure,spacing)
    }

    fun applicable(s: OverloadSuggestion, rows: List<ExerciseSetEntity>, template: Boolean): List<ExerciseSetEntity> {
        val eligible = rows.filter { it.exerciseName == s.exerciseName && !it.isWarmup && it.tags and 4 == 0 &&
            (it.tags and 2 != 0) == s.top && it.tags and 24 == s.variation }.sortedBy { it.setNumber }
        if (!s.canApply || eligible.size != s.targets.size || eligible.any {
                it.isCompleted || it.manualTarget != false || it.rpe != null || it.tags and 32 != 0 ||
                it.originalExercise != null || special.containsMatchIn(it.notes) ||
                (template && range(it.notes) == null) || (it.weightKg != 0.0 && abs(it.weightKg-s.lastWeightKg)>.001)
            }) return emptyList()
        return eligible
    }

    private fun nextLoad(name: String, kg: Double, equipment: Equipment, kind: String?, assisted: Boolean): Double? {
        val step = equipment.incrementKg
        if (kg <= 0 || !step.isFinite() || step <= 0) return null
        val next = kg + if (assisted) -step else step
        if (next < 0 || step > maxOf(5.0,kg*.15)) return null
        val barbell = !assisted && !Regex("dumbbell|smith|machine|cable|kettlebell",RegexOption.IGNORE_CASE).containsMatchIn(name) &&
            (kind.equals("barbell",true) || name.contains("barbell",true) || name.lowercase() in listOf("bench","bench press","squat","deadlift"))
        if (barbell) return LiftingMath.load(next,equipment).total.takeIf { abs(it-next)<.001 }
        return round(next*1000)/1000
    }

    fun generateSuggestions(completedWorkouts: List<WorkoutWithSets>,
        catalogLookup: Map<String,ExerciseCatalogEntity> = emptyMap(), weightUnit: WeightUnit = WeightUnit.KG,
        limit: Int = Int.MAX_VALUE, rpe11Mode: Boolean = false, nowEpochMs: Long = System.currentTimeMillis(),
        equipment: Equipment = Equipment(), weights: List<Pair<Long,Double>> = emptyList(), cutting: Boolean = false
    ): List<OverloadSuggestion> {
        val logs = weights.filter { it.second.isFinite() && it.second > 0 }.sortedBy { it.first }
        val byName = linkedMapOf<String,MutableList<Exposure?>>()
        for (workout in completedWorkouts.sortedByDescending { it.workout.startedAtEpochMs }) {
            val time = workout.workout.startedAtEpochMs
            if (workout.workout.finishedAtEpochMs == null || time > nowEpochMs || nowEpochMs-time > 120*DAY) continue
            val body = logs.lastOrNull { it.first <= time && time-it.first <= 21*DAY }?.second
            for ((name,sets) in workout.completedSets.groupBy { it.exerciseName }) {
                val list = byName.getOrPut(name) { mutableListOf() }
                if (list.size >= 6) continue
                val variant = list.firstOrNull()?.rows?.first()?.tags?.and(24) ?: (sets.first().tags and 24)
                val matching = sets.filter { it.tags and 24 == variant }
                if (matching.isEmpty()) continue
                list.add(exposure(workout,matching,body,equipment.formula))
            }
        }
        val results = byName.mapNotNull { (name,history) ->
            val current = history.firstOrNull() ?: return@mapNotNull null
            val samples = history.filterNotNull().filter { it.structure == current.structure }
            if (samples.size < 2 || nowEpochMs-current.time > 28*DAY) return@mapNotNull null
            evaluate(name,samples,weightUnit,equipment,catalogLookup[name.lowercase()]?.equipment,cutting,
                history[1] == null || nowEpochMs-current.time > 14*DAY)
        }
        val affected = results.count { it.status == Performance.DECLINING || it.status == Performance.FATIGUE }
        return results.map { s ->
            if (affected >= 2 && s.status == Performance.DECLINING)
                s.copy(status=Performance.FATIGUE,headline="Several lifts are down. Consider a lighter session.")
            else s
        }.sortedByDescending { it.priorityScore }.take(limit)
    }

    private fun evaluate(name: String, h: List<Exposure>, unit: WeightUnit, equipment: Equipment,
                         kind: String?, cutting: Boolean, interrupted: Boolean): OverloadSuggestion {
        val a=h[0]
        val b=h[1]
        val assisted=LiftingMath.assisted(name)
        fun load(x: Exposure) = if (assisted) -x.weight else x.weight
        fun down(x: Exposure,y: Exposure) = x.missed || load(x)<load(y) ||
            (x.weight==y.weight && (x.total<y.total || x.reps.last()<y.reps.last() ||
                x.reps.min()<y.reps.min() || x.reps.max()<y.reps.max()))
        fun easier(x: Exposure,y: Exposure) = x.effort!=null && y.effort!=null && y.effort-x.effort>=.5
        val falling=down(a,b)
        val worse=h.size>=3 && falling && down(b,h[2])
        val rising=h.size>=3 && easier(b,a) && easier(h[2],b)
        val late=a.reps.last()+2<=b.reps.last() && a.reps.first()>=b.reps.first()
        val context=a.order>b.order+1 || (a.spacing!=null && b.spacing!=null && a.spacing<b.spacing*.75)
        val losing=a.body!=null && h.last().body?.let { a.body<=it*.99 }==true
        val gain=!falling && (a.total>b.total || a.reps.last()>b.reps.last() || easier(a,b) ||
            (load(a)>load(b) && a.total>=b.total) || (b.estimate>0 && a.estimate>b.estimate*1.015))
        val span=a.time-h.last().time
        val steady=h.all { it.weight==a.weight && !it.missed && abs(it.total-a.total)<=1 &&
            !easier(a,it) && !easier(it,a) && abs(it.order-a.order)<=1 }
        val risk=worse && (rising || late || a.volume>b.volume*1.2 || b.missed && a.missed)
        val cap=a.range?.last
        val success=cap!=null && a.reps.all { it>=cap }
        val backed=h.size>=3 && h.take(3).zipWithNext().all { (x,y) -> x.time-y.time <= 21*DAY } && b.weight==a.weight && !b.missed && !h[2].missed &&
            b.reps.all { it >= (a.range?.first ?: 1) } && a.total>=b.total && b.total>=h[2].total
        val repeatedFailure=a.failure && b.failure && backed && a.total>h[2].total &&
            h.take(2).all { x -> x.rows.all { it.targetReps!=null } }
        val next=if (success && backed && !falling && !context && !rising && !interrupted &&
            (!a.failure || repeatedFailure) && (!cutting || gain || b.reps.all { it>=cap!! }))
            nextLoad(name,a.weight,equipment,kind,assisted) else null
        val plateau=h.size>=4 && span>=14*DAY && steady && !gain && !cutting && !losing && !context && !interrupted &&
            h.all { it.total>=a.total && it.reps.last()>=a.reps.last() }
        val status=when {
            context && falling -> Performance.TEMPORARY
            risk || (rising && !gain && a.weight==b.weight && a.volume>b.volume*1.2) -> Performance.FATIGUE
            worse -> Performance.DECLINING
            falling -> Performance.TEMPORARY
            next!=null -> Performance.READY
            gain -> Performance.IMPROVING
            plateau -> Performance.PLATEAU
            else -> Performance.MAINTAINING
        }
        val ready=status==Performance.READY
        val addRep=!a.fixed && !a.failure && !rising && !interrupted && !context && !success &&
            status in listOf(Performance.IMPROVING,Performance.MAINTAINING) && !(losing || cutting) &&
            (a.range!=null || (a.reps.min()>=3 && a.reps.max()<15 && a.effort?.let { it<9.5 }==true))
        val kg=if (ready) next!! else a.weight
        val targets=when {
            ready -> a.reps.map { a.range!!.first }
            addRep -> a.reps.mapIndexed { i,r -> if (i==a.reps.indexOfLast { it==a.reps.min() }) r+1 else r }
            else -> a.reps
        }
        val load=if (kg==0.0 && !assisted) "BW" else unit.format(kg)+(if (assisted) " assistance" else "")
        val headline=when {
            status==Performance.FATIGUE -> "Consider a lighter session or one fewer set."
            status==Performance.DECLINING -> "Repeated decline. Allow more rest before reducing load."
            status==Performance.TEMPORARY -> "Repeat the planned target with full rest."
            ready -> "Next: $load × ${targets.first()} across ${targets.size} sets."
            status==Performance.PLATEAU -> "Possible plateau across ${h.size} comparable sessions."
            losing && steady -> "Strength maintained while body weight decreased."
            addRep -> "$load × ${targets.joinToString(", ")}"
            a.fixed -> "Keep the programmed target."
            else -> "Maintain $load and repeat the target."
        }
        val reason=when {
            ready -> "All sets reached $cap reps." + if (a.failure) " Confirm after repeated successful failure sets." else ""
            context -> "Exercise order or time between sets changed."
            rising -> "Effort rose across comparable sessions."
            a.missed -> "The last session missed prescribed reps."
            a.failure -> "Failure was recorded. Keep load steady."
            losing && steady -> "Relative strength improved at a similar absolute load."
            success -> "Confirm the rep ceiling and available increment before increasing."
            gain -> "Performance improved across comparable sets."
            else -> "Based on ${h.size} comparable sessions."
        }
        return OverloadSuggestion(name,MuscleGroup.fromNameOrDefault(a.rows.first().muscleGroup),
            if (ready) SuggestionActionType.INCREASE_WEIGHT else if (addRep) SuggestionActionType.ADD_REPS else SuggestionActionType.DELOAD_CHECK,
            headline,reason,"Last: ${unit.format(a.weight)} × ${a.reps.joinToString(", ")}",kg,targets.first(),
            targets.size,a.weight,a.reps.average().toInt(),priorityScore=if (ready||worse) 90 else if(addRep) 65 else 40,
            status=status,variation=a.rows.first().tags and 24,targets=targets,top=a.rows.first().tags and 2 !=0,
            canApply=ready||addRep)
    }
}
