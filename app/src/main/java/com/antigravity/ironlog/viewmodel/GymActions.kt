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
    val ghosts = combine(active, history) { current, previous ->
        current?.let { LiftingMath.ghosts(it, previous) }.orEmpty()
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val celebrations = MutableSharedFlow<ExerciseSetEntity>(extraBufferCapacity = 8)

    suspend fun complete(id: Long, done: Boolean): ExerciseSetEntity? {
        val result = db.withTransaction {
            val current = dao.findSet(id) ?: return@withTransaction null
            if (current.isCompleted == done) return@withTransaction null
            val row = current.copy(isCompleted = done, completedAtEpochMs = if (done) System.currentTimeMillis() else null)
            saveRated(row)
        }
        if (result?.isPr == true) celebrations.tryEmit(result)
        return result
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

    fun nudge(set: ExerciseSetEntity, kg: Double = 0.0, reps: Int = 0) = edit(set) { _, s ->
        dao.updateSetTargets(s.id, (s.weightKg + kg).coerceAtLeast(0.0), (s.reps + reps).coerceIn(0,9999))
    }

    fun accept(set: ExerciseSetEntity, ghost: ExerciseSetEntity) = edit(set) { _, s ->
        dao.updateSet(s.copy(weightKg = ghost.weightKg, reps = ghost.reps, rpe = ghost.rpe))
    }

    fun setLoad(set: ExerciseSetEntity, kg: Double) = edit(set) { _, s -> dao.updateSetTargets(s.id, kg, s.reps) }
    fun rate(set: ExerciseSetEntity, rpe: Double?) = edit(set) { _, s -> saveRated(s.copy(rpe = rpe)) }

    fun tag(set: ExerciseSetEntity, bit: Int) = edit(set) { _, s ->
        var tags = s.tags xor bit
        if (tags and bit != 0 && bit in listOf(1,2,4)) tags = (tags and 7.inv()) or bit
        saveRated(s.copy(tags = tags))
    }

    fun warmup(set: ExerciseSetEntity) {
        val prefs = equipment.value
        scope.launch {
            val ramp = withContext(Dispatchers.Default) { LiftingMath.warmups(set.weightKg, prefs) }
            if (ramp.isEmpty()) { notify("Working load must exceed the bar weight."); return@launch }
            edit(set) { all, s ->
                val rows = all.filter { it.exerciseName == s.exerciseName }
                if (rows.any { it.isWarmup || it.isCompleted }) { notify("Generate warmups before logging this exercise."); return@edit }
                rows.forEach { dao.updateSet(it.copy(setNumber = it.setNumber + ramp.size)) }
                dao.insertSets(ramp.mapIndexed { i, (kg, reps) ->
                    s.copy(id = 0, setNumber = i + 1, weightKg = kg, reps = reps, tags = 1, rpe = null, isPr = false, prMask = 0, prDelta = 0.0)
                })
            }
        }
    }

    fun backoff(set: ExerciseSetEntity, kg: Double, reps: Int?, count: Int?) = edit(set) { all, s ->
        val rows = all.filter { it.exerciseName == s.exerciseName }.sortedBy { it.setNumber }
        val remaining = rows.filter { !it.isCompleted && !it.isWarmup && it.setNumber > s.setNumber }
        val size = count ?: remaining.size.coerceAtLeast(1)
        repeat(size) { i ->
            val old = remaining.getOrNull(i)
            val row = old ?: s.copy(id = 0, setNumber = rows.last().setNumber + i - remaining.size + 1,
                isCompleted = false, completedAtEpochMs = null, isPr = false, prMask = 0, prDelta = 0.0)
            val new = row.copy(weightKg = kg, reps = reps ?: row.reps, rpe = null, tags = LiftingMath.BACKOFF)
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
