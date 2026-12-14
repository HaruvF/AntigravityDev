package com.antigravity.ironlog.viewmodel

import android.app.Application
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
import com.antigravity.ironlog.util.AchievementsEngine
import com.antigravity.ironlog.util.AchievementsOverview
import com.antigravity.ironlog.util.BodyMetricsCalculator
import com.antigravity.ironlog.util.CoachChatContext
import com.antigravity.ironlog.util.CoachChatEngine
import com.antigravity.ironlog.util.CoachChatMessage
import com.antigravity.ironlog.util.CoachWorkoutBlueprint
import com.antigravity.ironlog.util.DailyMaintenanceSummary
import com.antigravity.ironlog.util.OutlierFilter
import com.antigravity.ironlog.util.OverloadSuggestion
import com.antigravity.ironlog.util.ProgressiveOverloadEngine
import com.antigravity.ironlog.util.StatsCalculator
import com.antigravity.ironlog.util.SuggestionActionType
import com.antigravity.ironlog.util.WorkoutStatsSummary
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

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

    val exerciseCatalog: StateFlow<List<ExerciseCatalogEntity>> = repository.exerciseCatalog
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val workoutTemplates: StateFlow<List<WorkoutTemplateWithExercises>> = repository.workoutTemplates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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

    private val _healthSteps = MutableStateFlow(HealthStepsSnapshot())
    val healthSteps: StateFlow<HealthStepsSnapshot> = _healthSteps.asStateFlow()

    private val _isSyncingDb = MutableStateFlow(false)
    val isSyncingDb: StateFlow<Boolean> = _isSyncingDb.asStateFlow()

    val outlierSetIds: StateFlow<Set<Long>> = completedWorkouts
        .map { workouts -> OutlierFilter.findOutlierSets(workouts).map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val stats: StateFlow<WorkoutStatsSummary> = combine(
        completedWorkouts,
        exerciseCatalog,
        preferences
    ) { workouts, catalog, prefs ->
        val lookup = catalog.associateBy { it.name.lowercase(Locale.US) }
        StatsCalculator.calculate(
            completedWorkouts = workouts,
            catalogLookup = lookup,
            prTimeRange = prefs.prTimeRange
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        StatsCalculator.calculate(emptyList())
    )

    val achievements: StateFlow<AchievementsOverview> = combine(
        completedWorkouts,
        preferences,
        healthSteps,
        weightLogs
    ) { workouts, prefs, health, wLogs ->
        val stepsToday = health.syncedStepsToday?.takeIf { it > 0 } ?: prefs.manualStepsToday
        AchievementsEngine.evaluate(
            completedWorkouts = workouts,
            weeklyGoal = prefs.weeklyWorkoutGoal,
            weightUnit = prefs.weightUnit,
            stepsToday = stepsToday,
            weightLogs = wLogs,
            goalMode = prefs.calorieGoalMode
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AchievementsEngine.evaluate(emptyList(), weeklyGoal = 4)
    )

    val overloadSuggestions: StateFlow<List<OverloadSuggestion>> = combine(
        completedWorkouts,
        exerciseCatalog,
        preferences
    ) { workouts, catalog, prefs ->
        val lookup = catalog.associateBy { it.name.lowercase(Locale.US) }
        ProgressiveOverloadEngine.generateSuggestions(
            completedWorkouts = workouts,
            catalogLookup = lookup,
            weightUnit = prefs.weightUnit,
            limit = Int.MAX_VALUE
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isRefreshingSteps = MutableStateFlow(false)
    val isRefreshingSteps: StateFlow<Boolean> = _isRefreshingSteps.asStateFlow()

    val dailyMaintenance: StateFlow<DailyMaintenanceSummary> = combine(
        bodyMeasurements,
        weightLogs,
        healthSteps,
        preferences,
        completedWorkouts
    ) { measurements, wLogs, health, prefs, workouts ->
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
        val stepsToday = health.syncedStepsToday?.takeIf { it > 0 } ?: prefs.manualStepsToday
        val lookup = exerciseCatalog.value.associateBy { it.name.lowercase(Locale.US) }

        BodyMetricsCalculator.calculateDailyMaintenance(
            weightKg = weightKg,
            heightCm = heightCm,
            age = age,
            isFemale = isFemale,
            leanBodyMassKg = effectiveLbm,
            stepsToday = stepsToday,
            completedWorkouts = workouts,
            catalogLookup = lookup,
            goalMode = prefs.calorieGoalMode,
            customDelta = prefs.customCalorieDelta
        )
    }.stateIn(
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

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    val restTimerController = RestTimerController(
        scope = viewModelScope,
        onTimerFinished = {
            vibrateRestFinished()
            com.antigravity.ironlog.util.ThemeSoundEngine.play(com.antigravity.ironlog.util.SoundCue.TIMER_DONE)
            _snackbarMessages.tryEmit("REST OVER // GET UNDER THE BAR")
        }
    )

    val restTimerState: StateFlow<RestTimerState> = restTimerController.state

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            refreshHealthSteps(showFeedback = false)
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
        val reply = CoachChatEngine.generateReply(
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
        val current = activeWorkout.value?.workout ?: return
        com.antigravity.ironlog.util.ThemeSoundEngine.play(com.antigravity.ironlog.util.SoundCue.WORKOUT_START)
        viewModelScope.launch {
            restTimerController.skip()
            repository.finishWorkout(current)
            _snackbarMessages.emit("Session crushed & logged!")
        }
    }

    fun discardActiveWorkout() {
        val current = activeWorkout.value?.workout ?: return
        viewModelScope.launch {
            restTimerController.skip()
            repository.discardWorkout(current.id)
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
            repository.addExerciseToWorkout(workoutId, name, muscleGroup)
        }
    }

    fun addCustomExerciseAndInsert(name: String, muscleGroup: MuscleGroup) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.addCustomExercise(trimmed, muscleGroup)
            val workoutId = activeWorkout.value?.workout?.id
            if (workoutId != null) {
                repository.addExerciseToWorkout(workoutId, trimmed, muscleGroup)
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
            repository.applyOverloadSuggestionToActive(
                workoutId = workoutId,
                suggestion = suggestion
            )
            val msg = when (suggestion.actionType) {
                SuggestionActionType.TOP_SET_BACKOFF ->
                    "Applied top set + back-offs for ${suggestion.exerciseName}"
                SuggestionActionType.AMRAP_FINISHER ->
                    "Applied straight sets + final AMRAP for ${suggestion.exerciseName}"
                SuggestionActionType.ADD_SET ->
                    "Applied target & added working set for ${suggestion.exerciseName}"
                else ->
                    "Locked in target for ${suggestion.exerciseName}"
            }
            _snackbarMessages.emit(msg)
        }
    }

    fun updateExerciseNote(exerciseName: String, note: String) {
        val workoutId = activeWorkout.value?.workout?.id ?: return
        viewModelScope.launch {
            repository.updateExerciseNote(workoutId, exerciseName, note)
        }
    }

    fun startRestTimerAtSet(setId: Long) {
        restTimerController.start(preferences.value.defaultRestSeconds, anchorSetId = setId)
    }

    fun addSetForExercise(exerciseName: String, muscleGroup: MuscleGroup) {
        val workoutId = activeWorkout.value?.workout?.id ?: return
        viewModelScope.launch {
            repository.addExerciseToWorkout(workoutId, exerciseName, muscleGroup)
        }
    }

    fun updateSetValues(set: ExerciseSetEntity, weightInDisplayUnit: Double, reps: Int) {
        val unit = preferences.value.weightUnit
        val weightKg = unit.toKg(weightInDisplayUnit.coerceAtLeast(0.0))
        viewModelScope.launch {
            repository.updateSet(set.copy(weightKg = weightKg, reps = reps.coerceAtLeast(0)))
        }
    }

    fun toggleSetCompleted(set: ExerciseSetEntity) {
        val newCompleted = !set.isCompleted
        if (newCompleted) {
            com.antigravity.ironlog.util.ThemeSoundEngine.play(com.antigravity.ironlog.util.SoundCue.SET_CHECK)
        }
        viewModelScope.launch {
            repository.updateSet(
                set.copy(
                    isCompleted = newCompleted,
                    completedAtEpochMs = if (newCompleted) System.currentTimeMillis() else null
                )
            )
            if (newCompleted && preferences.value.autoStartRestTimer) {
                restTimerController.start(preferences.value.defaultRestSeconds, anchorSetId = set.id)
            }
        }
    }

    fun deleteSet(set: ExerciseSetEntity) {
        viewModelScope.launch { repository.deleteSet(set) }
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

    fun setRpe11ModeEnabled(enabled: Boolean) {
        if (enabled && achievements.value.platinumCount < 1) {
            _snackbarMessages.tryEmit("Unlock at least 1 Platinum trophy to activate RPE 11 MODE")
            return
        }
        viewModelScope.launch {
            preferencesRepository.setRpe11ModeEnabled(enabled)
            _snackbarMessages.emit(
                if (enabled) "RPE 11 MODE ENGAGED // FAILURE EVERY SET"
                else "RPE 11 MODE disengaged"
            )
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

    suspend fun buildJsonExport(): String = repository.exportJson()

    suspend fun buildCsvExport(): String = repository.exportCsv(preferences.value.weightUnit)

    fun importJsonBackup(rawJson: String) {
        viewModelScope.launch {
            val result = repository.importJson(rawJson)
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

    private fun vibrateRestFinished() {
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
                VibrationEffect.createWaveform(longArrayOf(0, 180, 100, 180), -1)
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
