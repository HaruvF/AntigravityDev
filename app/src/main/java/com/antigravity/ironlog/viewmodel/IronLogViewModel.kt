package com.antigravity.ironlog.viewmodel

import android.app.Application
import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.antigravity.ironlog.IronLogApplication
import com.antigravity.ironlog.data.WorkoutRepository
import com.antigravity.ironlog.data.health.HealthConnectManager
import com.antigravity.ironlog.data.health.HealthStepsSnapshot
import com.antigravity.ironlog.data.local.BodyMeasurementEntity
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.ScheduledWorkoutEntity
import com.antigravity.ironlog.data.local.WeightLogEntity
import com.antigravity.ironlog.data.local.WorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutTemplateWithExercises
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.CalorieGoalMode
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.TemplateExerciseDraft
import com.antigravity.ironlog.data.model.ThemeMode
import com.antigravity.ironlog.data.model.UserPreferences
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.data.preferences.UserPreferencesRepository
import com.antigravity.ironlog.util.AchievementItem
import com.antigravity.ironlog.util.AchievementsEngine
import com.antigravity.ironlog.blocks.*
import kotlinx.coroutines.flow.update
import com.antigravity.ironlog.util.AchievementsOverview
import com.antigravity.ironlog.util.BodyMetricsCalculator
import com.antigravity.ironlog.util.CoachChatContext
import com.antigravity.ironlog.util.CoachChatEngine
import com.antigravity.ironlog.util.CoachChatMessage
import com.antigravity.ironlog.util.CoachWorkoutBlueprint
import com.antigravity.ironlog.util.DailyMaintenanceSummary
import com.antigravity.ironlog.util.WorkoutPlans
import com.antigravity.ironlog.util.RestActions
import com.antigravity.ironlog.util.WorkoutReminder
import com.antigravity.ironlog.util.SessionRules
import com.antigravity.ironlog.util.OutlierFilter
import com.antigravity.ironlog.util.OverloadSuggestion
import com.antigravity.ironlog.util.ProgressiveOverloadEngine
import com.antigravity.ironlog.util.StatsCalculator
import com.antigravity.ironlog.util.SuggestionActionType
import com.antigravity.ironlog.util.WeeklySummaryCalculator
import com.antigravity.ironlog.util.WeeklySummaryReport
import com.antigravity.ironlog.util.WorkoutCalendarHelper
import com.antigravity.ironlog.util.WorkoutNotificationManager
import com.antigravity.ironlog.util.WorkoutStatsSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

data class NewMonthCalendarPromptData(
    val sourceMonth: YearMonth,
    val targetMonth: YearMonth,
    val sourceWorkoutCount: Int
)

data class PostWorkoutSummaryData(
    val finishedWorkout: WorkoutWithSets,
    val durationSeconds: Long,
    val completedSetsCount: Int,
    val totalVolumeKg: Double,
    val prsHitCount: Int,
    val workoutsThisWeek: Int,
    val weeklyGoal: Int,
    val workoutsRemainingThisWeek: Int,
    val hardestSet: ExerciseSetEntity?,
    val reviews:List<Review> = emptyList(),
    val wasFromTemplate: Boolean
)

