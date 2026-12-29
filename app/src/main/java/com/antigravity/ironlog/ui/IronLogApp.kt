package com.antigravity.ironlog.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.model.ThemeMode
import com.antigravity.ironlog.ui.components.AbyssalHellfireBackdrop
import com.antigravity.ironlog.ui.components.AnimationAudioHook
import com.antigravity.ironlog.ui.components.CyberCompactTopBar
import com.antigravity.ironlog.ui.components.CyberDrawerContent
import com.antigravity.ironlog.ui.components.FullScreenEffectController
import com.antigravity.ironlog.ui.components.FullScreenSetCompletionOverlay
import com.antigravity.ironlog.ui.components.LocalFullScreenEffectController
import com.antigravity.ironlog.ui.components.NewMonthCalendarCopyDialog
import com.antigravity.ironlog.ui.components.PostWorkoutSummaryDialog
import com.antigravity.ironlog.ui.components.PrCelebrationOverlay
import com.antigravity.ironlog.ui.components.SaveWorkoutAsTemplateDialog
import com.antigravity.ironlog.ui.components.SidebarTab
import com.antigravity.ironlog.ui.components.WeeklySummaryDialog
import com.antigravity.ironlog.ui.screens.AchievementsScreen
import com.antigravity.ironlog.ui.screens.BodyOverviewScreen
import com.antigravity.ironlog.ui.screens.CoachChatScreen
import com.antigravity.ironlog.ui.screens.ExercisesScreen
import com.antigravity.ironlog.ui.screens.HistoryChartsScreen
import com.antigravity.ironlog.ui.screens.ProfileScreen
import com.antigravity.ironlog.ui.screens.SettingsScreen
import com.antigravity.ironlog.ui.screens.WorkoutScreen
import com.antigravity.ironlog.ui.theme.IronLogTheme
import com.antigravity.ironlog.util.SoundCue
import com.antigravity.ironlog.util.ThemeSoundEngine
import com.antigravity.ironlog.viewmodel.IronLogViewModel
import kotlinx.coroutines.launch

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun IronLogApp(viewModel: IronLogViewModel) {
    var csvPreview by remember { mutableStateOf<String?>(null) }
    val importLimited: (String) -> Unit = { raw ->
        if ("session_id" in raw.substringBefore('\n')) viewModel.importCsvWorkouts(raw)
        else csvPreview = raw
    }
    csvPreview?.let { raw ->
        androidx.compose.material3.AlertDialog(onDismissRequest={csvPreview=null},
            title={androidx.compose.material3.Text("Legacy CSV preview")},
            text={androidx.compose.material3.Text("Matching names and dates may group sessions. Existing minute matches are skipped.\n"+raw.lineSequence().drop(1).take(3).joinToString("\n"){it.take(70)})},
            confirmButton={androidx.compose.material3.TextButton(onClick={csvPreview=null; viewModel.importCsvWorkouts(raw)}){androidx.compose.material3.Text("Import")}},
            dismissButton={androidx.compose.material3.TextButton(onClick={csvPreview=null}){androidx.compose.material3.Text("Cancel")}})
    }
    val activeWorkout by viewModel.activeWorkout.collectAsStateWithLifecycle()
    val undo by viewModel.pendingUndo.collectAsStateWithLifecycle()
    val completedWorkouts by viewModel.completedWorkouts.collectAsStateWithLifecycle()
    val templates by viewModel.workoutTemplates.collectAsStateWithLifecycle()
    val scheduledWorkouts by viewModel.scheduledWorkouts.collectAsStateWithLifecycle()
    val hasCompletedWorkoutToday by viewModel.hasCompletedWorkoutToday.collectAsStateWithLifecycle()
    val exerciseCatalog by viewModel.exerciseCatalog.collectAsStateWithLifecycle()
    val bodyMeasurements by viewModel.bodyMeasurements.collectAsStateWithLifecycle()
    val weightLogs by viewModel.weightLogs.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val trophyQueue by viewModel.trophyQueue.collectAsStateWithLifecycle()
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    val outlierSetIds by viewModel.outlierSetIds.collectAsStateWithLifecycle()
    val overloadSuggestions by viewModel.overloadSuggestions.collectAsStateWithLifecycle()
    val coachMessages by viewModel.coachMessages.collectAsStateWithLifecycle()
    val healthSteps by viewModel.healthSteps.collectAsStateWithLifecycle()
    val isRefreshingSteps by viewModel.isRefreshingSteps.collectAsStateWithLifecycle()
    val dailyMaintenance by viewModel.dailyMaintenance.collectAsStateWithLifecycle()
    val isSyncingDb by viewModel.isSyncingDb.collectAsStateWithLifecycle()
    val postWorkoutSummary by viewModel.postWorkoutSummary.collectAsStateWithLifecycle()
    val pendingSaveAsTemplate by viewModel.pendingSaveAsTemplateWorkout.collectAsStateWithLifecycle()
    val activeWeeklySummary by viewModel.activeWeeklySummary.collectAsStateWithLifecycle()
    val pendingNewMonthCalendarCopy by viewModel.pendingNewMonthCalendarCopy.collectAsStateWithLifecycle()

    val latestUserWeightKg = remember(weightLogs, bodyMeasurements) {
        weightLogs.firstOrNull()?.weightKg
            ?: bodyMeasurements.firstOrNull()?.weightKg
            ?: 78.0
    }

    var currentTab by rememberSaveable { mutableStateOf(SidebarTab.TEMPLATES) }
    var pendingInspectExercise by remember { mutableStateOf<ExerciseCatalogEntity?>(null) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val finishRequest by viewModel.gym.finishRequest.collectAsStateWithLifecycle()
    LaunchedEffect(finishRequest) {
        if (finishRequest != null) {
            currentTab = SidebarTab.TEMPLATES
            drawerState.close()
        }
    }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val fullScreenFx = remember { FullScreenEffectController() }
    val appContext = LocalContext.current
    val effort = remember(completedWorkouts) { com.antigravity.ironlog.util.SessionRules.effort(completedWorkouts) }
    val latestSession = completedWorkouts.maxOfOrNull { it.workout.finishedAtEpochMs ?: 0L } ?: 0L
    val recoveryPrefs = remember { appContext.getSharedPreferences("recovery", android.content.Context.MODE_PRIVATE) }
    var acknowledged by remember { mutableStateOf(recoveryPrefs.getLong("last", 0L)) }
    LaunchedEffect(activeWorkout?.sets) {
        val snack = snackbarHostState.currentSnackbarData
        if (snack?.visuals?.message?.contains("REST OVER") == true) snack.dismiss()
    }

    // Keep screen awake whenever a workout is live
    val isWorkoutLive = activeWorkout != null
    DisposableEffect(isWorkoutLive) {
        val window = appContext.findActivity()?.window
        if (isWorkoutLive) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Request POST_NOTIFICATIONS on Android 13+ cleanly when a workout becomes live
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }
    val notificationPrefs = remember(appContext) {
        appContext.getSharedPreferences("notification_permission", android.content.Context.MODE_PRIVATE)
    }
    LaunchedEffect(isWorkoutLive) {
        if (isWorkoutLive && !notificationPrefs.getBoolean("asked", false) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPrefs.edit().putBoolean("asked", true).apply()
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        ThemeSoundEngine.init(appContext)
        AnimationAudioHook.onPlaySetCompleteCue = { style ->
            // Each animation always plays the sound effect matching its own theme!
            ThemeSoundEngine.play(SoundCue.EXERCISE_COMPLETE, theme = style.soundTheme)
        }
        AnimationAudioHook.onPlayPrBlastCue = {
            ThemeSoundEngine.play(SoundCue.PR_BLAST)
        }
    }

    LaunchedEffect(preferences.themeMode, preferences.soundEffectsEnabled) {
        ThemeSoundEngine.currentTheme = preferences.themeMode
        ThemeSoundEngine.soundEffectsEnabled = preferences.soundEffectsEnabled
    }

    LaunchedEffect(undo,activeWorkout?.workout?.id) {
        val row=undo ?: return@LaunchedEffect
        if(activeWorkout?.workout?.id!=row.workoutId) return@LaunchedEffect
        if(snackbarHostState.showSnackbar("Set removed · "+row.exerciseName,actionLabel="Undo",
            duration=androidx.compose.material3.SnackbarDuration.Long)==androidx.compose.material3.SnackbarResult.ActionPerformed)
            viewModel.undoSet(row)
    }
    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    IronLogTheme(themeMode = preferences.themeMode, cyberAccent = preferences.cyberAccent) {
        CompositionLocalProvider(LocalFullScreenEffectController provides fullScreenFx, com.antigravity.ironlog.ui.screens.LocalGym provides viewModel.gym) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = fullScreenFx.viewportScale
                            scaleY = fullScreenFx.viewportScale
                            translationX = fullScreenFx.viewportShakeX
                            translationY = fullScreenFx.viewportShakeY
                        }
                ) {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            CyberDrawerContent(
                                selectedTab = currentTab,
                                hasActiveWorkout = activeWorkout != null,
                                unlockedAchievementsCount = achievements.unlockedCount,
                                totalAchievementsCount = achievements.totalCount,
                                onSelectTab = { tab ->
                                    currentTab = tab
                                    scope.launch { drawerState.close() }
                                },
                                onClose = { scope.launch { drawerState.close() } }
                            )
                        }
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (preferences.themeMode == ThemeMode.ABYSSAL_METAL) {
                                AbyssalHellfireBackdrop(modifier = Modifier.fillMaxSize())
                            }
                            Scaffold(
                                containerColor = if (preferences.themeMode == ThemeMode.ABYSSAL_METAL) Color.Transparent else androidx.compose.material3.MaterialTheme.colorScheme.background,
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                contentWindowInsets = WindowInsets(0, 0, 0, 0)
                            ) { innerPadding ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                        .imePadding()
                                ) {
                    CyberCompactTopBar(
                        currentTab = currentTab,
                        hasActiveWorkout = activeWorkout != null,
                        onOpenMenu = { scope.launch { drawerState.open() } },
                        trailing = if (currentTab == SidebarTab.COACH_CHAT) {
                            {
                                androidx.compose.material3.IconButton(
                                    onClick = { viewModel.clearCoachChat() }
                                ) {
                                    androidx.compose.material3.Icon(
                                        imageVector = androidx.compose.material.icons.Icons.Rounded.DeleteSweep,
                                        contentDescription = "Clear chat",
                                        tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            null
                        }
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) {
                        when (currentTab) {
                            SidebarTab.PROFILE -> ProfileScreen(
                                history = completedWorkouts, onBody = { currentTab = SidebarTab.BODY_OVERVIEW }, onHistory = { currentTab = SidebarTab.HISTORY_CHARTS },
                                athleteName = preferences.athleteName,
                                measurements = bodyMeasurements,
                                weightLogs = weightLogs,
                                heaviestSets = stats.heaviestSets,
                                exerciseCatalog = exerciseCatalog,
                                achievements = achievements,
                                pinnedLiftNames = preferences.profilePinnedLifts,
                                pinnedAchievementIds = preferences.profilePinnedAchievements,
                                weightUnit = preferences.weightUnit,
                                calorieGoalMode = preferences.calorieGoalMode,
                                totalWorkouts = stats.totalWorkouts,
                                onUpdateAthleteName = { viewModel.setAthleteName(it) },
                                onUpdateManualBodyFat = { viewModel.saveManualBodyFat(it) },
                                onUpdatePinnedLifts = { viewModel.setProfilePinnedLifts(it) },
                                onUpdatePinnedAchievements = { viewModel.setProfilePinnedAchievements(it) },
                            )

                            SidebarTab.TEMPLATES -> WorkoutScreen(
                                history = completedWorkouts, arrangeFolders = viewModel::arrangeFolders,
                                previousPlans = viewModel.previousPlans.collectAsStateWithLifecycle().value,
                                activeWorkout = activeWorkout,
                                templates = templates,
                                scheduledWorkouts = scheduledWorkouts,
                                hasCompletedWorkoutToday = hasCompletedWorkoutToday,
                                templateFolders = preferences.templateFolders,
                                exerciseCatalog = exerciseCatalog,
                                personalRecords = stats.personalRecords,
                                userBodyWeightKg = latestUserWeightKg,
                                overloadSuggestions = overloadSuggestions,
                                preferences = preferences,
                                restTimerStateFlow = viewModel.restTimerState,
                                onOpenCoachChat = { currentTab = SidebarTab.COACH_CHAT },
                                onStartEmptyWorkout = { viewModel.startEmptyWorkout(it) },
                                onStartTemplate = { viewModel.startFromTemplate(it) },
                                onAssignScheduledDate = { dateIso, templateId ->
                                    viewModel.scheduleTemplateForDate(dateIso, templateId)
                                },
                                onScheduleRepeat = { startIso, templateId, intervalDays, wholeMonth ->
                                    viewModel.scheduleTemplateWithRepeat(startIso, templateId, intervalDays, wholeMonth)
                                },
                                onCopyCurrentWeekToNextWeek = {
                                    viewModel.copyCurrentWeekToNextWeek()
                                },
                                onCopyPreviousMonthInto = { targetMonth ->
                                    viewModel.copyPreviousMonthInto(targetMonth)
                                },
                                onClearScheduledDate = { dateIso ->
                                    viewModel.clearScheduledDate(dateIso)
                                },
                                onCreateTemplate = { title, sub, exs, folder ->
                                    viewModel.createCustomTemplate(title, sub, exs, folder)
                                },
                                onUpdateTemplate = { id, title, sub, exs, folder ->
                                    viewModel.updateTemplate(id, title, sub, exs, folder)
                                },
                                onCreateFolder = { viewModel.createTemplateFolder(it) },
                                onDeleteFolder = { viewModel.deleteTemplateFolder(it) },
                                onMoveTemplateToFolder = { id, folder ->
                                    viewModel.moveTemplateToFolder(id, folder)
                                },
                                onDeleteTemplate = { viewModel.deleteTemplate(it) },
                                onDeleteTemplateExercise = { viewModel.deleteTemplateExercise(it) },
                                openSettings = { currentTab=SidebarTab.SETTINGS },
                                onRenameWorkout = { viewModel.renameActiveWorkout(it) },
                                onFinishWorkout = { viewModel.finishActiveWorkout() },
                                onDiscardWorkout = { viewModel.discardActiveWorkout() },
                                onAddExercise = { name, group ->
                                    viewModel.addExerciseToActiveWorkout(name, group)
                                },
                                onAddCustomExercise = { name, group ->
                                    viewModel.addCustomExerciseAndInsert(name, group)
                                },
                                onApplyOverloadSuggestion = { viewModel.applyOverloadSuggestion(it) },
                                onUpdateExerciseNote = { name, note ->
                                    viewModel.updateExerciseNote(name, note)
                                },
                                onSetExerciseRestSeconds = { name, sec ->
                                    viewModel.setExerciseRestSeconds(name, sec)
                                },
                                onMoveExercise = { name, delta ->
                                    viewModel.moveActiveExercise(name, delta)
                                },
                                onAddSet = { name, group ->
                                    viewModel.addSetForExercise(name, group)
                                },
                                onUpdateSet = { set, weight, reps ->
                                    viewModel.updateSetValues(set, weight, reps)
                                },
                                onToggleSetCompleted = { viewModel.toggleSetCompleted(it) },
                                onDeleteSet = { viewModel.deleteSet(it) },
                                onRemoveExercise = { viewModel.removeExercise(it) },
                                onShowRestTimer = {
                                    val anchorId = activeWorkout?.sets
                                        ?.lastOrNull { it.isCompleted }?.id
                                        ?: activeWorkout?.sets?.firstOrNull()?.id
                                    viewModel.restTimerController.start(preferences.defaultRestSeconds, anchorSetId = anchorId)
                                },
                                onStartRestAtSet = { setId ->
                                    viewModel.startRestTimerAtSet(setId)
                                },
                                onSetCustomRestSeconds = { seconds ->
                                    viewModel.setCustomRestSeconds(seconds)
                                },
                                onToggleRestPause = { viewModel.restTimerController.togglePause() },
                                onAdjustRest = { viewModel.restTimerController.adjustSeconds(it) },
                                onSkipRest = { viewModel.restTimerController.skip() }
                            )

                            SidebarTab.COACH_CHAT -> CoachChatScreen(
                                messages = coachMessages,
                                hasActiveWorkout = activeWorkout != null,
                                onSendMessage = { viewModel.sendCoachMessage(it) },
                                onStartBlueprint = { bp ->
                                    viewModel.startCoachBlueprint(bp)
                                    if (activeWorkout == null) {
                                        currentTab = SidebarTab.TEMPLATES
                                    }
                                },
                                onSaveBlueprintAsTemplate = { bp ->
                                    viewModel.saveCoachBlueprintAsTemplate(bp)
                                }
                            )

                            SidebarTab.HISTORY_CHARTS -> HistoryChartsScreen(
                                catalog=exerciseCatalog,phase=preferences.calorieGoalMode.name,
                                weightLogs = weightLogs,
                                measurements = bodyMeasurements,
                                workouts = completedWorkouts,
                                outlierSetIds = outlierSetIds,
                                stats = stats,
                                weightUnit = preferences.weightUnit,
                                prTimeRange = preferences.prTimeRange,
                                onResumeWorkout = { id -> viewModel.resumeWorkout(id){currentTab=SidebarTab.TEMPLATES} },
                                onRepeatWorkout = { session ->
                                    viewModel.repeatWorkout(session)
                                    if (activeWorkout == null) {
                                        currentTab = SidebarTab.TEMPLATES
                                    }
                                },
                                onSaveAsTemplate = { viewModel.saveHistoryAsTemplate(it) },
                                onDeleteWorkout = { viewModel.deleteHistoryWorkout(it) },
                                onImportCsv = importLimited,
                                onSeedSampleWorkouts = { viewModel.seedSampleWorkouts() },
                                onNotify = { viewModel.notifyMessage(it) }
                            )

                            SidebarTab.BODY_OVERVIEW -> BodyOverviewScreen(
                                history=completedWorkouts, patterns=overloadSuggestions,
                                effort = effort,
                                measurements = bodyMeasurements,
                                weightLogs = weightLogs,
                                weeklyMuscleRecords = stats.weeklyMuscleRecords,
                                exerciseCatalog = exerciseCatalog,
                                achievements = achievements,
                                weightUnit = preferences.weightUnit,
                                calorieGoalMode = preferences.calorieGoalMode,
                                healthSteps = healthSteps,
                                isRefreshingSteps = isRefreshingSteps,
                                manualStepsToday = preferences.manualStepsToday,
                                dailyMaintenance = dailyMaintenance,
                                healthConnectManager = viewModel.healthConnectManager,
                                onSetWeeklyGoal = { viewModel.setWeeklyWorkoutGoal(it) },
                                onRefreshHealthSteps = { showFeedback -> viewModel.refreshHealthSteps(showFeedback) },
                                onSetManualSteps = { viewModel.setManualStepsToday(it) },
                                onSelectCalorieGoalMode = { viewModel.setCalorieGoalMode(it) },
                                onSetCustomCalorieDelta = { viewModel.setCustomCalorieDelta(it) },
                                onLogQuickWeight = { weight, note -> viewModel.logBodyWeight(weight, note) },
                                onDeleteWeightLog = { viewModel.deleteWeightLog(it) },
                                onSaveMeasurement = { w, h, waist, neck, hip, age, female ->
                                    viewModel.saveBodyMeasurement(w, h, waist, neck, hip, age, female)
                                },
                                onDeleteMeasurement = { viewModel.deleteBodyMeasurement(it) },
                                onInspectExercise = { exercise ->
                                    pendingInspectExercise = exercise
                                    currentTab = SidebarTab.EXERCISES
                                },
                                onNotify = { viewModel.notifyMessage(it) }
                            )

                            SidebarTab.EXERCISES -> ExercisesScreen(
                                catalog = exerciseCatalog,
                                personalRecords = stats.personalRecords,
                                userBodyWeightKg = weightLogs.firstOrNull()?.weightKg
                                    ?: bodyMeasurements.firstOrNull()?.weightKg
                                    ?: 78.0,
                                weightUnit = preferences.weightUnit,
                                hasActiveWorkout = activeWorkout != null,
                                initialSelectedExercise = pendingInspectExercise,
                                onClearInitialSelected = { pendingInspectExercise = null },
                                onAddCustomExercise = { name, group ->
                                    viewModel.addCustomExerciseOnly(name, group)
                                },
                                onAddExerciseToActiveWorkout = { name, group ->
                                    viewModel.addExerciseToActiveWorkout(name, group)
                                    currentTab = SidebarTab.TEMPLATES
                                }
                            )

                            SidebarTab.ACHIEVEMENTS -> AchievementsScreen(
                                pins=preferences.profilePinnedAchievements,update={viewModel.setProfilePinnedAchievements(it)},
                                overview = achievements
                            )

                            SidebarTab.SETTINGS -> SettingsScreen(
                                preferences = preferences,
                                exerciseCatalogCount = exerciseCatalog.size,
                                isSyncingDb = isSyncingDb,
                                onSetThemeMode = { viewModel.setThemeMode(it) },
                                onCyberAccent = { viewModel.setCyberAccent(it) },
                                onSetWeightUnit = { viewModel.setWeightUnit(it) },
                                onSetDefaultRestSeconds = { viewModel.setDefaultRestSeconds(it) },
                                onSetAutoStartRest = { viewModel.setAutoStartRestTimer(it) },
                                onSetPrTimeRange = { viewModel.setPrTimeRange(it) },
                                onSetCoachSuggestionsEnabled = { viewModel.setCoachSuggestionsEnabled(it) },
                                onSetCoachSuggestionFrequency = { viewModel.setCoachSuggestionFrequency(it) },
                                onSetCompletionAnimationsEnabled = { viewModel.setCompletionAnimationsEnabled(it) },
                                onSetCompletionAnimationMode = { viewModel.setCompletionAnimationMode(it) },
                                onToggleCompletionAnimation = { viewModel.toggleCompletionAnimation(it) },
                                onSetRestSound = viewModel::setRestSound,
                                onSetSoundEffectsEnabled = { viewModel.setSoundEffectsEnabled(it) },
                                onSetWeeklySummaryDayOfWeek = { viewModel.setWeeklySummaryDayOfWeek(it) },
                                onOpenWeeklySummaryNow = { viewModel.openWeeklySummaryNow() },
                                onSyncOnlineExercises = { viewModel.syncOnlineExerciseDatabase() },
                                onImportCsv = importLimited,
                                onBuildJsonExport = { viewModel.buildJsonExport() },
                                onBuildCsvExport = { viewModel.buildCsvExport() },
                                onImportJson = { viewModel.importJsonBackup(it) },
                                onSeedSampleWorkouts = { pack -> viewModel.seedSampleWorkouts(pack) },
                                onNotify = { viewModel.notifyMessage(it) }
                            )
                        }
                    }
                }
            }
                        }
        }
                }

                if (postWorkoutSummary == null && pendingSaveAsTemplate == null && activeWeeklySummary == null &&
                    pendingNewMonthCalendarCopy == null && activeWorkout == null) {
                    if (effort.recovery && latestSession > acknowledged && trophyQueue.isEmpty()) {
                        val dismissRecovery = {
                            acknowledged = latestSession
                            recoveryPrefs.edit().putLong("last", latestSession).apply()
                        }
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = dismissRecovery,
                            title = { androidx.compose.material3.Text("Time to recover?") },
                            text = { androidx.compose.material3.Text("${effort.high} sessions in a row averaged RPE 9.5–10. Recent repeated lifts have stalled. Consider a deload week or an extra rest day.") },
                            confirmButton = { androidx.compose.material3.TextButton(onClick = dismissRecovery) { androidx.compose.material3.Text("Got it") } }
                        )
                    }
                    trophyQueue.firstOrNull()?.let { trophy ->
                        com.antigravity.ironlog.ui.screens.TrophyPopup(trophy, trophyQueue.size - 1) {
                            viewModel.dismissTrophy(trophy.id)
                        }
                    }
                }

                // Post-Workout "YOU CRUSHED IT TODAY!" Summary Screen + Hardest Set RPE (1-10)
                postWorkoutSummary?.let { summary ->
                    PostWorkoutSummaryDialog(
                        onReview=viewModel::respond,
                        summary = summary,
                        weightUnit = preferences.weightUnit,
                        onSaveRpe = { setId, rpe -> viewModel.ratePostWorkoutHardestSetRpe(setId, rpe) },
                        onResume = { viewModel.resumeWorkout(summary.finishedWorkout.workout.id){currentTab=SidebarTab.TEMPLATES} },
                        onDone = { viewModel.dismissPostWorkoutSummary(it) }
                    )
                }

                pendingSaveAsTemplate?.let { finished ->
                    val sourceId = finished.workout.sourceTemplateId
                    if (sourceId != null) {
                        val title = templates.firstOrNull { it.template.id == sourceId }?.template?.title
                        AlertDialog(
                            onDismissRequest = viewModel::dismissSaveAsTemplatePrompt,
                            title = { Text("Update template?") },
                            text = {
                                Text("Apply this workout’s name, exercises, notes and set targets to “${title ?: finished.workout.name}”? " +
                                    "Your workout is already logged. Other templates will stay the same.")
                            },
                            confirmButton = {
                                TextButton(onClick = viewModel::confirmTemplateUpdate) { Text("Update template") }
                            },
                            dismissButton = {
                                TextButton(onClick = viewModel::dismissSaveAsTemplatePrompt) { Text("Keep original") }
                            }
                        )
                    } else SaveWorkoutAsTemplateDialog(
                        workout = finished,
                        existingFolders = preferences.templateFolders,
                        onConfirmSave = { title, folder ->
                            viewModel.confirmSaveFinishedAsTemplate(title, folder)
                        },
                        onDismiss = { viewModel.dismissSaveAsTemplatePrompt() }
                    )
                }

                // Weekly Summary Popup (fires automatically on chosen day of week or on demand from Settings)
                activeWeeklySummary?.let { report ->
                    WeeklySummaryDialog(
                        report = report,
                        weightUnit = preferences.weightUnit,
                        onDismiss = { viewModel.dismissWeeklySummary() }
                    )
                }

                // New Month Calendar Prompt: ask whether to copy previous month's routine calendar
                pendingNewMonthCalendarCopy?.let { prompt ->
                    NewMonthCalendarCopyDialog(
                        prompt = prompt,
                        onCopyRoutine = { viewModel.confirmCopyPreviousMonthCalendar() },
                        onDismiss = { viewModel.dismissNewMonthCalendarPrompt() }
                    )
                }

                // Top-level full-screen, non-touch-blocking 60fps takeover overlays
                FullScreenSetCompletionOverlay(
                    controller = fullScreenFx,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(9999f)
                )
                PrCelebrationOverlay(
                    event = fullScreenFx.activePrEvent,
                    onDismiss = { fullScreenFx.clearPrEvent() },
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(10000f)
                )
            }
        }
    }
}
