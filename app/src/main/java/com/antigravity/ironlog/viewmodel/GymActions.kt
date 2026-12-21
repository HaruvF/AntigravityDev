package com.antigravity.ironlog.viewmodel

import androidx.room.withTransaction
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.util.LiftingMath
import com.antigravity.ironlog.util.StrengthAnalytics
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.UUID

class GymActions(private val db: IronLogDatabase, private val scope: CoroutineScope,
    active: StateFlow<WorkoutWithSets?>, history: StateFlow<List<WorkoutWithSets>>,
    private val notify: (String) -> Unit) {
    private val dao = db.workoutDao()
    val equipment = dao.equipment().map { it ?: Equipment() }.stateIn(scope, SharingStarted.Eagerly, Equipment())
    val ghosts = combine(active, history, dao.observeTemplates()) { current, previous, templates ->
        val names = templates.firstOrNull { it.template.id == current?.workout?.sourceTemplateId }
            ?.exercises?.map { it.exerciseName.lowercase() }?.toSet()
        current?.let { LiftingMath.ghosts(it, previous, names) }.orEmpty()
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyMap())

    data class Completion(val set: ExerciseSetEntity, val exerciseDone: Boolean, val workoutDone: Boolean)

    val finishRequest = MutableStateFlow<Long?>(null)
    val completions = MutableSharedFlow<Completion>(extraBufferCapacity = 8)

    suspend fun complete(id: Long, done: Boolean): ExerciseSetEntity? {
        val result = db.withTransaction {
            val current = dao.findSet(id) ?: return@withTransaction null
            if (current.isCompleted == done) return@withTransaction null
            val row = current.copy(isCompleted = done, completedAtEpochMs = if (done) System.currentTimeMillis() else null)
            val saved = saveRated(row)
            val remaining = if (done) dao.getWorkout(row.workoutId).sets.filterNot { it.isCompleted } else emptyList()
            Completion(saved, done && remaining.none { it.exerciseName == row.exerciseName }, done && remaining.isEmpty())
        }
        if (result != null && done) completions.emit(result)
        return result?.set
    }

    suspend fun editCompleted(id: Long, weight: Double, reps: Int) = db.withTransaction {
        dao.findSet(id)?.let { saveRated(it.copy(weightKg = weight, reps = reps)) }
    }

    suspend fun rateFinished(id: Long, rpe: Double) = db.withTransaction {
        dao.findSet(id)?.let { saveRated(it.copy(rpe = rpe)) }
    }

    private suspend fun saveRated(row: ExerciseSetEntity): ExerciseSetEntity {
        val prior = if (row.isCompleted && !row.isWarmup) dao.priorSets(row.exerciseName, row.id, row.completedAtEpochMs ?: Long.MAX_VALUE) else emptyList()
        val record = StrengthAnalytics.records(row, prior, equipment.value.formula)
        val saved = row.copy(isPr = record.mask != 0, prMask = record.mask, prDelta = record.delta)
        dao.updateSet(saved)
        return saved
    }

    private fun edit(set: ExerciseSetEntity, action: suspend (List<ExerciseSetEntity>, ExerciseSetEntity) -> Unit) {
        scope.launch {
            db.withTransaction {
                val session = dao.getWorkout(set.workoutId)
                if (session.workout.finishedAtEpochMs != null) return@withTransaction
                val current = session.sets.find { it.id == set.id } ?: return@withTransaction
                action(session.sets, current)
            }
        }
    }

    fun accept(set: ExerciseSetEntity, ghost: ExerciseSetEntity) = edit(set) { _, s ->
        dao.updateSet(s.copy(weightKg = ghost.weightKg, reps = ghost.reps, rpe = ghost.rpe))
    }

    fun rate(set: ExerciseSetEntity, rpe: Double?) = edit(set) { _, s -> saveRated(s.copy(rpe = rpe)) }

    fun tag(set: ExerciseSetEntity, bit: Int) = edit(set) { _, s ->
        var tags = s.tags xor bit
        if (tags and bit != 0 && bit in listOf(1,2,4)) tags = (tags and 7.inv()) or bit
        val setDefault = bit == LiftingMath.TOP && tags and bit != 0 && !s.isCompleted && s.reps <= 0
        saveRated(s.copy(tags = tags, reps = if (setDefault) 5 else s.reps))
    }

    fun warmup(before: List<ExerciseSetEntity>, plan: List<com.antigravity.ironlog.data.model.TemplateSetPlan>) =
        edit(before.first()) { all, s ->
            val rows = all.filter { it.exerciseName == s.exerciseName && it.exerciseOrder == s.exerciseOrder }
            if (plan.isEmpty() || rows.sortedBy { it.setNumber } != before || rows.any { it.isCompleted }) {
                notify("Sets changed. Review the exercise before building warmups.")
                return@edit
            }
            rows.forEach { dao.deleteSetById(it.id) }
            dao.insertSets(plan.mapIndexed { i, p ->
                s.copy(id = 0, setNumber = i + 1, weightKg = p.weightKg, reps = p.reps, tags = p.tags,
                    rpe = null, isPr = false, prMask = 0, prDelta = 0.0)
            })
        }

    fun backoff(set: ExerciseSetEntity, kg: Double, reps: Int?, count: Int?) = edit(set) { all, s ->
        val rows = all.filter { it.exerciseName == s.exerciseName }.sortedBy { it.setNumber }
        val remaining = rows.filter { !it.isCompleted && !it.isWarmup && it.setNumber > s.setNumber }
        if (com.antigravity.ironlog.util.SessionRules.backoffSource(rows) != s.id || set.weightKg != s.weightKg) return@edit
        val size = com.antigravity.ironlog.util.SessionRules.backoffCount(remaining.size, count)
        repeat(size) { i ->
            val old = remaining.getOrNull(i)
            val row = old ?: s.copy(id = 0, setNumber = rows.last().setNumber + i - remaining.size + 1,
                isCompleted = false, completedAtEpochMs = null, isPr = false, prMask = 0, prDelta = 0.0)
            val new = row.copy(weightKg = kg, reps = reps ?: row.reps, rpe = null, tags = ((old?.tags ?: 0) and 7.inv()) or LiftingMath.BACKOFF)
            if (old == null) dao.insertSet(new) else dao.updateSet(new)
        }
    }

    fun swap(set: ExerciseSetEntity, name: String, muscle: String) = edit(set) { all, s ->
        if (all.any { it.exerciseName.equals(name, true) }) { notify("Already in this workout"); return@edit }
        val rows = all.filter { it.exerciseName == s.exerciseName }
        if (rows.any { it.isCompleted }) { notify("Swap before completing a set."); return@edit }
        rows.forEach { row ->
            dao.updateSet(row.copy(exerciseName = name, muscleGroup = muscle,
                originalExercise = row.originalExercise ?: row.exerciseName, originalMuscle = row.originalMuscle ?: row.muscleGroup))
        }
    }

    fun link(set: ExerciseSetEntity, other: String?) = edit(set) { all, s ->
        val otherGroup = all.firstOrNull { it.exerciseName == other }?.supersetGroupId
        val group = if (other == null) null else s.supersetGroupId ?: otherGroup ?: UUID.randomUUID().toString()
        all.filter { it.exerciseName == s.exerciseName || it.exerciseName == other ||
            (otherGroup != null && it.supersetGroupId == otherGroup) ||
            (other == null && s.supersetGroupId != null && it.supersetGroupId == s.supersetGroupId)
        }.forEach { dao.updateSet(it.copy(supersetGroupId = group)) }
    }
}
