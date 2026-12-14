package com.antigravity.ironlog.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import com.antigravity.ironlog.ui.components.PrCelebrationOverlay
import com.antigravity.ironlog.ui.components.SidebarTab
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

@Composable
fun IronLogApp(viewModel: IronLogViewModel) {
    val activeWorkout by viewModel.activeWorkout.collectAsStateWithLifecycle()
    val completedWorkouts by viewModel.completedWorkouts.collectAsStateWithLifecycle()
    val templates by viewModel.workoutTemplates.collectAsStateWithLifecycle()
    val exerciseCatalog by viewModel.exerciseCatalog.collectAsStateWithLifecycle()
    val bodyMeasurements by viewModel.bodyMeasurements.collectAsStateWithLifecycle()
    val weightLogs by viewModel.weightLogs.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    val outlierSetIds by viewModel.outlierSetIds.collectAsStateWithLifecycle()
    val overloadSuggestions by viewModel.overloadSuggestions.collectAsStateWithLifecycle()
    val coachMessages by viewModel.coachMessages.collectAsStateWithLifecycle()
    val healthSteps by viewModel.healthSteps.collectAsStateWithLifecycle()
    val isRefreshingSteps by viewModel.isRefreshingSteps.collectAsStateWithLifecycle()
    val dailyMaintenance by viewModel.dailyMaintenance.collectAsStateWithLifecycle()
    val restTimerState by viewModel.restTimerState.collectAsStateWithLifecycle()
    val isSyncingDb by viewModel.isSyncingDb.collectAsStateWithLifecycle()

    val latestUserWeightKg = weightLogs.firstOrNull()?.weightKg
        ?: bodyMeasurements.firstOrNull()?.weightKg
        ?: 78.0

    var currentTab by rememberSaveable { mutableStateOf(SidebarTab.TEMPLATES) }
    var pendingInspectExercise by remember { mutableStateOf<ExerciseCatalogEntity?>(null) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val fullScreenFx = remember { FullScreenEffectController() }
    val appContext = LocalContext.current

    LaunchedEffect(Unit) {
        ThemeSoundEngine.init(appContext)
        AnimationAudioHook.onPlaySetCompleteCue = {
            ThemeSoundEngine.play(SoundCue.EXERCISE_COMPLETE)
        }
        AnimationAudioHook.onPlayPrBlastCue = {
            ThemeSoundEngine.play(SoundCue.PR_BLAST)
        }
    }

    LaunchedEffect(preferences.themeMode, preferences.soundEffectsEnabled) {
        ThemeSoundEngine.currentTheme = preferences.themeMode
        ThemeSoundEngine.soundEffectsEnabled = preferences.soundEffectsEnabled
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    IronLogTheme(themeMode = preferences.themeMode) {
        CompositionLocalProvider(LocalFullScreenEffectController provides fullScreenFx) {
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
                                        .displayCutoutPadding()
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
                                athleteName = preferences.athleteName,
                                measurements = bodyMeasurements,
                                weightLogs = weightLogs,
                                personalRecords = stats.personalRecords,
                                exerciseCatalog = exerciseCatalog,
                                achievements = achievements,
                                pinnedLiftNames = preferences.profilePinnedLifts,
                                pinnedAchievementIds = preferences.profilePinnedAchievements,
                                weightUnit = preferences.weightUnit,
                                calorieGoalMode = preferences.calorieGoalMode,
                                totalWorkouts = stats.totalWorkouts,
                                rpe11ModeEnabled = preferences.rpe11ModeEnabled,
                                onUpdateAthleteName = { viewModel.setAthleteName(it) },
                                onUpdateManualBodyFat = { viewModel.saveManualBodyFat(it) },
                                onUpdatePinnedLifts = { viewModel.setProfilePinnedLifts(it) },
                                onUpdatePinnedAchievements = { viewModel.setProfilePinnedAchievements(it) },
                                onToggleRpe11Mode = { viewModel.setRpe11ModeEnabled(it) }
                            )

                            SidebarTab.TEMPLATES -> WorkoutScreen(
                                activeWorkout = activeWorkout,
                                templates = templates,
                                templateFolders = preferences.templateFolders,
                                exerciseCatalog = exerciseCatalog,
                                personalRecords = stats.personalRecords,
                                userBodyWeightKg = latestUserWeightKg,
                                overloadSuggestions = overloadSuggestions,
                                preferences = preferences,
                                restTimerState = restTimerState,
                                onOpenCoachChat = { currentTab = SidebarTab.COACH_CHAT },
                                onStartEmptyWorkout = { viewModel.startEmptyWorkout(it) },
                                onStartTemplate = { viewModel.startFromTemplate(it) },
                                onCreateTemplate = { title, sub, exs, folder ->
                                    viewModel.createCustomTemplate(title, sub, exs, folder)
                                },
                                onCreateFolder = { viewModel.createTemplateFolder(it) },
                                onDeleteFolder = { viewModel.deleteTemplateFolder(it) },
                                onMoveTemplateToFolder = { id, folder ->
                                    viewModel.moveTemplateToFolder(id, folder)
                                },
                                onDeleteTemplate = { viewModel.deleteTemplate(it) },
                                onDeleteTemplateExercise = { viewModel.deleteTemplateExercise(it) },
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
                                workouts = completedWorkouts,
                                outlierSetIds = outlierSetIds,
                                stats = stats,
                                weightUnit = preferences.weightUnit,
                                prTimeRange = preferences.prTimeRange,
                                onRepeatWorkout = { session ->
                                    viewModel.repeatWorkout(session)
                                    if (activeWorkout == null) {
                                        currentTab = SidebarTab.TEMPLATES
                                    }
                                },
                                onSaveAsTemplate = { viewModel.saveHistoryAsTemplate(it) },
                                onDeleteWorkout = { viewModel.deleteHistoryWorkout(it) },
                                onImportCsv = { viewModel.importCsvWorkouts(it) },
                                onSeedSampleWorkouts = { viewModel.seedSampleWorkouts() },
                                onNotify = { viewModel.notifyMessage(it) }
                            )

                            SidebarTab.BODY_OVERVIEW -> BodyOverviewScreen(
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
                                overview = achievements
                            )

                            SidebarTab.SETTINGS -> SettingsScreen(
                                preferences = preferences,
                                exerciseCatalogCount = exerciseCatalog.size,
                                isSyncingDb = isSyncingDb,
                                onSetThemeMode = { viewModel.setThemeMode(it) },
                                onSetWeightUnit = { viewModel.setWeightUnit(it) },
                                onSetDefaultRestSeconds = { viewModel.setDefaultRestSeconds(it) },
                                onSetAutoStartRest = { viewModel.setAutoStartRestTimer(it) },
                                onSetPrTimeRange = { viewModel.setPrTimeRange(it) },
                                onSetCoachSuggestionsEnabled = { viewModel.setCoachSuggestionsEnabled(it) },
                                onSetCoachSuggestionFrequency = { viewModel.setCoachSuggestionFrequency(it) },
                                onSetCompletionAnimationsEnabled = { viewModel.setCompletionAnimationsEnabled(it) },
                                onSetCompletionAnimationMode = { viewModel.setCompletionAnimationMode(it) },
                                onToggleCompletionAnimation = { viewModel.toggleCompletionAnimation(it) },
                                onSetSoundEffectsEnabled = { viewModel.setSoundEffectsEnabled(it) },
                                onSyncOnlineExercises = { viewModel.syncOnlineExerciseDatabase() },
                                onImportCsv = { viewModel.importCsvWorkouts(it) },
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
