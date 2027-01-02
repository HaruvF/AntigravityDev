package com.antigravity.ironlog.viewmodel

import androidx.room.withTransaction
import com.antigravity.ironlog.blocks.*
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.util.WorkoutPlans
import com.antigravity.ironlog.util.TrainingTools
import com.antigravity.ironlog.util.LiftingMath
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.UUID

class GymActions(internal val db: IronLogDatabase, private val scope: CoroutineScope,
    val active: StateFlow<WorkoutWithSets?>, val history: StateFlow<List<WorkoutWithSets>>,
    private val notify: (String) -> Unit) {
    private val dao = db.workoutDao()
    val equipment = dao.equipment().map { it ?: Equipment() }.stateIn(scope, SharingStarted.Eagerly, Equipment())
    val baseline=combine(history,equipment.map{it.formula}.distinctUntilChanged()){ workouts,formula ->
        TrainingTools.Baseline(workouts,formula)
    }.flowOn(Dispatchers.Default).stateIn(scope,SharingStarted.Eagerly,null)

    private val latestRoles = history.map { sessions ->
        val seen=mutableSetOf<Pair<String,Int>>()
        sessions.sortedByDescending { it.workout.finishedAtEpochMs }.mapNotNull { session ->
            val rows=session.sets.filter { it.isCompleted }.groupBy { it.exerciseName.trim().lowercase() to (it.tags and LiftingMath.COMPARISON) }
                .filterKeys { seen.add(it) }.values.flatten()
            if(rows.isEmpty()) null else session.copy(sets=rows)
        }
    }.flowOn(Dispatchers.Default)
    val ghosts = combine(active, latestRoles) { current, previous ->
        current?.let { LiftingMath.references(it, previous) }.orEmpty()
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyMap())

    data class Completion(val set: ExerciseSetEntity, val exerciseDone: Boolean, val workoutDone: Boolean)

    val finishRequest = MutableStateFlow<Long?>(null)
    val completions = MutableSharedFlow<Completion>(extraBufferCapacity = 8)

    suspend fun complete(id: Long, done: Boolean): ExerciseSetEntity? {
        val result = db.withTransaction {
            val current = dao.findSet(id) ?: return@withTransaction null
            if ((done && !current.validAttempt) || current.isCompleted == done || dao.activeById(current.workoutId) == null) return@withTransaction null
            val row = current.copy(isCompleted = done, completedAtEpochMs = if (done) System.currentTimeMillis() else null)
            val saved = saveRated(row)
            val remaining = if (done) dao.getWorkout(row.workoutId).sets.filterNot { it.isCompleted } else emptyList()
            Completion(saved, done && remaining.none { it.exerciseName == row.exerciseName }, done && remaining.isEmpty())
        }
        if (result != null && done) completions.emit(result)
        return result?.set
    }

    suspend fun editValues(id: Long, weight: Double, reps: Int) = db.withTransaction {
        dao.findSet(id)?.takeIf { dao.activeById(it.workoutId) != null }?.let { saveRated(it.copy(weightKg = weight, reps = reps, blockTarget=it.targetInfo()?.copy(edited=true,suggestion=null)?.encode(), manualTarget = true,tags=it.tags and TrainingTools.GENERATED.inv())) }
    }

    suspend fun rateFinished(id: Long, rpe: Double) = db.withTransaction {
        dao.findSet(id)?.let { saveRated(it.copy(rpe = rpe)) }
    }

    private suspend fun saveRated(row: ExerciseSetEntity): ExerciseSetEntity {
        val saved = row.copy(isPr = false, prMask = 0, prDelta = 0.0)
        val wasDone = dao.findSet(row.id)?.isCompleted == true
        dao.updateSet(saved)
        if (!row.isCompleted && !wasDone) return saved
        val base=baseline.value
        val live=dao.activeById(row.workoutId)
        if(base==null || live==null || base.history!==history.value || base.history.isEmpty() ||
            base.formula!=equipment.value.formula || base.history.first().workout.startedAtEpochMs>live.startedAtEpochMs) {
            dao.refreshRecords(row.workoutId, row.exerciseName)
        } else {
            val index=base.fork(row.exerciseName)
            val name=com.antigravity.ironlog.util.StatsCalculator.profileKey(row.exerciseName)
            dao.getSetsForWorkout(row.workoutId).filter { it.isCompleted &&
                com.antigravity.ironlog.util.StatsCalculator.profileKey(it.exerciseName)==name }
                .sortedWith(TrainingTools.Baseline.order).forEach {
                    val rated=index.rate(it)
                    if(rated!=it)dao.updateSet(rated)
                }
        }
        return dao.findSet(row.id) ?: saved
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

    fun applyRemaining(row:ExerciseSetEntity)=edit(row){all,current->
        if(current!=row || current.isCompleted || current.weightKg !in .001..500.0)return@edit
        all.filter{canApplyWeight(current,it)}.forEach{
            dao.updateSet(it.copy(weightKg=current.weightKg,manualTarget=true,
                blockTarget=it.targetInfo()?.copy(edited=true,suggestion=null)?.encode()))
        }
    }

    fun acceptBlockLoad(row:ExerciseSetEntity)=edit(row){all,current->
        if(row!=current || current.isCompleted)return@edit
        val target=current.targetInfo()?:return@edit
        if(target.detail.isNotBlank() && target.suggestion!=null){
            all.filter{it.exerciseName==row.exerciseName && !it.isCompleted}.forEach{s->
                val info=s.targetInfo()?:return@forEach
                val value=info.suggestion?:return@forEach
                if(info.order==target.order && !info.edited && info.detail==target.detail && value in .001..500.0 && s.weightKg==info.plannedKg)
                    dao.updateSet(s.copy(weightKg=value,blockTarget=info.copy(plannedKg=value,suggestion=null).encode()))
            }
            return@edit
        }
        val kg=target.suggestion?:return@edit
        val reps=target.offerReps?:target.plannedReps
        if(!kg.isFinite() || kg !in 0.0..500.0 || reps !in 1..100)return@edit
        all.filter{it.exerciseName==row.exerciseName && it.blockTarget==current.blockTarget &&
            it.tags and 95==target.role && !it.isCompleted && it.weightKg==current.weightKg && it.reps==current.reps}.forEach{
            dao.updateSet(it.copy(weightKg=kg,reps=reps,targetReps=reps,blockTarget=target.copy(plannedKg=kg,plannedReps=reps,suggestion=null,offerReps=null).encode()))
        }
    }

    fun addAttempt(set:ExerciseSetEntity,load:Double)=edit(set){all,current->
        val offer=extraAttempt(all,equipment.value)?:return@edit
        if(offer.first!=current || offer.second!=load)return@edit
        val n=all.count{it.targetInfo()?.test==true}+1
        val t=current.targetInfo()!!.copy(order="test$n",text="Attempt $n · optional single",plannedKg=load)
        dao.insertSet(ExerciseSetEntity(workoutId=current.workoutId,exerciseName=current.exerciseName,
            muscleGroup=current.muscleGroup,setNumber=current.setNumber+1,exerciseOrder=current.exerciseOrder,
            weightKg=load,reps=1,targetReps=1,tags=LiftingMath.TOP,manualTarget=true,blockTarget=t.encode()))
    }

    fun duplicate(set:ExerciseSetEntity, prefs:android.content.SharedPreferences) = edit(set){all,current->
        val last=all.filter {it.exerciseName==current.exerciseName}.maxByOrNull {it.setNumber} ?: return@edit
        if(last.id!=current.id) return@edit
        val weight=last.intent?.let { runCatching { org.json.JSONObject(it).getDouble("load") }.getOrNull() } ?: last.weightKg
        val fresh=dao.insertSet(last.copy(id=0,setNumber=last.setNumber+1,weightKg=weight,
            reps=last.prescription ?: 0,targetReps=last.prescription,manualTarget=true,notes="",intent=null,blockTarget=last.withoutOffer(),
            tags=last.tags and LiftingMath.COMPARISON,isCompleted=false,completedAtEpochMs=null,
            rpe=null,isPr=false,prMask=0,prDelta=0.0))
        val seconds=prefs.getInt("${last.workoutId}:${last.id}",0)
        if(seconds in 5..600) prefs.edit().putInt("${last.workoutId}:$fresh",seconds).apply()
    }

    fun accept(set: ExerciseSetEntity, ghost: ExerciseSetEntity) = edit(set) { _, s ->
        if (!s.isCompleted && s.manualTarget == false && s == set && ghost.isCompleted &&
            ghost.exerciseName.equals(s.exerciseName,true) && ((ghost.tags xor s.tags) and LiftingMath.COMPARISON) == 0 &&
            ghost.reps > 0 && ghost.weightKg.isFinite() && ghost.weightKg >= 0)
            dao.updateSet(WorkoutPlans.accept(s, ghost).copy(manualTarget = true))
    }

    fun saveNotes(id: Long, notes: String) {
        scope.launch { dao.saveSessionNotes(id, notes) }
    }

    fun rate(set: ExerciseSetEntity, rpe: Double?) = edit(set) { _, s -> saveRated(s.copy(rpe = rpe)) }

    fun tag(set: ExerciseSetEntity, bit: Int) = edit(set) { _, s ->
        val tags = if (bit in listOf(1,2,4,LiftingMath.DROP)) {
            val previous = if (s.tags and LiftingMath.DROP != 0) LiftingMath.DROP else s.tags and 7
            val selected = when {
                previous == bit -> 0
                bit == LiftingMath.DROP -> LiftingMath.DROP or LiftingMath.BACKOFF
                else -> bit
            }
            (s.tags and LiftingMath.ROLE.inv()) or selected
        } else s.tags xor bit
        val setDefault = bit == LiftingMath.TOP && tags and bit != 0 && !s.isCompleted && s.reps <= 0
        saveRated(s.copy(blockTarget=s.withoutOffer(),tags = tags and TrainingTools.GENERATED.inv(), manualTarget = true, reps = if (setDefault) 5 else s.reps))
    }

    fun warmup(before:List<ExerciseSetEntity>,plan:List<Pair<Double,Int>>) =
        edit(before.first()) { all,s ->
            val rows=all.filter { it.exerciseName==s.exerciseName && it.exerciseOrder==s.exerciseOrder }.sortedBy { it.setNumber }
            if(rows!=before){notify("Sets changed. Review warmups again.");return@edit}
            val keep=rows.filterNot(TrainingTools::generated)
            val work=keep.firstOrNull { !it.isWarmup && !it.isCompleted } ?: return@edit
            val index=keep.indexOf(work)
            if(keep.drop(index).any { it.isCompleted } || plan.any { it.first<=0 || it.first>=work.weightKg || it.second !in 1..20 })return@edit
            rows.filter(TrainingTools::generated).forEach { dao.deleteSetById(it.id) }
            val added=plan.mapIndexed { i,(kg,reps)-> work.copy(id=0,weightKg=kg,reps=reps,targetReps=reps,manualTarget=true,
                blockTarget=work.blockTarget?.let{BlockTarget("warm$i","Warmup · $reps reps",90,false,kg,reps,1).encode()},
                tags=LiftingMath.WARMUP or TrainingTools.GENERATED,rpe=null,isPr=false,prMask=0,prDelta=0.0,completedAtEpochMs=null) }
            (keep.take(index)+added+keep.drop(index)).forEachIndexed { i,row->
                if(row.id==0L)dao.insertSet(row.copy(setNumber=i+1))
                else if(!row.isCompleted && row.setNumber!=i+1)dao.updateSet(row.copy(setNumber=i+1))
            }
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
            val new = row.copy(manualTarget = true, weightKg = kg, reps = reps ?: row.reps, targetReps = reps ?: row.reps, rpe = null, tags = ((old?.tags ?: 0) and LiftingMath.ROLE.inv()) or LiftingMath.BACKOFF)
            if (old == null) dao.insertSet(new) else dao.updateSet(new)
        }
    }

    val futureSwap=MutableStateFlow<FutureSwap?>(null)
    fun swap(set: ExerciseSetEntity, name: String, muscle: String) = scope.launch {
        futureSwap.value=null
        replacePending(set, name, muscle)?.let{notify(it);return@launch}
        futureSwap.value=withContext(Dispatchers.IO){db.futureSwap(set,name,java.time.LocalDate.now().toString())}
    }

    fun applyFuture(request:FutureSwap,tokens:Set<String>){
        if(!futureSwap.compareAndSet(request,null) || tokens.isEmpty())return
        scope.launch {
            try{
                withContext(Dispatchers.IO){db.applyFutureSwap(request,tokens,history.value)}
                notify("Updated "+tokens.size+" upcoming workouts")
            }catch(ex:IllegalArgumentException){notify(ex.message?:"Schedule changed. Review in Calendar.")}
        }
    }

    internal suspend fun replacePending(set: ExerciseSetEntity, name: String, muscle: String): String? =
        db.withTransaction {
            val session = dao.getWorkout(set.workoutId)
            val anchor = session.sets.firstOrNull { it.id == set.id }
            if (session.workout.finishedAtEpochMs != null || anchor?.exerciseName != set.exerciseName)
                return@withTransaction "Exercise changed. Reopen the picker."
            if (session.sets.any { it.exerciseName.equals(name, true) }) return@withTransaction "Already in this workout"
            val pending = session.sets.filter { !it.isCompleted && it.exerciseName == set.exerciseName }
            if (pending.isEmpty()) return@withTransaction "No remaining sets"
            val entry = dao.getExerciseCatalogOnce().firstOrNull { it.name.equals(name, true) }
                ?: ExerciseCatalogEntity(name=name, muscleGroup=muscle, equipment="custom", isCustom=true)
                    .also { dao.upsertCatalogExercise(it) }
            val past = dao.replacementHistory(entry.name)
            val generated=pending.filter{TrainingTools.generated(it) && it.blockTarget!=null}
            if(generated.size==pending.size)return@withTransaction "No remaining working sets"
            generated.forEach{dao.deleteSetById(it.id)}
            WorkoutPlans.replace(pending-generated.toSet(), entry.name, entry.muscleGroup, past).forEachIndexed{i,row->
                dao.updateSet(if(generated.isEmpty())row else row.copy(setNumber=i+1))
            }
            null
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

internal fun canApplyWeight(source:ExerciseSetEntity,next:ExerciseSetEntity):Boolean {
    if(source.workoutId!=next.workoutId || source.exerciseName!=next.exerciseName || next.setNumber<=source.setNumber ||
        source.isCompleted || next.isCompleted || source.tags and 95!=0 || next.tags and 95!=0 ||
        source.weightKg !in .001..500.0 || source.weightKg==next.weightKg)return false
    val p=source.targetInfo()
    val q=next.targetInfo()
    if(p==null)return q==null && next.manualTarget==false
    return q!=null && p.order==q.order && !q.edited && q.plannedKg==next.weightKg &&
        p.plannedKg==q.plannedKg && q.plannedReps==next.reps && !q.test
}