class IronLogViewModel(
    application: Application,
    private val repository: WorkoutRepository,
    private val preferencesRepository: UserPreferencesRepository,
    val healthConnectManager: HealthConnectManager
) : AndroidViewModel(application) {

    val activeWorkout: StateFlow<WorkoutWithSets?> = repository.activeWorkout
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val completedWorkouts: StateFlow<List<WorkoutWithSets>> = repository.completedWorkouts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val previousPlans = completedWorkouts.map { WorkoutPlans.history(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val exerciseCatalog: StateFlow<List<ExerciseCatalogEntity>> = repository.exerciseCatalog
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val catalogLookup: StateFlow<Map<String, ExerciseCatalogEntity>> = exerciseCatalog
        .map { catalog -> catalog.associateBy { it.name.lowercase(Locale.US) } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val workoutTemplates: StateFlow<List<WorkoutTemplateWithExercises>> = repository.workoutTemplates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scheduledWorkouts: StateFlow<List<ScheduledWorkoutEntity>> = repository.scheduledWorkouts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hasCompletedWorkoutToday: StateFlow<Boolean> = completedWorkouts
        .map { workouts -> WorkoutCalendarHelper.hasCompletedWorkoutOnDate(workouts) }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val bodyMeasurements: StateFlow<List<BodyMeasurementEntity>> = repository.bodyMeasurements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weightLogs: StateFlow<List<WeightLogEntity>> = repository.weightLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            UserPreferences(themeMode = preferencesRepository.getCachedThemeModeSync())
        )

    private val _postWorkoutSummary = MutableStateFlow<PostWorkoutSummaryData?>(null)
    val postWorkoutSummary: StateFlow<PostWorkoutSummaryData?> = _postWorkoutSummary.asStateFlow()

    private val _pendingSaveAsTemplateWorkout = MutableStateFlow<WorkoutWithSets?>(null)
    val pendingSaveAsTemplateWorkout: StateFlow<WorkoutWithSets?> = _pendingSaveAsTemplateWorkout.asStateFlow()

    private val _activeWeeklySummary = MutableStateFlow<WeeklySummaryReport?>(null)
    val activeWeeklySummary: StateFlow<WeeklySummaryReport?> = _activeWeeklySummary.asStateFlow()

    private val _pendingNewMonthCalendarCopy = MutableStateFlow<NewMonthCalendarPromptData?>(null)
    val pendingNewMonthCalendarCopy: StateFlow<NewMonthCalendarPromptData?> = _pendingNewMonthCalendarCopy.asStateFlow()


    private val _healthSteps = MutableStateFlow(HealthStepsSnapshot())
    val healthSteps: StateFlow<HealthStepsSnapshot> = _healthSteps.asStateFlow()

    private val _isSyncingDb = MutableStateFlow(false)
    val isSyncingDb: StateFlow<Boolean> = _isSyncingDb.asStateFlow()

    val outlierSetIds: StateFlow<Set<Long>> = completedWorkouts
        .map { workouts -> OutlierFilter.findOutlierSets(workouts).map { it.id }.toSet() }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val database = getApplication<com.antigravity.ironlog.IronLogApplication>().database
    val gym = GymActions(database, viewModelScope, activeWorkout, completedWorkouts) { _snackbarMessages.tryEmit(it) }

    val stats: StateFlow<WorkoutStatsSummary> = combine(
        completedWorkouts,
        catalogLookup,
        preferences.map { it.prTimeRange }.distinctUntilChanged(),
        gym.equipment.map { it.formula }.distinctUntilChanged()
    ) { workouts, lookup, prRange, formula ->
        StatsCalculator.calculate(
            completedWorkouts = workouts,
            catalogLookup = lookup,
            prTimeRange = prRange,
            formulaPreference = formula
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            StatsCalculator.calculate(emptyList())
        )

    private val pendingTrophies = MutableStateFlow<List<AchievementItem>>(emptyList())
    val trophyQueue = pendingTrophies.asStateFlow()
    fun dismissTrophy(id: String) = pendingTrophies.update { queue -> queue.filterNot { it.id == id } }

    val achievements: StateFlow<AchievementsOverview> = combine(
        repository.completedWorkouts,
        preferencesRepository.preferencesFlow.distinctUntilChanged(),
        healthSteps,
        repository.weightLogs
    ) { workouts, prefs, health, wLogs ->
        val stepsToday = health.syncedStepsToday?.takeIf { it > 0 } ?: prefs.manualStepsToday
        val overview = AchievementsEngine.evaluate(
            completedWorkouts = workouts,
            weeklyGoal = prefs.weeklyWorkoutGoal,
            weightUnit = prefs.weightUnit,
            stepsToday = stepsToday,
            weightLogs = wLogs,
            goalMode = prefs.calorieGoalMode
        )
        val (dates, fresh) = preferencesRepository.recordTrophies(
            overview.items.filter { it.isUnlocked }.associate { it.id to it.acquiredAt })
        val updated = overview.withTrophyDates(dates)
        if (fresh.isNotEmpty()) pendingTrophies.update { queue ->
            queue + updated.items.filter { it.id in fresh }.sortedByDescending { it.tier.rank }
        }
        updated
    }.flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            AchievementsEngine.evaluate(emptyList(), weeklyGoal = 4)
        )

    private val weighIns = combine(bodyMeasurements, weightLogs) { measurements, logs ->
        measurements.map { it.recordedAtEpochMs to it.weightKg } + logs.map { it.recordedAtEpochMs to it.weightKg }
    }
    private val blockPrefs=application.getSharedPreferences("training_views",0)
    private val goal=MutableStateFlow(blockPrefs.getString("blockGoal","automatic").orEmpty())
    private val goalListener=android.content.SharedPreferences.OnSharedPreferenceChangeListener{p,key->
        if(key==null || key=="blockGoal")goal.value=p.getString("blockGoal","automatic").orEmpty()
    }
    init { blockPrefs.registerOnSharedPreferenceChangeListener(goalListener) }
    override fun onCleared(){
        blockPrefs.unregisterOnSharedPreferenceChangeListener(goalListener)
        super.onCleared()
    }
    private val baseCoach = combine(
        completedWorkouts, catalogLookup, gym.equipment, weighIns,
        preferences.map { it.weightUnit to it.calorieGoalMode }.distinctUntilChanged()
    ) { workouts, lookup, equipment, weights, settings ->
        ProgressiveOverloadEngine.generateSuggestions(workouts.filterNot{it.workout.programmed()}, lookup, settings.first,
            equipment = equipment, weights = weights, cutting = settings.second.deltaKcal < 0)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val localDay=kotlinx.coroutines.flow.flow {
        while(true){emit(LocalDate.now());kotlinx.coroutines.delay(60000)}
    }.distinctUntilChanged()
    private val due=combine(database.workoutDao().blocks(),localDay,scheduledWorkouts,completedWorkouts){records,day,manual,history->
        val b=records.firstOrNull{it.status=="active"}?.decode()
        val s=b?.day(day)
        if(b==null || s==null || manual.any{it.dateIso==s.date} || history.any{it.workout.exchangeId==b.link(s)})null
        else Triple(b,s,history)
    }
    private val planned=combine(due,preferences.map{it.weightUnit}.distinctUntilChanged(),gym.equipment){today,unit,e->
        today?.let{BlockCoach.scheduled(it.first,it.second,unit,it.third,e)}
    }.flowOn(Dispatchers.Default)
    val overloadSuggestions=combine(baseCoach,goal,activeWorkout.map{it?.workout?.exchangeId to it?.workout?.id}.distinctUntilChanged(),planned){items,mode,session,targets->
        when{
            session.first?.startsWith("block:")==true->emptyList()
            session.second==null && targets!=null->targets
            else->items.map{BlockCoach.outside(mode,it)}
        }
    }.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())

    private val _isRefreshingSteps = MutableStateFlow(false)
    val isRefreshingSteps: StateFlow<Boolean> = _isRefreshingSteps.asStateFlow()

    val dailyMaintenance: StateFlow<DailyMaintenanceSummary> = combine(
        bodyMeasurements,
        weightLogs,
        healthSteps,
        preferences.map {
            Triple(it.manualStepsToday, it.calorieGoalMode, it.customCalorieDelta)
        }.distinctUntilChanged(),
        completedWorkouts
    ) { measurements, wLogs, health, (manualSteps, goalMode, customDelta), workouts ->
        val latestBio = measurements.firstOrNull()
        val latestWeightLog = wLogs.firstOrNull()
        val weightKg = when {
            latestWeightLog != null && latestBio != null ->
                if (latestWeightLog.recordedAtEpochMs >= latestBio.recordedAtEpochMs) {
                    latestWeightLog.weightKg
                } else {
                    latestBio.weightKg
                }
            latestWeightLog != null -> latestWeightLog.weightKg
            latestBio != null -> latestBio.weightKg
            else -> 75.0
        }
        val heightCm = latestBio?.heightCm ?: 178.0
        val age = latestBio?.age ?: 28
        val isFemale = latestBio?.isFemale ?: false
        // Dynamically scale Lean Body Mass with the latest reported weight so BMR & TDEE update immediately!
        val effectiveLbm = latestBio?.estimatedBodyFatPct?.let { bf ->
            weightKg * (1.0 - bf.coerceIn(3.0, 60.0) / 100.0)
        }
        val stepsToday = health.syncedStepsToday?.takeIf { it > 0 } ?: manualSteps
        val lookup = catalogLookup.value

        BodyMetricsCalculator.calculateDailyMaintenance(
            weightKg = weightKg,
            heightCm = heightCm,
            age = age,
            isFemale = isFemale,
            leanBodyMassKg = effectiveLbm,
            stepsToday = stepsToday,
            completedWorkouts = workouts,
            catalogLookup = lookup,
            goalMode = goalMode,
            customDelta = customDelta
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            BodyMetricsCalculator.calculateDailyMaintenance(
                weightKg = 75.0,
                heightCm = 178.0,
                age = 28,
                isFemale = false,
                leanBodyMassKg = null,
                stepsToday = 6500,
                completedWorkouts = emptyList(),
                catalogLookup = emptyMap()
            )
        )

    private val archive = com.antigravity.ironlog.data.backup.DatabaseArchive(database, application)
    val restTimerController = RestTimerController(
        persist = { state ->
            activeWorkout.value?.workout?.id?.let { id ->
                viewModelScope.launch {
                    database.workoutDao().saveRest(id, state.endsAt, state.totalSeconds,
                        if (state.isRunning) 0 else state.remainingSeconds, state.anchorSetId)
                    RestActions.schedule(getApplication(), id, state.endsAt)
                    activeWorkout.value?.takeIf { it.workout.id == id }?.let { WorkoutReminder.observe(getApplication(), it, edited = true) }
                }
            }
        },
        scope = viewModelScope,
        onTimerFinished = {
            vibrateRestFinished()
            activeWorkout.value?.workout?.id?.let { id ->
                viewModelScope.launch { RestActions.handle(getApplication(), RestActions.EXPIRE, id) }
            }
            _snackbarMessages.tryEmit("LET'S GOOO!! 🔥 REST OVER — GET UNDER THE BAR")
        }
    )

    val restTimerState: StateFlow<RestTimerState> = restTimerController.state

    init {
        WorkoutNotificationManager.ensureChannels(getApplication())
        // Recheck an open session after restore, history edits, imports or a formula change.
        viewModelScope.launch(Dispatchers.IO) {
            combine(completedWorkouts, gym.equipment.map { it.formula }.distinctUntilChanged(),
                activeWorkout.map { it?.workout?.id }.distinctUntilChanged()) { _, _, id -> id }
                .collect { id -> if (id != null) database.workoutDao().refreshActiveRecords(id) }
        }
        viewModelScope.launch(Dispatchers.IO) {
            // Observe Room directly so the StateFlow's initial null cannot clear a restored alarm.
            repository.activeWorkout.distinctUntilChangedBy { it?.let(SessionRules::activityKey) }
                .collect { WorkoutReminder.observe(getApplication(), it) }
        }
        viewModelScope.launch(Dispatchers.Default) {
            repository.ensureSeeded()
            viewModelScope.launch(Dispatchers.IO){
                val files=BlockFiles{getApplication<Application>().assets.open("blocks/$it").bufferedReader().use{r->r.readText()}}
                database.workoutDao().blocks().collect{records->
                    records.firstOrNull{it.status=="active" || it.status=="paused"}?.let{record->
                        try{database.upgradeStrengthBlock(record.id,LocalDate.now(),files)}
                        catch(ex:Exception){
                            if(ex is kotlinx.coroutines.CancellationException)throw ex
                            _snackbarMessages.emit("Block kept unchanged · check the final week")
                        }
                    }
                }
            }
            refreshHealthSteps(showFeedback = false)
            delay(900L)
            checkAndTriggerWeeklySummaryIfDue()
            checkNewMonthCalendarCopyIfDue()
        }
        viewModelScope.launch {
            activeWorkout.map { it?.workout }.distinctUntilChanged().collectLatest { w ->
                if (w != null && setRest.getLong("session",-1L) != w.id)
                    setRest.edit().clear().putLong("session",w.id).apply()
                restTimerController.restore(w?.restEndsAt, w?.restTotal ?: 0, w?.restPaused ?: 0, w?.restAnchor)
                if (w?.restEndsAt != null) RestActions.schedule(getApplication(), w.id, w.restEndsAt)
            }
        }
        viewModelScope.launch {
            var lastNotifiedSets = activeWorkout.value?.sets
            // Clearing the expired deadline alone must not dismiss the new completion alert.
            activeWorkout.map { it?.sets to it?.workout?.restAnchor }.distinctUntilChanged().collect { (sets, anchor) ->
                if (anchor == null && sets != null && sets == lastNotifiedSets) return@collect
                lastNotifiedSets = sets
                WorkoutNotificationManager.dismissRestDone(getApplication())
            }
        }
        // Android advances the chronometer itself, but progress is a snapshot.
        // Follow the existing deadline ticker, including theme changes mid-rest.
        viewModelScope.launch(Dispatchers.Default) {
            val appearance = preferences.map { it.weightUnit to it.themeMode }.distinctUntilChanged()
            combine(activeWorkout, restTimerState, appearance) { session, timer, style ->
                Triple(session, timer, style)
            }.distinctUntilChanged().collect { (session, timer, style) ->
                if (!timer.isRunning || timer.endsAt != null) {
                    WorkoutNotificationManager.updateActiveWorkoutNotification(
                        getApplication(), session, timer, style.first, style.second
                    )
                }
            }
        }
    }

    private fun latestUserWeightKg(): Double {
        val latestBio = bodyMeasurements.value.firstOrNull()
        val latestWeightLog = weightLogs.value.firstOrNull()
        return when {
            latestWeightLog != null && latestBio != null ->
                if (latestWeightLog.recordedAtEpochMs >= latestBio.recordedAtEpochMs) latestWeightLog.weightKg else latestBio.weightKg
            latestWeightLog != null -> latestWeightLog.weightKg
            latestBio != null -> latestBio.weightKg
            else -> 75.0
        }
    }

    private fun buildWeeklySummaryReport(): WeeklySummaryReport {
        val prefs = preferences.value
        val stepsToday = healthSteps.value.syncedStepsToday?.takeIf { it > 0 } ?: prefs.manualStepsToday
        val lookup = exerciseCatalog.value.associateBy { it.name.lowercase(Locale.US) }
        return WeeklySummaryCalculator.calculate(
            completedWorkouts = completedWorkouts.value,
            weeklyGoal = prefs.weeklyWorkoutGoal,
            userWeightKg = latestUserWeightKg(),
            dailyStepsEstimate = stepsToday,
            catalogLookup = lookup
        )
    }

    private fun checkAndTriggerWeeklySummaryIfDue() {
        val prefs = preferences.value
        if (WeeklySummaryCalculator.shouldAutoShowWeeklySummary(
                preferredDayOfWeek = prefs.weeklySummaryDayOfWeek,
                lastShownIsoWeek = prefs.lastWeeklySummaryIsoWeek
            )
        ) {
            _activeWeeklySummary.value = buildWeeklySummaryReport()
        }
    }

    private fun checkNewMonthCalendarCopyIfDue() {
        val currentMonth = YearMonth.now()
        val previousMonth = currentMonth.minusMonths(1)
        val prefs = preferences.value
        if (prefs.lastCalendarMonthPrompted == currentMonth.toString()) return
        val scheduled = scheduledWorkouts.value
        val prevCount = WorkoutCalendarHelper.countInMonth(scheduled, previousMonth)
        val currCount = WorkoutCalendarHelper.countInMonth(scheduled, currentMonth)
        if (prevCount > 0 && currCount == 0) {
            _pendingNewMonthCalendarCopy.value = NewMonthCalendarPromptData(
                sourceMonth = previousMonth,
                targetMonth = currentMonth,
                sourceWorkoutCount = prevCount
            )
        }
    }

    private suspend fun copyFree(entries:List<ScheduledWorkoutEntity>):Boolean {
        val rule=com.antigravity.ironlog.util.Rotation.decode(blockPrefs.getString("rotation","").orEmpty())
        val saved=database.withTransaction {
            val dao=database.workoutDao()
            val block=dao.runningBlock()?.let{dao.block(it)?.decode()}
            val busy=dao.manualDates().toSet()
            if(!canCopyCalendar(entries,busy,block,rule))false
            else { dao.upsertScheduledWorkouts(entries);true }
        }
        if(!saved)_snackbarMessages.emit("Calendar conflict · no dates copied")
        return saved
    }

    private suspend fun reviewBlock(w:WorkoutWithSets):List<Review> = withContext(Dispatchers.IO){
        val link=w.workout.exchangeId?.takeIf{it.startsWith("block:")}?:return@withContext emptyList()
        val dao=database.workoutDao()
        val old=dao.block(link.split(':')[1])?.decode()?:return@withContext emptyList()
        val today=LocalDate.now().toString()
        val gear=dao.equipment().first()?:com.antigravity.ironlog.data.local.Equipment()
        val protected=dao.linkedDays().toSet()+old.protectedLinks(dao.manualDates())
        val b=old.calibrate(w,today,protected,gear).adaptTest(w,today,protected,gear)
        val result=b.review(link,(completedWorkouts.value.filter{it.workout.id!=w.workout.id}+w),
            gear,today,protected)
        val revised=result.firstOrNull()?.block?:b
        if(revised!=old)database.savePlan(old,revised)
        result
    }

    fun respond(review:Review,commit:Boolean){
        viewModelScope.launch {
            val summary=_postWorkoutSummary.value?:return@launch
            val old=review.block
            val a=review.change
            try {
                val next=withContext(Dispatchers.IO){
                    val dao=database.workoutDao()
                    val protected=dao.linkedDays().toSet()+old.protectedLinks(dao.manualDates())
                    val e=dao.equipment().first()?:com.antigravity.ironlog.data.local.Equipment()
                    val updated=when {
                        !commit->old.copy(adjustments=old.adjustments+a.copy(heavy=a.heavy?.copy(accepted=false),after=a.before,reason="Dismissed · "+a.reason,changes=emptyList()))
                        review.applied->old.revert(a,maxOf(LocalDate.now().toString(),a.date),protected,e)
                        else->old.applyAdjustment(a,protected,e)
                    }
                    database.savePlan(old,updated)
                    updated
                }
                if(_postWorkoutSummary.value==summary)_postWorkoutSummary.value=summary.copy(
                    reviews=summary.reviews.filterNot{it==review}.map{it.copy(block=next)})
            }catch(ex:IllegalArgumentException){_snackbarMessages.emit(ex.message?:"Reopen block management")}
        }
    }

    fun confirmCopyPreviousMonthCalendar() {
        val prompt = _pendingNewMonthCalendarCopy.value ?: return
        _pendingNewMonthCalendarCopy.value = null
        viewModelScope.launch {
            val copied = WorkoutCalendarHelper.buildCopiedMonthSchedule(
                scheduledWorkouts = scheduledWorkouts.value,
                sourceMonth = prompt.sourceMonth,
                targetMonth = prompt.targetMonth
            )
            if(!copyFree(copied))return@launch
            preferencesRepository.markCalendarMonthPrompted(prompt.targetMonth.toString())
            _snackbarMessages.emit("Copied ${copied.size} workouts into ${prompt.targetMonth.month.name.lowercase().replaceFirstChar { it.uppercase() }}!")
        }
    }

    fun dismissNewMonthCalendarPrompt() {
        val prompt = _pendingNewMonthCalendarCopy.value
        _pendingNewMonthCalendarCopy.value = null
        if (prompt != null) {
            viewModelScope.launch {
                preferencesRepository.markCalendarMonthPrompted(prompt.targetMonth.toString())
            }
        }
    }

    fun openWeeklySummaryNow() {
        _activeWeeklySummary.value = buildWeeklySummaryReport()
    }

    fun dismissWeeklySummary() {
        val current = _activeWeeklySummary.value
        _activeWeeklySummary.value = null
        if (current != null) {
            viewModelScope.launch {
                preferencesRepository.markWeeklySummaryShown(current.isoWeekKey)
            }
        }
    }

    fun setWeeklySummaryDayOfWeek(dayIso: Int) {
        viewModelScope.launch {
            preferencesRepository.setWeeklySummaryDayOfWeek(dayIso)
        }
    }

    fun scheduleTemplateForDate(dateIso: String, templateId: Long) {
        viewModelScope.launch {
            repository.scheduleTemplateForDate(dateIso, templateId)
            _snackbarMessages.emit("Workout scheduled for $dateIso")
        }
    }

    fun scheduleTemplateWithRepeat(
        startDateIso: String,
        templateId: Long,
        intervalDays: Int,
        repeatForWholeMonth: Boolean
    ) {
        val startDate = runCatching { LocalDate.parse(startDateIso) }.getOrNull() ?: return
        viewModelScope.launch {
            val extraDates = WorkoutCalendarHelper.buildRepeatDates(
                startDate = startDate,
                intervalDays = intervalDays,
                repeatForWholeMonth = repeatForWholeMonth
            )
            val entries = extraDates.map { d ->
                ScheduledWorkoutEntity(dateIso = d.toString(), templateId = templateId)
            }
            if(!copyFree(entries))return@launch
            val msg = if (repeatForWholeMonth) {
                "Added ${entries.size} repeat date${if (entries.size == 1) "" else "s"} every $intervalDays days this month!"
            } else {
                "Also scheduled in +$intervalDays days (${extraDates.firstOrNull()})"
            }
            _snackbarMessages.emit(msg)
        }
    }

    fun copyCurrentWeekToNextWeek() {
        viewModelScope.launch {
            val copied = WorkoutCalendarHelper.buildCopyWeekToNextWeek(scheduledWorkouts.value)
            if (copied.isEmpty()) {
                _snackbarMessages.emit("No workouts scheduled in the current week to copy")
            } else {
                if(!copyFree(copied))return@launch
                _snackbarMessages.emit("Copied ${copied.size} workout${if (copied.size == 1) "" else "s"} from this week to next week!")
            }
        }
    }

    fun copyPreviousMonthInto(targetMonth: YearMonth) {
        viewModelScope.launch {
            val sourceMonth = targetMonth.minusMonths(1)
            val copied = WorkoutCalendarHelper.buildCopiedMonthSchedule(
                scheduledWorkouts = scheduledWorkouts.value,
                sourceMonth = sourceMonth,
                targetMonth = targetMonth
            )
            if (copied.isEmpty()) {
                _snackbarMessages.emit("No workouts found in ${sourceMonth.month.name.lowercase().replaceFirstChar { it.uppercase() }} to copy")
            } else {
                if(!copyFree(copied))return@launch
                _snackbarMessages.emit("Copied ${copied.size} workouts from ${sourceMonth.month.name.lowercase().replaceFirstChar { it.uppercase() }}!")
            }
        }
    }

    fun clearScheduledDate(dateIso: String) {
        viewModelScope.launch {
            repository.clearScheduledDate(dateIso)
            _snackbarMessages.emit("Cleared schedule for $dateIso")
        }
    }

    fun setExerciseRestSeconds(exerciseName: String, seconds: Int?) {
        viewModelScope.launch {
            preferencesRepository.setExerciseRestSeconds(exerciseName, seconds)
            activeWorkout.value?.let { WorkoutReminder.observe(getApplication(), it, edited = true) }
            val msg = if (seconds == null) {
                "Rest timer for $exerciseName reset to default"
            } else {
                "Rest timer for $exerciseName set to ${seconds}s"
            }
            _snackbarMessages.emit(msg)
        }
    }

    fun refreshHealthSteps(showFeedback: Boolean = false) {
        viewModelScope.launch {
            _isRefreshingSteps.value = true
            val snapshot = healthConnectManager.fetchTodaySteps()
            _healthSteps.value = snapshot
            _isRefreshingSteps.value = false
            if (showFeedback) {
                val msg = when {
                    snapshot.syncedStepsToday != null && snapshot.syncedStepsToday > 0 ->
                        "Synced %,d steps from %s".format(snapshot.syncedStepsToday, snapshot.sourceLabel)
                    !snapshot.diagnosticMessage.isNullOrBlank() -> snapshot.diagnosticMessage
                    else -> "Steps refreshed"
                }
                _snackbarMessages.tryEmit(msg)
            }
        }
    }

    fun setManualStepsToday(steps: Int) {
        viewModelScope.launch {
            preferencesRepository.setManualStepsToday(steps)
        }
    }

    fun setCalorieGoalMode(mode: CalorieGoalMode) {
        viewModelScope.launch {
            preferencesRepository.setCalorieGoalMode(mode)
        }
    }

    fun setCustomCalorieDelta(delta: Int) {
        viewModelScope.launch {
            preferencesRepository.setCustomCalorieDelta(delta)
        }
    }

    fun setWeeklyWorkoutGoal(daysPerWeek: Int) {
        viewModelScope.launch {
            preferencesRepository.setWeeklyWorkoutGoal(daysPerWeek)
        }
    }

    fun setAthleteName(name: String) {
        val cleaned = name.trim().take(32)
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            preferencesRepository.setAthleteName(cleaned)
            _snackbarMessages.emit("Name updated to $cleaned")
        }
    }

    fun saveManualBodyFat(bfPercent: Double) {
        val roundedBf = (bfPercent.coerceIn(3.0, 60.0) * 10.0).toInt() / 10.0
        val latestBio = bodyMeasurements.value.firstOrNull()
        val latestWeightLog = weightLogs.value.firstOrNull()
        val currentWeightKg = when {
            latestWeightLog != null && latestBio != null ->
                if (latestWeightLog.recordedAtEpochMs >= latestBio.recordedAtEpochMs) {
                    latestWeightLog.weightKg
                } else {
                    latestBio.weightKg
                }
            latestWeightLog != null -> latestWeightLog.weightKg
            latestBio != null -> latestBio.weightKg
            else -> 78.0
        }
        val lbm = ((currentWeightKg * (1.0 - roundedBf / 100.0)) * 10.0).toInt() / 10.0
        viewModelScope.launch {
            repository.saveManualBodyFat(
                BodyMeasurementEntity(
                    weightKg = currentWeightKg,
                    heightCm = latestBio?.heightCm ?: 178.0,
                    waistCm = latestBio?.waistCm ?: 82.0,
                    neckCm = latestBio?.neckCm ?: 39.0,
                    hipCm = latestBio?.hipCm,
                    age = latestBio?.age ?: 28,
                    isFemale = latestBio?.isFemale ?: false,
                    estimatedBodyFatPct = roundedBf,
                    leanBodyMassKg = lbm
                )
            )
            _snackbarMessages.emit("BF Estimate updated to $roundedBf%")
        }
    }

    fun setProfilePinnedLifts(lifts: List<String>) {
        viewModelScope.launch {
            preferencesRepository.setProfilePinnedLifts(lifts)
            _snackbarMessages.emit("Profile top 3 lifts updated")
        }
    }

    fun setProfilePinnedAchievements(ids: List<String>) {
        viewModelScope.launch {
            preferencesRepository.setProfilePinnedAchievements(ids)
            _snackbarMessages.emit("Profile trophy showcase updated")
        }
    }

    fun logBodyWeight(weightInDisplayUnit: Double, note: String = "") {
        if (weightInDisplayUnit <= 0.0) return
        val unit = preferences.value.weightUnit
        val kg = unit.toKg(weightInDisplayUnit)
        viewModelScope.launch {
            repository.logBodyWeight(kg, note)
            _snackbarMessages.emit("Weight logged: ${unit.format(kg)}")
        }
    }

    fun deleteWeightLog(id: Long) {
        viewModelScope.launch {
            repository.deleteWeightLog(id)
        }
    }

    fun syncOnlineExerciseDatabase() {
        if (_isSyncingDb.value) return
        viewModelScope.launch {
            _isSyncingDb.value = true
            val result = repository.syncExerciseDatabaseFromInternet()
            _isSyncingDb.value = false
            result.onSuccess { count ->
                _snackbarMessages.emit("Synced $count exercises from online database")
            }.onFailure { err ->
                _snackbarMessages.emit("Online sync unavailable: ${err.message ?: "check network"}")
            }
        }
    }

    private val _coachMessages = MutableStateFlow(
        listOf(CoachChatEngine.welcomeMessage("RPE 11 ATHLETE"))
    )
    val coachMessages: StateFlow<List<CoachChatMessage>> = _coachMessages.asStateFlow()

    fun sendCoachMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val now = System.currentTimeMillis()
        val userMsg = CoachChatMessage(id = now, isUser = true, text = text, timestampMs = now)
        val latestWeightKg = weightLogs.value.firstOrNull()?.weightKg
            ?: bodyMeasurements.value.firstOrNull()?.weightKg
            ?: 78.0
        val prefs = preferences.value
        val asksForTraining=Regex("target|next|progress|overload|weight|reps|set|squat|bench|deadlift|workout|program|today|block|lift|session",RegexOption.IGNORE_CASE).containsMatchIn(text)
        val blockReply=if(asksForTraining)BlockCoach.advice(activeWorkout.value,preferences.value.weightUnit) else null
        val reply = if(blockReply!=null) CoachChatMessage(now+1,false,blockReply) else CoachChatEngine.generateReply(
            userInput = text,
            ctx = CoachChatContext(
                athleteName = prefs.athleteName,
                stats = stats.value,
                suggestions = overloadSuggestions.value,
                dailyMaintenance = dailyMaintenance.value,
                catalog = exerciseCatalog.value,
                weightUnit = prefs.weightUnit,
                calorieGoalMode = prefs.calorieGoalMode,
                bodyWeightKg = latestWeightKg,
                recentMessages = _coachMessages.value
            )
        ).let { msg -> if (msg.id == now) msg.copy(id = now + 1L) else msg }
        _coachMessages.value = _coachMessages.value + userMsg + reply
    }

    fun clearCoachChat() {
        _coachMessages.value = listOf(
            CoachChatEngine.welcomeMessage(preferences.value.athleteName)
        )
    }

    fun startCoachBlueprint(blueprint: CoachWorkoutBlueprint) {
        viewModelScope.launch {
            if (activeWorkout.value != null) {
                _snackbarMessages.emit("Finish or discard your active workout first.")
            } else {
                repository.startWorkoutFromDraft(blueprint.title, blueprint.exercises)
                _snackbarMessages.emit("Launched \"${blueprint.title}\"")
            }
        }
    }

    fun saveCoachBlueprintAsTemplate(blueprint: CoachWorkoutBlueprint) {
        viewModelScope.launch {
            if (blueprint.folder.isNotBlank()) {
                preferencesRepository.addTemplateFolder(blueprint.folder)
            }
            repository.createCustomTemplate(
                title = blueprint.title,
                subtitle = blueprint.subtitle,
                exercises = blueprint.exercises,
                folderName = blueprint.folder
            )
            _snackbarMessages.emit("Saved \"${blueprint.title}\" to ${blueprint.folder.ifBlank { "Templates" }}")
        }
    }

    fun arrangeFolders(order: List<String>, old: String?, new: String?) {
        viewModelScope.launch {
            if (old != null && new != null) repository.renameFolder(old,new)
            preferencesRepository.setFolderOrder(order)
        }
    }

    fun createTemplateFolder(folderName: String) {
        val cleaned = folderName.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            preferencesRepository.addTemplateFolder(cleaned)
            _snackbarMessages.emit("Folder \"$cleaned\" created")
        }
    }

    fun deleteTemplateFolder(folderName: String) {
        viewModelScope.launch {
            repository.clearTemplateFolder(folderName)
            preferencesRepository.deleteTemplateFolder(folderName)
            _snackbarMessages.emit("Folder \"$folderName\" removed (routines kept)")
        }
    }

    fun moveTemplateToFolder(templateId: Long, folderName: String) {
        viewModelScope.launch {
            if (folderName.isNotBlank()) {
                preferencesRepository.addTemplateFolder(folderName)
            }
            repository.moveTemplateToFolder(templateId, folderName)
            val dest = folderName.ifBlank { "Uncategorized" }
            _snackbarMessages.emit("Moved routine to $dest")
        }
    }

    fun startEmptyWorkout(name: String = "Quick Session") {
        com.antigravity.ironlog.util.ThemeSoundEngine.play(com.antigravity.ironlog.util.SoundCue.WORKOUT_START)
        viewModelScope.launch { repository.startEmptyWorkout(name) }
    }

    fun startFromTemplate(template: WorkoutTemplateWithExercises) {
        com.antigravity.ironlog.util.ThemeSoundEngine.play(com.antigravity.ironlog.util.SoundCue.WORKOUT_START)
        viewModelScope.launch { repository.startFromTemplate(template) }
    }

    fun createCustomTemplate(
        title: String,
        subtitle: String,
        exercises: List<TemplateExerciseDraft>,
        folderName: String = ""
    ) {
        viewModelScope.launch {
            if (folderName.isNotBlank()) {
                preferencesRepository.addTemplateFolder(folderName)
            }
            repository.createCustomTemplate(title, subtitle, exercises, folderName)
            _snackbarMessages.emit("Template \"$title\" saved")
        }
    }

    fun updateTemplate(
        templateId: Long,
        title: String,
        subtitle: String,
        exercises: List<TemplateExerciseDraft>,
        folderName: String = ""
    ) {
        viewModelScope.launch {
            if (folderName.isNotBlank()) {
                preferencesRepository.addTemplateFolder(folderName)
            }
            repository.updateTemplate(templateId, title, subtitle, exercises, folderName)
            _snackbarMessages.emit("Template \"$title\" updated")
        }
    }

    fun deleteTemplate(templateId: Long) {
        viewModelScope.launch {
            repository.deleteTemplate(templateId)
            _snackbarMessages.emit("Template removed")
        }
    }

    fun deleteTemplateExercise(exerciseId: Long) {
        viewModelScope.launch {
            repository.deleteTemplateExercise(exerciseId)
            _snackbarMessages.emit("Exercise removed from template")
        }
    }

    fun moveActiveExercise(exerciseName: String, delta: Int) {
        val workoutId = activeWorkout.value?.workout?.id ?: return
        viewModelScope.launch {
            repository.moveExerciseInWorkout(workoutId, exerciseName, delta)
        }
    }

    fun setCustomRestSeconds(seconds: Int) {
        restTimerController.start(seconds)
    }

    fun saveHistoryAsTemplate(source: WorkoutWithSets) {
        viewModelScope.launch {
            repository.saveWorkoutAsTemplate(source)
            _snackbarMessages.emit("Saved \"${source.workout.name}\" to Workout Templates")
        }
    }

    fun repeatWorkout(source: WorkoutWithSets) {
        viewModelScope.launch {
            if (activeWorkout.value != null) {
                _snackbarMessages.emit("Finish or discard your active workout first.")
            } else {
                repository.repeatWorkout(source)
                _snackbarMessages.emit("Started \"${source.workout.name}\"")
            }
        }
    }

    fun renameActiveWorkout(newName: String) {
        val current = activeWorkout.value?.workout ?: return
        viewModelScope.launch { repository.renameWorkout(current, newName) }
    }

    fun finishActiveWorkout() {
        val session = activeWorkout.value ?: return
        if (session.completedSets.none { it.validAttempt }) {
            viewModelScope.launch { _snackbarMessages.emit("Complete a set before finishing.") }
            return
        }
        val current = session.workout
        com.antigravity.ironlog.util.ThemeSoundEngine.play(com.antigravity.ironlog.util.SoundCue.WORKOUT_START)
        viewModelScope.launch {
            restTimerController.skip()
            val finishedSnapshot = try { repository.finishWorkout(current) }
            catch (_: IllegalArgumentException) { _snackbarMessages.emit("Complete a set first."); return@launch }
            WorkoutNotificationManager.cancelActiveWorkoutNotification(getApplication())

            viewModelScope.launch(Dispatchers.IO) {
                runCatching { archive.roll(getApplication<android.app.Application>().getDir("backups", 0)) }
                    .onFailure { _snackbarMessages.emit("Workout saved. Local backup failed.") }
            }
            workoutPulse("finish")
            val reviews=try { reviewBlock(finishedSnapshot) } catch(ex:Exception){
                if(ex is kotlinx.coroutines.CancellationException)throw ex
                _snackbarMessages.emit("Workout saved · review future loads in Calendar")
                emptyList()
            }
            val completedSets = finishedSnapshot.completedSets
            val hardestSet = completedSets
                .filter { it.weightKg > 0.0 || it.reps > 0 }
                .maxWithOrNull(compareBy<ExerciseSetEntity> { it.weightKg }.thenBy { it.reps })
                ?: finishedSnapshot.sets.filterNot { it.isWarmup }.maxWithOrNull(compareBy<ExerciseSetEntity> { it.weightKg }.thenBy { it.reps })
            val priorThisWeek = WeeklySummaryCalculator.countWorkoutsThisWeek(
                completedWorkouts.value.filter { it.workout.id != current.id }
            )
            val totalThisWeek = priorThisWeek + 1
            val goal = preferences.value.weeklyWorkoutGoal.coerceIn(1, 7)
            val remaining = (goal - totalThisWeek).coerceAtLeast(0)

            _postWorkoutSummary.value = PostWorkoutSummaryData(
                finishedWorkout = finishedSnapshot,
                reviews=reviews,
                durationSeconds = finishedSnapshot.workout.durationSeconds,
                completedSetsCount = finishedSnapshot.performedSetCount,
                totalVolumeKg = finishedSnapshot.totalVolumeKg,
                prsHitCount = completedSets.count { it.isPr },
                workoutsThisWeek = totalThisWeek,
                weeklyGoal = goal,
                workoutsRemainingThisWeek = remaining,
                hardestSet = hardestSet,
                wasFromTemplate = current.sourceTemplateId != null
            )
            _snackbarMessages.emit("Session crushed & logged!")
        }
    }

    fun ratePostWorkoutHardestSetRpe(setId: Long, rpe: Double) {
        viewModelScope.launch {
            gym.rateFinished(setId, rpe)
            val label = "RPE $rpe saved"
            _snackbarMessages.emit(label)
        }
    }

    private val nextNotes = application.getSharedPreferences("next_workout_notes", 0)
    private var pendingNote = ""

    fun dismissPostWorkoutSummary(note: String) {
        val current = _postWorkoutSummary.value
        _postWorkoutSummary.value = null
        val finished = current?.finishedWorkout ?: return
        pendingNote = note.trim()
        finished.workout.sourceTemplateId?.let { id ->
            nextNotes.edit().putString(id.toString(), pendingNote.ifEmpty { null }).apply()
        }
        val source = workoutTemplates.value.firstOrNull { it.template.id == finished.workout.sourceTemplateId }
        if (finished.workout.programmed()) return
        if ((!current.wasFromTemplate && finished.sets.isNotEmpty()) ||
            (source != null && WorkoutPlans.changed(finished, source))) {
            _pendingSaveAsTemplateWorkout.value = finished
        }
    }

    fun confirmTemplateUpdate() {
        val finished = _pendingSaveAsTemplateWorkout.value ?: return
        _pendingSaveAsTemplateWorkout.value = null
        val template = workoutTemplates.value.firstOrNull { it.template.id == finished.workout.sourceTemplateId } ?: return
        val source = template.template
        updateTemplate(source.id, finished.workout.name, source.subtitle, WorkoutPlans.drafts(finished, template), source.folderName)
    }

    fun confirmSaveFinishedAsTemplate(customTitle: String, folderName: String) {
        val source = _pendingSaveAsTemplateWorkout.value ?: return
        _pendingSaveAsTemplateWorkout.value = null
        viewModelScope.launch {
            if (folderName.isNotBlank()) {
                preferencesRepository.addTemplateFolder(folderName)
            }
            val newId = repository.saveWorkoutAsTemplate(
                source = source,
                customTitle = customTitle,
                folderName = folderName
            )
            if (pendingNote.isNotEmpty()) nextNotes.edit().putString(newId.toString(), pendingNote).apply()
            val title = customTitle.trim().ifEmpty { source.workout.name }
            _snackbarMessages.emit("Saved \"$title\" as a template!")
        }
    }

    fun dismissSaveAsTemplatePrompt() {
        _pendingSaveAsTemplateWorkout.value = null
    }

    fun discardActiveWorkout() {
        val current = activeWorkout.value?.workout ?: return
        viewModelScope.launch {
            restTimerController.skip()
            repository.discardWorkout(current.id)
            WorkoutNotificationManager.cancelActiveWorkoutNotification(getApplication())
            _snackbarMessages.emit("Active session discarded")
        }
    }

    fun deleteHistoryWorkout(workout: WorkoutEntity) {
        viewModelScope.launch {
            repository.discardWorkout(workout.id)
            _snackbarMessages.emit("Deleted \"${workout.name}\"")
        }
    }

    fun addExerciseToActiveWorkout(name: String, muscleGroup: MuscleGroup) {
        val workoutId = activeWorkout.value?.workout?.id ?: return
        viewModelScope.launch {
            repository.addExerciseToWorkout(workoutId, name, muscleGroup, previousPlans.value[name.lowercase()].orEmpty())
        }
    }

    fun addCustomExerciseAndInsert(name: String, muscleGroup: MuscleGroup) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.addCustomExercise(trimmed, muscleGroup)
            val workoutId = activeWorkout.value?.workout?.id
            if (workoutId != null) {
                repository.addExerciseToWorkout(workoutId, trimmed, muscleGroup, previousPlans.value[trimmed.lowercase()].orEmpty())
            }
        }
    }

    fun addCustomExerciseOnly(name: String, muscleGroup: MuscleGroup) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.addCustomExercise(trimmed, muscleGroup)
            _snackbarMessages.emit("Added \"$trimmed\" to Exercises database")
        }
    }

    fun applyOverloadSuggestion(suggestion: OverloadSuggestion) {
        val workoutId = activeWorkout.value?.workout?.id ?: return
        viewModelScope.launch {
            val applied = suggestion in overloadSuggestions.value &&
                repository.applyOverloadSuggestionToActive(workoutId, suggestion)
            val msg = if (applied) "Applied target for " + suggestion.exerciseName else "Kept current targets"
            _snackbarMessages.emit(msg)
        }
    }

    fun updateExerciseNote(exerciseName: String, note: String) {
        val workoutId = activeWorkout.value?.workout?.id ?: return
        viewModelScope.launch {
            repository.updateExerciseNote(workoutId, exerciseName, note)
        }
    }

    private val setRest = application.getSharedPreferences("session_rest", 0)
    private fun restFor(set: ExerciseSetEntity) =
        set.effectiveRest(activeWorkout.value?.sets.orEmpty(), preferences.value.restSecondsForExercise(set.exerciseName),
            setRest.getInt("${set.workoutId}:${set.id}", 0))

    fun startRestTimerAtSet(setId: Long) {
        val set = activeWorkout.value?.sets?.firstOrNull { it.id == setId } ?: return
        restTimerController.start(restFor(set), anchorSetId = setId)
    }

    fun addSetForExercise(exerciseName: String, muscleGroup: MuscleGroup) {
        val workoutId = activeWorkout.value?.workout?.id ?: return
        viewModelScope.launch {
            repository.addExerciseToWorkout(workoutId, exerciseName, muscleGroup)
        }
    }

    fun updateSetValues(set: ExerciseSetEntity, weightInDisplayUnit: Double, reps: Int) {
        val unit = preferences.value.weightUnit
        val cleanDisplayWeight = weightInDisplayUnit.coerceAtLeast(0.0)
        val cleanReps = reps.coerceAtLeast(0)
        // Editing only reps must not round a stored weight through the display unit.
        val displayed = unit.formatInput(set.weightKg).toDoubleOrNull() ?: 0.0
        val weightKg = if (cleanDisplayWeight == displayed) set.weightKg else unit.toKg(cleanDisplayWeight)
        viewModelScope.launch {
            gym.editValues(set.id, weightKg, cleanReps)
        }
    }

    fun toggleSetCompleted(set: ExerciseSetEntity) {
        if (!set.isCompleted && !set.validAttempt) {
            viewModelScope.launch { _snackbarMessages.emit("Enter reps or mark the failed attempt.") }
            return
        }
        val newCompleted = !set.isCompleted
        viewModelScope.launch {
            val saved = gym.complete(set.id, newCompleted) ?: return@launch
            if (newCompleted && !saved.isPr) com.antigravity.ironlog.util.ThemeSoundEngine.play(com.antigravity.ironlog.util.SoundCue.SET_CHECK)
            workoutPulse(if(!newCompleted)"undo" else if(saved.isPr)"record" else "set")
            if (newCompleted && preferences.value.autoStartRestTimer &&
                (setRest.getInt("${set.workoutId}:${set.id}",0) in 5..600 ||
                com.antigravity.ironlog.util.LiftingMath.restAfter(saved, activeWorkout.value?.sets.orEmpty()))) {
                val restSec = restFor(saved)
                restTimerController.start(restSec, anchorSetId = set.id)
            } else if(newCompleted || restTimerState.value.anchorSetId==saved.id) restTimerController.skip()
        }
    }

    private val deleted=ArrayDeque<ExerciseSetEntity>()
    val pendingUndo=MutableStateFlow<ExerciseSetEntity?>(null)
    fun deleteSet(set: ExerciseSetEntity) {
        viewModelScope.launch {
            val dao=database.workoutDao()
            val removed=database.withTransaction {
                val current=dao.findSet(set.id) ?: return@withTransaction null
                if(dao.activeById(current.workoutId)==null) return@withTransaction null
                repository.deleteSet(current)
                current
            } ?: return@launch
            deleted.removeAll { it.workoutId!=removed.workoutId }
            deleted.addLast(removed)
            if(deleted.size>10) deleted.removeFirst()
            pendingUndo.value=removed
        }
    }

    fun undoSet(row:ExerciseSetEntity) {
        if(deleted.lastOrNull()!=row) return
        deleted.removeLast()
        pendingUndo.value=deleted.lastOrNull()
        viewModelScope.launch {
            database.withTransaction {
                val dao=database.workoutDao()
                if(dao.activeById(row.workoutId)==null || dao.findSet(row.id)!=null) return@withTransaction
                val peers=dao.getSetsForExercise(row.workoutId,row.exerciseName)
                peers.filter{it.setNumber>=row.setNumber}.forEach{dao.updateSet(it.copy(setNumber=it.setNumber+1))}
                dao.insertSet(row.copy(exerciseOrder=peers.firstOrNull()?.exerciseOrder ?: row.exerciseOrder))
                dao.refreshRecords(row.workoutId,row.exerciseName)
            }
        }
    }

    fun resumeWorkout(id:Long, opened:()->Unit) {
        viewModelScope.launch {
            if(database.workoutDao().reopen(id,System.currentTimeMillis())) {
                _postWorkoutSummary.value=null
                WorkoutNotificationManager.dismissRestDone(getApplication())
                opened()
            } else _snackbarMessages.emit("Only the latest workout can resume. Finish or discard any active session first.")
        }
    }

    fun removeExercise(exerciseName: String) {
        val workoutId = activeWorkout.value?.workout?.id ?: return
        viewModelScope.launch { repository.removeExerciseFromWorkout(workoutId, exerciseName) }
    }

    fun saveBodyMeasurement(
        weightKg: Double,
        heightCm: Double,
        waistCm: Double,
        neckCm: Double,
        hipCm: Double?,
        age: Int,
        isFemale: Boolean
    ) {
        val estimate = BodyMetricsCalculator.calculateArmyNavyAverageBodyFat(
            weightKg = weightKg,
            heightCm = heightCm,
            waistCm = waistCm,
            neckCm = neckCm,
            isFemale = isFemale,
            hipCm = hipCm
        )
        if (estimate == null) {
            _snackbarMessages.tryEmit("Check measurements (waist must exceed neck)")
            return
        }
        viewModelScope.launch {
            repository.saveBodyMeasurement(
                BodyMeasurementEntity(
                    weightKg = weightKg,
                    heightCm = heightCm,
                    waistCm = waistCm,
                    neckCm = neckCm,
                    hipCm = hipCm,
                    age = age.coerceIn(14, 100),
                    isFemale = isFemale,
                    estimatedBodyFatPct = estimate.bodyFatPercent,
                    leanBodyMassKg = estimate.leanBodyMassKg
                )
            )
            _snackbarMessages.emit("BF Estimate logged: ${estimate.bodyFatPercent}% • LBM ${estimate.leanBodyMassKg} kg")
        }
    }

    fun deleteBodyMeasurement(id: Long) {
        viewModelScope.launch { repository.deleteBodyMeasurement(id) }
    }

    fun importCsvWorkouts(rawCsv: String) {
        viewModelScope.launch {
            val result = repository.importWorkoutCsv(rawCsv)
            result.onSuccess { (workouts, sets) ->
                if (workouts == 0) {
                    _snackbarMessages.emit("CSV already imported (0 new workouts)")
                } else {
                    _snackbarMessages.emit("CSV Import complete: $workouts workouts ($sets sets)")
                }
            }.onFailure { err ->
                _snackbarMessages.emit("CSV Import failed: ${err.message ?: "Invalid CSV"}")
            }
        }
    }

    fun setCyberAccent(name: String) { viewModelScope.launch { preferencesRepository.setCyberAccent(name) } }

    fun setThemeMode(mode: ThemeMode) {
        com.antigravity.ironlog.util.ThemeSoundEngine.currentTheme = mode
        com.antigravity.ironlog.util.ThemeSoundEngine.play(
            cue = com.antigravity.ironlog.util.SoundCue.EXERCISE_COMPLETE,
            theme = mode
        )
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
            com.antigravity.ironlog.util.AppIconSwitcher.applyForTheme(getApplication(), mode)
        }
    }

    fun setRestSound(sound: String) {
        viewModelScope.launch { preferencesRepository.setRestSound(sound) }
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        com.antigravity.ironlog.util.ThemeSoundEngine.soundEffectsEnabled = enabled
        if (enabled) {
            com.antigravity.ironlog.util.ThemeSoundEngine.play(
                cue = com.antigravity.ironlog.util.SoundCue.SET_CHECK,
                forcePlay = true
            )
        }
        viewModelScope.launch {
            preferencesRepository.setSoundEffectsEnabled(enabled)
            _snackbarMessages.emit(if (enabled) "Theme sound effects enabled" else "Sound effects muted")
        }
    }

    fun setWeightUnit(unit: WeightUnit) {
        viewModelScope.launch { preferencesRepository.setWeightUnit(unit) }
    }

    fun setDefaultRestSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setDefaultRestSeconds(seconds) }
    }

    fun setAutoStartRestTimer(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoStartRestTimer(enabled) }
    }

    fun setPrTimeRange(range: com.antigravity.ironlog.data.model.PrTimeRange) {
        viewModelScope.launch {
            preferencesRepository.setPrTimeRange(range)
            _snackbarMessages.emit("Strength records set to ${range.label}")
        }
    }

    fun setCoachSuggestionsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setCoachSuggestionsEnabled(enabled)
            _snackbarMessages.emit(if (enabled) "Coach suggestions enabled" else "Coach suggestions turned off")
        }
    }

    fun setCoachSuggestionFrequency(frequency: com.antigravity.ironlog.data.model.CoachSuggestionFrequency) {
        viewModelScope.launch {
            preferencesRepository.setCoachSuggestionFrequency(frequency)
            _snackbarMessages.emit("Coach frequency: ${frequency.label} (${frequency.description})")
        }
    }

    fun setCompletionAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setCompletionAnimationsEnabled(enabled)
            _snackbarMessages.emit(if (enabled) "Completion animations enabled" else "Completion animations disabled")
        }
    }

    fun setCompletionAnimationMode(mode: com.antigravity.ironlog.data.model.CompletionAnimationMode) {
        viewModelScope.launch {
            preferencesRepository.setCompletionAnimationMode(mode)
            _snackbarMessages.emit("Animations: ${mode.label}")
        }
    }

    fun toggleCompletionAnimation(style: com.antigravity.ironlog.data.model.SetCompletionAnimationStyle) {
        viewModelScope.launch {
            preferencesRepository.toggleCompletionAnimation(style)
        }
    }

    fun setSelectedCompletionAnimation(style: com.antigravity.ironlog.data.model.SetCompletionAnimationStyle) {
        viewModelScope.launch {
            preferencesRepository.setSelectedCompletionAnimation(style)
            _snackbarMessages.emit("Animation set to ${style.label}")
        }
    }

    suspend fun buildJsonExport(): String = kotlinx.coroutines.withContext(Dispatchers.IO) { archive.verifiedJson() }

    suspend fun buildCsvExport(): String = repository.exportCsv(preferences.value.weightUnit)

    fun importJsonBackup(rawJson: String) {
        viewModelScope.launch {
            val result = kotlinx.coroutines.withContext(Dispatchers.IO) {
                runCatching {
                    val data = org.json.JSONObject(rawJson)
                    if (data.has("schema")) {
                        archive.restore(data)
                        data.getJSONArray("workouts").length()
                    } else repository.importJson(rawJson).getOrThrow()
                }
            }
            result.onSuccess { count ->
                _snackbarMessages.emit("Restored $count workouts from JSON backup")
            }.onFailure { err ->
                _snackbarMessages.emit("Import failed: ${err.message ?: "Invalid JSON"}")
            }
        }
    }

    fun seedSampleWorkouts(pack: com.antigravity.ironlog.data.model.SampleWorkoutPack = com.antigravity.ironlog.data.model.SampleWorkoutPack.HYPERTROPHY) {
        viewModelScope.launch {
            repository.seedSampleWorkouts(pack)
            _snackbarMessages.emit("Loaded ${pack.label}")
        }
    }

    fun notifyMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    private fun workoutPulse(event:String) {
        val context=getApplication<Application>()
        val setting=context.getSharedPreferences("training_views",0).getString("haptics","Standard")
        if(setting=="Off" || android.provider.Settings.System.getInt(context.contentResolver,android.provider.Settings.System.HAPTIC_FEEDBACK_ENABLED,1)==0)return
        val tick=if(setting=="Light")10L else 22L
        vibrateRestFinished(when(event){
            "record" -> longArrayOf(0,tick,65,tick*2)
            "finish" -> longArrayOf(0,tick*2)
            "undo" -> longArrayOf(0,tick/2)
            else -> longArrayOf(0,tick)
        })
    }

    private fun vibrateRestFinished(pattern: LongArray = longArrayOf(0, 180, 100, 180)) {
        runCatching {
            val context = getApplication<Application>()
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.vibrate(
                VibrationEffect.createWaveform(pattern, -1)
            )
        }
    }

    companion object {
        fun factory(application: IronLogApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return IronLogViewModel(
                        application = application,
                        repository = application.workoutRepository,
                        preferencesRepository = application.preferencesRepository,
                        healthConnectManager = application.healthConnectManager
                    ) as T
                }
            }
    }
}
