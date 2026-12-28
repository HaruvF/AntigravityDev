package com.antigravity.ironlog.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutTemplateWithExercises
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.CoachSuggestionFrequency
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.SetCompletionAnimationStyle
import com.antigravity.ironlog.data.model.TemplateExerciseDraft
import com.antigravity.ironlog.data.model.TemplateSetPlan
import com.antigravity.ironlog.data.model.UserPreferences
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.ui.components.AnimatedCompletionStatusBadge
import com.antigravity.ironlog.ui.components.CyberButton
import com.antigravity.ironlog.ui.components.CyberButtonShape
import com.antigravity.ironlog.ui.components.CyberCard
import com.antigravity.ironlog.ui.components.CyberChipShape
import com.antigravity.ironlog.ui.components.CyberOutlinedButton
import com.antigravity.ironlog.ui.components.CyberTonalButton
import com.antigravity.ironlog.ui.components.ExerciseDetailBottomSheet
import com.antigravity.ironlog.ui.components.ExerciseFinishAnimatedContainer
import com.antigravity.ironlog.ui.components.InlineRestDivider
import com.antigravity.ironlog.ui.components.InlineRestTimerBar
import com.antigravity.ironlog.ui.components.LocalFullScreenEffectController
import com.antigravity.ironlog.ui.components.PrCelebrationEvent
import com.antigravity.ironlog.ui.components.SetCompleteAnimationEvent
import com.antigravity.ironlog.ui.components.SetCompletionAnimationRouter
import com.antigravity.ironlog.ui.theme.accentInk
import com.antigravity.ironlog.ui.theme.CyberColors
import com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens
import com.antigravity.ironlog.util.ExercisePersonalRecord
import com.antigravity.ironlog.util.OverloadSuggestion
import com.antigravity.ironlog.util.ProgressiveOverloadEngine
import com.antigravity.ironlog.util.StatsCalculator
import com.antigravity.ironlog.data.local.ScheduledWorkoutEntity
import com.antigravity.ironlog.ui.components.TodayScheduledWorkoutCard
import com.antigravity.ironlog.ui.components.WorkoutCalendarCard
import com.antigravity.ironlog.util.SuggestionActionType
import com.antigravity.ironlog.util.TemplateDefaultsHelper
import com.antigravity.ironlog.viewmodel.RestTimerState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.LocalDate

@Composable
fun WorkoutScreen(
    previousPlans: Map<String, List<TemplateSetPlan>>,
    activeWorkout: WorkoutWithSets?,
    templates: List<WorkoutTemplateWithExercises>,
    scheduledWorkouts: List<ScheduledWorkoutEntity>,
    hasCompletedWorkoutToday: Boolean,
    templateFolders: List<String>,
    exerciseCatalog: List<ExerciseCatalogEntity>,
    personalRecords: List<ExercisePersonalRecord>,
    userBodyWeightKg: Double,
    overloadSuggestions: List<OverloadSuggestion>,
    preferences: UserPreferences,
    restTimerStateFlow: StateFlow<RestTimerState>,
    onOpenCoachChat: () -> Unit,
    onStartEmptyWorkout: (String) -> Unit,
    onStartTemplate: (WorkoutTemplateWithExercises) -> Unit,
    onAssignScheduledDate: (String, Long) -> Unit,
    onScheduleRepeat: (String, Long, Int, Boolean) -> Unit,
    onCopyCurrentWeekToNextWeek: () -> Unit,
    onCopyPreviousMonthInto: (java.time.YearMonth) -> Unit,
    onClearScheduledDate: (String) -> Unit,
    onCreateTemplate: (String, String, List<TemplateExerciseDraft>, String) -> Unit,
    onUpdateTemplate: (Long, String, String, List<TemplateExerciseDraft>, String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onMoveTemplateToFolder: (Long, String) -> Unit,
    onDeleteTemplate: (Long) -> Unit,
    onDeleteTemplateExercise: (Long) -> Unit,
    onRenameWorkout: (String) -> Unit,
    onFinishWorkout: () -> Unit,
    onDiscardWorkout: () -> Unit,
    onAddExercise: (String, MuscleGroup) -> Unit,
    onAddCustomExercise: (String, MuscleGroup) -> Unit,
    onApplyOverloadSuggestion: (OverloadSuggestion) -> Unit,
    onUpdateExerciseNote: (String, String) -> Unit,
    onSetExerciseRestSeconds: (String, Int?) -> Unit,
    onMoveExercise: (String, Int) -> Unit,
    onAddSet: (String, MuscleGroup) -> Unit,
    onUpdateSet: (ExerciseSetEntity, Double, Int) -> Unit,
    onToggleSetCompleted: (ExerciseSetEntity) -> Unit,
    onDeleteSet: (ExerciseSetEntity) -> Unit,
    onRemoveExercise: (String) -> Unit,
    onShowRestTimer: () -> Unit,
    onStartRestAtSet: (Long) -> Unit,
    onSetCustomRestSeconds: (Int) -> Unit,
    onToggleRestPause: () -> Unit,
    onAdjustRest: (Int) -> Unit,
    onSkipRest: () -> Unit
) {
    if (activeWorkout == null) {
        WorkoutTemplatesDashboard(
            previousPlans = previousPlans,
            templates = templates,
            scheduledWorkouts = scheduledWorkouts,
            hasCompletedWorkoutToday = hasCompletedWorkoutToday,
            templateFolders = templateFolders,
            exerciseCatalog = exerciseCatalog,
            personalRecords = personalRecords,
            overloadSuggestions = overloadSuggestions,
            weightUnit = preferences.weightUnit,
            coachSuggestionsEnabled = preferences.coachSuggestionsEnabled,
            onOpenCoachChat = onOpenCoachChat,
            onStartEmptyWorkout = onStartEmptyWorkout,
            onStartTemplate = onStartTemplate,
            onAssignScheduledDate = onAssignScheduledDate,
            onScheduleRepeat = onScheduleRepeat,
            onCopyCurrentWeekToNextWeek = onCopyCurrentWeekToNextWeek,
            onCopyPreviousMonthInto = onCopyPreviousMonthInto,
            onClearScheduledDate = onClearScheduledDate,
            onCreateTemplate = onCreateTemplate,
            onUpdateTemplate = onUpdateTemplate,
            onCreateFolder = onCreateFolder,
            onDeleteFolder = onDeleteFolder,
            onMoveTemplateToFolder = onMoveTemplateToFolder,
            onDeleteTemplate = onDeleteTemplate,
            onDeleteTemplateExercise = onDeleteTemplateExercise
        )
    } else {
        ActiveWorkoutContent(
            activeWorkout = activeWorkout,
            exerciseCatalog = exerciseCatalog,
            personalRecords = personalRecords,
            userBodyWeightKg = userBodyWeightKg,
            overloadSuggestions = overloadSuggestions,
            preferences = preferences,
            restTimerStateFlow = restTimerStateFlow,
            onRenameWorkout = onRenameWorkout,
            onFinishWorkout = onFinishWorkout,
            onDiscardWorkout = onDiscardWorkout,
            onAddExercise = onAddExercise,
            onAddCustomExercise = onAddCustomExercise,
            onApplyOverloadSuggestion = onApplyOverloadSuggestion,
            onUpdateExerciseNote = onUpdateExerciseNote,
            onSetExerciseRestSeconds = onSetExerciseRestSeconds,
            onMoveExercise = onMoveExercise,
            onAddSet = onAddSet,
            onUpdateSet = onUpdateSet,
            onToggleSetCompleted = onToggleSetCompleted,
            onDeleteSet = onDeleteSet,
            onRemoveExercise = onRemoveExercise,
            onShowRestTimer = onShowRestTimer,
            onStartRestAtSet = onStartRestAtSet,
            onSetCustomRestSeconds = onSetCustomRestSeconds,
            onToggleRestPause = onToggleRestPause,
            onAdjustRest = onAdjustRest,
            onSkipRest = onSkipRest
        )
    }
}

@Composable
private fun WorkoutTemplatesDashboard(
    previousPlans: Map<String, List<TemplateSetPlan>>,
    templates: List<WorkoutTemplateWithExercises>,
    scheduledWorkouts: List<ScheduledWorkoutEntity>,
    hasCompletedWorkoutToday: Boolean,
    templateFolders: List<String>,
    exerciseCatalog: List<ExerciseCatalogEntity>,
    personalRecords: List<ExercisePersonalRecord>,
    overloadSuggestions: List<OverloadSuggestion>,
    weightUnit: WeightUnit,
    coachSuggestionsEnabled: Boolean,
    onOpenCoachChat: () -> Unit,
    onStartEmptyWorkout: (String) -> Unit,
    onStartTemplate: (WorkoutTemplateWithExercises) -> Unit,
    onAssignScheduledDate: (String, Long) -> Unit,
    onScheduleRepeat: (String, Long, Int, Boolean) -> Unit,
    onCopyCurrentWeekToNextWeek: () -> Unit,
    onCopyPreviousMonthInto: (java.time.YearMonth) -> Unit,
    onClearScheduledDate: (String) -> Unit,
    onCreateTemplate: (String, String, List<TemplateExerciseDraft>, String) -> Unit,
    onUpdateTemplate: (Long, String, String, List<TemplateExerciseDraft>, String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onMoveTemplateToFolder: (Long, String) -> Unit,
    onDeleteTemplate: (Long) -> Unit,
    @Suppress("UNUSED_PARAMETER") onDeleteTemplateExercise: (Long) -> Unit
) {
    var showCreateTemplateDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showQuickStartDialog by remember { mutableStateOf(false) }
    var coachExpanded by rememberSaveable { mutableStateOf(false) }
    var templateToMove by remember { mutableStateOf<WorkoutTemplateWithExercises?>(null) }
    var templateToManage by remember { mutableStateOf<WorkoutTemplateWithExercises?>(null) }
    var templateToDelete by remember { mutableStateOf<WorkoutTemplateWithExercises?>(null) }
    var folderToDelete by remember { mutableStateOf<String?>(null) }
    // Default all folders collapsed on launch; track only explicitly expanded folders
    val expandedFolders = remember { mutableStateListOf<String>() }

    val todayIso = remember { LocalDate.now().toString() }
    // Clear today's workout highlight once the user has already completed a workout today
    val todayScheduledTemplate = remember(scheduledWorkouts, templates, todayIso, hasCompletedWorkoutToday) {
        if (hasCompletedWorkoutToday) {
            null
        } else {
            val scheduledId = scheduledWorkouts.firstOrNull { it.dateIso == todayIso }?.templateId
            if (scheduledId != null) templates.firstOrNull { it.template.id == scheduledId } else null
        }
    }

    // Keep manage dialog live when exercises inside a template are deleted
    val liveManagedTemplate = remember(templateToManage?.template?.id, templates) {
        templateToManage?.let { target ->
            templates.firstOrNull { it.template.id == target.template.id }
        }
    }

    val allFolderNames = remember(templateFolders, templates) {
        val fromTemplates = templates.map { it.template.folderName.trim() }.filter { it.isNotEmpty() }
        (templateFolders + fromTemplates).distinct()
    }
    val templatesByFolder = remember(templates) {
        templates.groupBy { it.template.folderName.trim() }
    }
    val uncategorized = templatesByFolder[""].orEmpty()

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // HIGHLIGHTED FIRST: Today's scheduled workout from the Workout Calendar!
        if (todayScheduledTemplate != null) {
            item(key = "today_scheduled_workout") {
                TodayScheduledWorkoutCard(
                    template = todayScheduledTemplate,
                    onStart = { onStartTemplate(todayScheduledTemplate) },
                    onClearToday = { onClearScheduledDate(todayIso) }
                )
            }
        }

        // Quick actions card (equal width, identical height, optically centered icon + label)
        item {
            CyberCard(accentColor = MaterialTheme.colorScheme.primary) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CyberButton(
                        onClick = { showQuickStartDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("WORKOUT", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    CyberTonalButton(
                        onClick = { showCreateTemplateDialog = true },
                        accentColor = MaterialTheme.colorScheme.secondary,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("TEMPLATE", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Interactive Workout Calendar (assign templates, repeat in +X days / whole month, copy week/month)
        item(key = "workout_calendar_card") {
            WorkoutCalendarCard(
                scheduledWorkouts = scheduledWorkouts,
                templates = templates,
                onAssignTemplate = onAssignScheduledDate,
                onScheduleRepeat = onScheduleRepeat,
                onCopyCurrentWeekToNextWeek = onCopyCurrentWeekToNextWeek,
                onCopyPreviousMonthInto = onCopyPreviousMonthInto,
                onClearDate = onClearScheduledDate
            )
        }

        // Progressive Overload Coach (collapsed by default)
        item {
            val rpe11Active = overloadSuggestions.any { it.isRpe11Mode }
            val coachAccent = if (rpe11Active) accentInk(Color(0xFFFF1E3C)) else MaterialTheme.colorScheme.tertiary
            CyberCard(
                accentColor = coachAccent,
                onClick = { coachExpanded = !coachExpanded }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = coachAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (rpe11Active) "RPE 11 COACH" else "OVERLOAD COACH",
                            style = MaterialTheme.typography.labelLarge,
                            color = coachAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (coachSuggestionsEnabled && overloadSuggestions.isNotEmpty()) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = CyberChipShape,
                                color = coachAccent.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "${overloadSuggestions.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = coachAccent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Icon(
                        imageVector = if (coachExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (coachExpanded) "Collapse" else "Expand",
                        tint = coachAccent
                    )
                }

                if (coachExpanded) {
                    Spacer(Modifier.height(10.dp))
                    CyberTonalButton(
                        onClick = onOpenCoachChat,
                        accentColor = coachAccent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Forum, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("OPEN COACH CHAT", maxLines = 1)
                    }

                    if (!coachSuggestionsEnabled) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Auto suggestions are turned off in Settings. Open Coach Chat anytime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (overloadSuggestions.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Log comparable sessions to see next targets.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Spacer(Modifier.height(10.dp))
                        overloadSuggestions.take(4).forEachIndexed { idx, sug ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                            val badgeColor = when (sug.actionType) {
                                SuggestionActionType.INCREASE_WEIGHT -> LocalRpeThemeTokens.current.positiveAccent
                                SuggestionActionType.TOP_SET_BACKOFF -> MaterialTheme.colorScheme.secondary
                                SuggestionActionType.ADD_SET -> MaterialTheme.colorScheme.primary
                                SuggestionActionType.ADD_REPS -> MaterialTheme.colorScheme.tertiary
                                SuggestionActionType.TEMPO_PAUSE -> accentInk(Color(0xFFA855F7))
                                SuggestionActionType.AMRAP_FINISHER -> accentInk(Color(0xFFFF5E3A))
                                SuggestionActionType.DELOAD_CHECK -> MaterialTheme.colorScheme.secondary
                                SuggestionActionType.RPE11_FAILURE -> accentInk(Color(0xFFFF1E3C))
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = CyberChipShape,
                                        color = badgeColor.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = sug.actionType.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColor,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = sug.exerciseName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = sug.headline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = badgeColor
                                )
                                Text(
                                    text = sug.rationale,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Folders & Routines Header + New Folder Button
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FOLDERS (${allFolderNames.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Hold any routine to move between folders",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(8.dp))
                CyberTonalButton(
                    onClick = { showCreateFolderDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(38.dp)
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("FOLDER", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }

        // Render each Folder section (collapsed by default on launch)
        allFolderNames.forEach { folderName ->
            val folderItems = templatesByFolder[folderName].orEmpty()
            val isExpanded = folderName in expandedFolders

            item(key = "folder_$folderName") {
                Surface(
                    shape = CyberButtonShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (isExpanded) expandedFolders.remove(folderName)
                            else expandedFolders.add(folderName)
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = folderName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = CyberChipShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${folderItems.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { folderToDelete = folderName },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove folder",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Icon(
                                imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (isExpanded) "Collapse" else "Expand",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (isExpanded) {
                if (folderItems.isEmpty()) {
                    item(key = "empty_$folderName") {
                        Text(
                            text = "Empty folder — tap & hold any routine to move it here.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                } else {
                    items(folderItems, key = { it.template.id }) { item ->
                        TemplateRoutineCard(
                            item = item,
                            onStart = { onStartTemplate(item) },
                            onMoveFolder = { templateToMove = item },
                            onManageExercises = { templateToManage = item },
                            onDelete = { templateToDelete = item }
                        )
                    }
                }
            }
        }

        // Uncategorized templates (if any)
        if (uncategorized.isNotEmpty()) {
            item(key = "folder_uncategorized") {
                Text(
                    text = "UNCATEGORIZED (${uncategorized.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(uncategorized, key = { it.template.id }) { item ->
                TemplateRoutineCard(
                    item = item,
                    onStart = { onStartTemplate(item) },
                    onMoveFolder = { templateToMove = item },
                    onManageExercises = { templateToManage = item },
                    onDelete = { templateToDelete = item }
                )
            }
        }
    }

    if (showQuickStartDialog) {
        var sessionName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickStartDialog = false },
            title = { Text("START WORKOUT") },
            text = {
                OutlinedTextField(
                    value = sessionName,
                    onValueChange = { sessionName = it },
                    label = { Text("Workout Name (e.g. Upper Power)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                CyberButton(onClick = {
                    showQuickStartDialog = false
                    onStartEmptyWorkout(sessionName.ifBlank { "Custom Session" })
                }) { Text("LAUNCH") }
            },
            dismissButton = {
                TextButton(onClick = { showQuickStartDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCreateFolderDialog) {
        var folderInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text("CREATE FOLDER") },
            text = {
                OutlinedTextField(
                    value = folderInput,
                    onValueChange = { if (it.length <= 28) folderInput = it },
                    label = { Text("Folder Name (e.g. Powerlifting)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                CyberButton(
                    enabled = folderInput.trim().isNotEmpty(),
                    onClick = {
                        onCreateFolder(folderInput.trim())
                        showCreateFolderDialog = false
                    }
                ) { Text("CREATE") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    templateToMove?.let { target ->
        AlertDialog(
            onDismissRequest = { templateToMove = null },
            title = { Text("MOVE \"${target.template.title}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf("") + allFolderNames).forEach { folder ->
                        val label = folder.ifBlank { "Uncategorized" }
                        val isCurrent = target.template.folderName.equals(folder, ignoreCase = true)
                        Surface(
                            onClick = {
                                onMoveTemplateToFolder(target.template.id, folder)
                                templateToMove = null
                            },
                            shape = CyberButtonShape,
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { templateToMove = null }) { Text("Close") }
            }
        )
    }

    val performedExerciseKeys = remember(personalRecords) {
        com.antigravity.ironlog.util.ExerciseSearchEngine.buildPerformedKeys(personalRecords)
    }

    liveManagedTemplate?.let { target ->
        TemplateEditorDialog(
            previousPlans = previousPlans,
            initialTemplate = target,
            catalog = exerciseCatalog,
            performedKeys = performedExerciseKeys,
            folders = allFolderNames,
            weightUnit = weightUnit,
            onDismiss = { templateToManage = null },
            onDeleteRoutine = {
                templateToManage = null
                templateToDelete = target
            },
            onSave = { title, subtitle, exercises, folder ->
                templateToManage = null
                onUpdateTemplate(target.template.id, title, subtitle, exercises, folder)
            }
        )
    }

    templateToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { templateToDelete = null },
            title = { Text("DELETE ROUTINE?") },
            text = { Text("Remove \"${target.template.title}\" from your folders?") },
            confirmButton = {
                CyberButton(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    onClick = {
                        onDeleteTemplate(target.template.id)
                        templateToDelete = null
                    }
                ) { Text("DELETE") }
            },
            dismissButton = {
                CyberOutlinedButton(onClick = { templateToDelete = null }) { Text("CANCEL") }
            }
        )
    }

    folderToDelete?.let { folder ->
        val count = templatesByFolder[folder].orEmpty().size
        AlertDialog(
            onDismissRequest = { folderToDelete = null },
            title = { Text("DELETE FOLDER?") },
            text = {
                Text(
                    if (count > 0) {
                        "Delete folder \"$folder\"? Its $count routine(s) will be kept under Uncategorized."
                    } else {
                        "Delete empty folder \"$folder\"?"
                    }
                )
            },
            confirmButton = {
                CyberButton(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    onClick = {
                        onDeleteFolder(folder)
                        expandedFolders.remove(folder)
                        folderToDelete = null
                    }
                ) { Text("DELETE") }
            },
            dismissButton = {
                CyberOutlinedButton(onClick = { folderToDelete = null }) { Text("CANCEL") }
            }
        )
    }

    if (showCreateTemplateDialog) {
        TemplateEditorDialog(
            previousPlans = previousPlans,
            initialTemplate = null,
            catalog = exerciseCatalog,
            performedKeys = performedExerciseKeys,
            folders = allFolderNames,
            weightUnit = weightUnit,
            onDismiss = { showCreateTemplateDialog = false },
            onDeleteRoutine = null,
            onSave = { title, subtitle, exercises, folder ->
                showCreateTemplateDialog = false
                onCreateTemplate(title, subtitle, exercises, folder)
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TemplateRoutineCard(
    item: WorkoutTemplateWithExercises,
    onStart: () -> Unit,
    onMoveFolder: () -> Unit,
    onManageExercises: () -> Unit,
    onDelete: () -> Unit
) {
    CyberCard(
        accentColor = if (item.template.isCustom) {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.primary
        },
        modifier = Modifier.combinedClickable(
            onClick = onStart,
            onLongClick = onMoveFolder
        )
    ) {
        if (LocalRpeThemeTokens.current.showForgedMetalRidge) {
            com.antigravity.ironlog.ui.components.ForgedPlanCrest()
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.template.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.template.isCustom) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = CyberChipShape,
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "CUSTOM",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                if (item.template.subtitle.isNotBlank()) {
                    Text(
                        text = item.template.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(5.dp))
                val preview = item.exercises
                    .sortedBy { it.orderIndex }
                    .joinToString(" • ") { ex ->
                        val plans = TemplateDefaultsHelper.decodeSetPlans(
                            spec = ex.setPlanSpec,
                            fallbackSets = ex.defaultSets,
                            fallbackReps = ex.defaultReps,
                            fallbackWeightKg = ex.defaultWeightKg
                        )
                        "${ex.exerciseName} (${TemplateDefaultsHelper.formatCompactSummary(plans)})"
                    }
                Text(
                    text = preview.ifEmpty { "Empty template — add exercises during session" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val tokens = LocalRpeThemeTokens.current
            val isPastel = tokens.mode == com.antigravity.ironlog.data.model.ThemeMode.PASTEL_POP
            Spacer(Modifier.width(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onManageExercises,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Manage exercises",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onMoveFolder,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.DriveFileMove,
                        contentDescription = "Move to folder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete template",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
                if (isPastel) {
                    CyberTonalButton(
                        onClick = onStart,
                        shapeOverride = CircleShape,
                        pastelShadowX = 1.5.dp,
                        pastelShadowY = 2.5.dp,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Text("RUN", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                } else {
                    CyberTonalButton(
                        onClick = onStart,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("RUN", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun TemplateEditorDialog(
    previousPlans: Map<String, List<TemplateSetPlan>>,
    initialTemplate: WorkoutTemplateWithExercises?,
    catalog: List<ExerciseCatalogEntity>,
    performedKeys: Set<String>,
    folders: List<String>,
    weightUnit: WeightUnit,
    onDismiss: () -> Unit,
    onDeleteRoutine: (() -> Unit)?,
    onSave: (String, String, List<TemplateExerciseDraft>, String) -> Unit
) {
    val isEditing = initialTemplate != null
    var title by remember(initialTemplate?.template?.id) {
        mutableStateOf(initialTemplate?.template?.title.orEmpty())
    }
    var subtitle by remember(initialTemplate?.template?.id) {
        mutableStateOf(initialTemplate?.template?.subtitle.orEmpty())
    }
    var selectedFolder by remember(initialTemplate?.template?.id) {
        mutableStateOf(initialTemplate?.template?.folderName ?: folders.firstOrNull().orEmpty())
    }
    val selectedExercises = remember(initialTemplate?.template?.id) {
        mutableStateListOf<TemplateExerciseDraft>().apply {
            if (initialTemplate != null) {
                initialTemplate.exercises
                    .sortedBy { it.orderIndex }
                    .forEach { ex ->
                        val decoded = TemplateDefaultsHelper.decodeSetPlans(
                            spec = ex.setPlanSpec,
                            fallbackSets = ex.defaultSets,
                            fallbackReps = ex.defaultReps,
                            fallbackWeightKg = ex.defaultWeightKg
                        )
                        add(
                            TemplateExerciseDraft(
                                name = ex.exerciseName,
                                muscleGroup = MuscleGroup.fromNameOrDefault(ex.muscleGroup),
                                defaultSets = decoded.size,
                                defaultReps = decoded.last().reps,
                                defaultWeightKg = decoded.maxOf { it.weightKg },
                                notes = ex.notes,
                                setPlans = decoded
                            )
                        )
                    }
            }
        }
    }

    var exerciseSearch by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<ExerciseCatalogEntity?>(null) }
    pending?.let { ex ->
        TemplateSetup(ex, previousPlans[ex.name.lowercase()]?.filterNot { it.isWarmup }?.maxOfOrNull { it.weightKg }, weightUnit,
            close = { pending = null }) { draft ->
            selectedExercises.add(draft)
            if (ex.isCustom) exerciseSearch = ""
            pending = null
        }
    }
    var isSearchingExercises by remember { mutableStateOf(false) }
    var searchGroupFilter by remember { mutableStateOf<MuscleGroup?>(null) }
    var customGroup by remember { mutableStateOf(MuscleGroup.FULL_BODY) }

    val matchingCatalog = rememberCatalogResults(catalog, performedKeys, exerciseSearch, searchGroupFilter).take(80)

    val searchListState = rememberLazyListState()
    LaunchedEffect(exerciseSearch, searchGroupFilter, isSearchingExercises) {
        if (isSearchingExercises) {
            searchListState.scrollToItem(0)
        }
    }

    val tokens = LocalRpeThemeTokens.current
    val surfaceBg = if (tokens.mode == com.antigravity.ironlog.data.model.ThemeMode.PASTEL_POP) {
        CyberColors.PastelCream
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = if (tokens.mode == com.antigravity.ironlog.data.model.ThemeMode.PASTEL_POP) {
        CyberColors.PastelPlum
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    }

    Dialog(
        onDismissRequest = {
            if (isSearchingExercises) {
                isSearchingExercises = false
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = tokens.cardShape,
                color = surfaceBg,
                border = BorderStroke(tokens.cardBorderWidth, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.95f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                    // Header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isSearchingExercises) {
                                IconButton(
                                    onClick = { isSearchingExercises = false },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back to template",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                text = when {
                                    isSearchingExercises -> "ADD EXERCISES"
                                    isEditing -> "EDIT TEMPLATE"
                                    else -> "CREATE TEMPLATE"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSearchingExercises) {
                            CyberTonalButton(
                                onClick = { isSearchingExercises = false },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("DONE (${selectedExercises.size})", style = MaterialTheme.typography.labelSmall)
                            }
                        } else {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )

                    if (isSearchingExercises) {
                        // TOP-VISIBLE KEYBOARD-SAFE SEARCH MODE:
                        // Search bar pinned at top, #1 top match immediately at index 0 with zero scrolling!
                        OutlinedTextField(
                            value = exerciseSearch,
                            onValueChange = { exerciseSearch = it },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = if (exerciseSearch.isNotEmpty()) {
                                {
                                    IconButton(onClick = { exerciseSearch = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                    }
                                }
                            } else null,
                            placeholder = { Text("Search DB or type custom...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            shape = CyberButtonShape,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(4.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            FilterChip(
                                selected = searchGroupFilter == null,
                                onClick = { searchGroupFilter = null },
                                label = { Text("All", style = MaterialTheme.typography.labelSmall) }
                            )
                            MuscleGroup.entries.forEach { group ->
                                FilterChip(
                                    selected = searchGroupFilter == group,
                                    onClick = {
                                        searchGroupFilter = if (searchGroupFilter == group) null else group
                                    },
                                    label = { Text(group.displayName, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))

                        LazyColumn(
                            state = searchListState,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            // Top matching exercises ALWAYS render FIRST at index 0!
                            items(matchingCatalog, key = { it.id }) { ex ->
                                val group = MuscleGroup.fromNameOrDefault(ex.muscleGroup)
                                val isPerformed = com.antigravity.ironlog.util.ExerciseDeduplicator.canonicalKey(ex.name) in performedKeys
                                val previous = previousPlans[ex.name.lowercase()].orEmpty()
                                val addedCount = selectedExercises.count { it.name.equals(ex.name, ignoreCase = true) }
                                val cleanEquip = ex.equipment.takeUnless { it.contains("import", ignoreCase = true) || it.isBlank() }
                                Surface(
                                    shape = CyberChipShape,
                                    color = if (addedCount > 0) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (addedCount > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                        else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            pending = ex
                                        }
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = ex.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (isPerformed) {
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                    ) {
                                                        Text(
                                                            text = "LOGGED",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = buildString {
                                                    append(group.displayName)
                                                    if (cleanEquip != null) append(" • $cleanEquip")
                                                    when {
                                                        previous.isNotEmpty() -> append(" • Last time: ${TemplateDefaultsHelper.formatCompactSummary(previous, weightUnit)}")
                                                        ex.isCompound -> append(" • 3 × 5")
                                                        else -> append(" • 3 × 8")
                                                    }
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        if (addedCount > 0) {
                                            Surface(
                                                shape = CyberChipShape,
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                            ) {
                                                Text(
                                                    text = "+$addedCount",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Add exercise",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Custom exercise creator placed AFTER matching catalog results so top hits are NEVER pushed down!
                            if (exerciseSearch.isNotBlank() &&
                                matchingCatalog.none { it.name.equals(exerciseSearch.trim(), ignoreCase = true) }
                            ) {
                                item(key = "create_custom_inline") {
                                    Surface(
                                        shape = CyberChipShape,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(10.dp)
                                        ) {
                                            Text(
                                                text = "CREATE CUSTOM EXERCISE",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.horizontalScroll(rememberScrollState())
                                            ) {
                                                MuscleGroup.entries.forEach { g ->
                                                    FilterChip(
                                                        selected = customGroup == g,
                                                        onClick = { customGroup = g },
                                                        label = { Text(g.displayName, style = MaterialTheme.typography.labelSmall) }
                                                    )
                                                }
                                            }
                                            CyberTonalButton(
                                                onClick = {
                                                    pending = ExerciseCatalogEntity(name = exerciseSearch.trim(),
                                                        muscleGroup = customGroup.name, isCustom = true,
                                                        isCompound = TemplateDefaultsHelper.isHeavyCompoundMovement(exerciseSearch))
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = "Create & Add \"${exerciseSearch.trim()}\"",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // TEMPLATE EDITOR MODE: metadata + folder + add exercise CTA + reorderable exercises with per-set weight & reps editing!
                        ExerciseOrderArea(
                            names = selectedExercises.map { it.name },
                            completed = emptySet(),
                            headerCount = 2,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            onMove = { from, to -> selectedExercises.add(to, selectedExercises.removeAt(from)) }
                        ) { drag, list ->
                        LazyColumn(
                            state = list,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item(key = "template_meta_fields") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = title,
                                        onValueChange = { title = it },
                                        label = { Text("Workout Name *") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = subtitle,
                                        onValueChange = { subtitle = it },
                                        label = { Text("Focus / Notes (optional)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (folders.isNotEmpty()) {
                                        Text(
                                            text = "FOLDER",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.horizontalScroll(rememberScrollState())
                                        ) {
                                            FilterChip(
                                                selected = selectedFolder.isEmpty(),
                                                onClick = { selectedFolder = "" },
                                                label = { Text("None", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                            )
                                            folders.forEach { folder ->
                                                FilterChip(
                                                    selected = selectedFolder == folder,
                                                    onClick = { selectedFolder = folder },
                                                    label = { Text(folder, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                                )
                                            }
                                        }
                                    }
                                    CyberTonalButton(
                                        onClick = { isSearchingExercises = true },
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("ADD / SEARCH EXERCISES", maxLines = 1)
                                    }
                                }
                            }

                            item(key = "exercises_header") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp)
                                ) {
                                    Text(
                                        text = "EXERCISES (${selectedExercises.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (selectedExercises.size > 1) {
                                        Text(
                                            text = "Hold and drag to reorder",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (selectedExercises.isEmpty()) {
                                item(key = "empty_exercises_hint") {
                                    Surface(
                                        shape = CyberChipShape,
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Tap \"ADD / SEARCH EXERCISES\" above to build your routine. Choose your working weight and optional warmups. Edit each set below.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(selectedExercises) { idx, draft ->
                                    val plans = draft.resolvedSetPlans()
                                    var revision by remember(draft.name) { mutableStateOf(0) }
                                    val entry = remember(catalog, draft.name) { catalog.find { it.name == draft.name } }
                                    var rebuilding by remember(draft.name) { mutableStateOf(false) }
                                    if (rebuilding && entry?.isCompound == true) {
                                        val work = plans.firstOrNull { !it.isWarmup } ?: plans.first()
                                        WarmupPreview(work.weightKg, weightUnit, entry.usesBar(), false, { rebuilding = false }) { updated ->
                                            selectedExercises[idx] = draft.copy(defaultSets = updated.size,
                                                defaultReps = updated.last().reps, defaultWeightKg = updated.maxOf { it.weightKg },
                                                setPlans = updated)
                                            revision++
                                            rebuilding = false
                                        }
                                    }
                                    Surface(
                                        shape = CyberChipShape,
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.weight(1f)
                                                    .then(dragHandle(drag, idx, selectedExercises.size))) {
                                                    Text(
                                                        text = "${idx + 1}. ${draft.name}",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${draft.muscleGroup.displayName} • ${TemplateDefaultsHelper.formatCompactSummary(plans, weightUnit)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = {
                                                            if (idx > 0) {
                                                                val moved = selectedExercises.removeAt(idx)
                                                                selectedExercises.add(idx - 1, moved)
                                                            }
                                                        },
                                                        enabled = idx > 0,
                                                        modifier = Modifier.size(30.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.KeyboardArrowUp,
                                                            contentDescription = "Move up",
                                                            tint = if (idx > 0) MaterialTheme.colorScheme.primary
                                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            if (idx < selectedExercises.lastIndex) {
                                                                val moved = selectedExercises.removeAt(idx)
                                                                selectedExercises.add(idx + 1, moved)
                                                            }
                                                        },
                                                        enabled = idx < selectedExercises.lastIndex,
                                                        modifier = Modifier.size(30.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                                            contentDescription = "Move down",
                                                            tint = if (idx < selectedExercises.lastIndex) MaterialTheme.colorScheme.primary
                                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { selectedExercises.removeAt(idx) },
                                                        modifier = Modifier.size(30.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.DeleteOutline,
                                                            contentDescription = "Remove exercise",
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            // Individual Set Table Header
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 2.dp)
                                            ) {
                                                Text(
                                                    text = "SET",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.width(34.dp),
                                                    textAlign = TextAlign.Center
                                                )
                                                Text(
                                                    text = "WEIGHT (${weightUnit.symbol.uppercase()})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f),
                                                    textAlign = TextAlign.Center
                                                )
                                                Text(
                                                    text = "REPS",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(0.85f),
                                                    textAlign = TextAlign.Center
                                                )
                                                Spacer(Modifier.width(28.dp))
                                            }

                                            // Individual Editable Sets
                                            plans.forEachIndexed { setIdx, setPlan ->
                                                key(revision, "${idx}_${draft.name}_set_${setIdx}_${plans.size}") {
                                                    TemplateIndividualSetRow(
                                                        setNumber = setIdx + 1,
                                                        plan = setPlan,
                                                        weightUnit = weightUnit,
                                                        canRemove = setPlan.isWarmup || plans.count { !it.isWarmup } > 1,
                                                        onUpdate = { newWeightKg, newReps ->
                                                            val updatedPlans = plans.toMutableList()
                                                            updatedPlans[setIdx] = setPlan.copy(
                                                                reps = newReps.coerceAtLeast(0),
                                                                weightKg = newWeightKg.coerceAtLeast(0.0)
                                                            )
                                                            selectedExercises[idx] = draft.copy(
                                                                defaultSets = updatedPlans.size,
                                                                defaultReps = updatedPlans.last().reps,
                                                                defaultWeightKg = updatedPlans.maxOf { it.weightKg },
                                                                setPlans = updatedPlans
                                                            )
                                                        },
                                                        onRemove = {
                                                            if (plans.size > 1) {
                                                                val updatedPlans = plans.toMutableList().apply { removeAt(setIdx) }
                                                                selectedExercises[idx] = draft.copy(
                                                                    defaultSets = updatedPlans.size,
                                                                    defaultReps = updatedPlans.last().reps,
                                                                    defaultWeightKg = updatedPlans.maxOf { it.weightKg },
                                                                    setPlans = updatedPlans
                                                                )
                                                            }
                                                        }
                                                    )
                                                }
                                            }

                                            if (draft.notes.isNotBlank()) {
                                                Text(
                                                    text = draft.notes,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (entry?.isCompound == true && plans.none { it.tags and 4 != 0 }) {
                                                TextButton(onClick = { rebuilding = true }) { Text("Build warmup sets") }
                                            }
                                            if (plans.size < 12) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            val last = plans.lastOrNull() ?: TemplateSetPlan(10, 0.0)
                                                            val updatedPlans = plans + last
                                                            selectedExercises[idx] = draft.copy(
                                                                defaultSets = updatedPlans.size,
                                                                defaultReps = updatedPlans.last().reps,
                                                                defaultWeightKg = updatedPlans.maxOf { it.weightKg },
                                                                setPlans = updatedPlans
                                                            )
                                                        }
                                                ) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.Center,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(vertical = 5.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Add,
                                                            contentDescription = "Add set",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(
                                                            text = "ADD SET",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )

                        // Sticky Action Footer
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (onDeleteRoutine != null) {
                                TextButton(onClick = onDeleteRoutine) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            } else {
                                TextButton(onClick = onDismiss) {
                                    Text("Cancel")
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (onDeleteRoutine != null) {
                                    TextButton(onClick = onDismiss) {
                                        Text("Cancel")
                                    }
                                }
                                CyberButton(
                                    enabled = title.isNotBlank(),
                                    onClick = {
                                        onSave(
                                            title.trim(),
                                            subtitle.trim(),
                                            selectedExercises.toList(),
                                            selectedFolder
                                        )
                                    }
                                ) {
                                    Text(if (isEditing) "SAVE CHANGES" else "SAVE")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateIndividualSetRow(
    setNumber: Int,
    plan: TemplateSetPlan,
    weightUnit: WeightUnit,
    canRemove: Boolean,
    onUpdate: (weightKg: Double, reps: Int) -> Unit,
    onRemove: () -> Unit
) {
    var weightText by remember(setNumber, weightUnit) {
        mutableStateOf(
            if (plan.weightKg <= 0.0) "0" else weightUnit.formatInput(plan.weightKg)
        )
    }
    var repsText by remember(setNumber) {
        mutableStateOf(plan.reps.toString())
    }

    val fieldBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val fieldBorder = MaterialTheme.colorScheme.outlineVariant
    val textColor = MaterialTheme.colorScheme.onSurface

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            modifier = Modifier
                .width(34.dp)
                .height(32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = when (plan.tags) { 1 -> "W$setNumber"; 2 -> "T"; 4 -> "B"; else -> "$setNumber" },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Editable Weight box
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = fieldBg,
            border = BorderStroke(1.dp, fieldBorder),
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp)
            ) {
                BasicTextField(
                    value = weightText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() || it == '.' }.take(6)
                        weightText = cleaned
                        val parsedUnit = cleaned.toDoubleOrNull() ?: 0.0
                        val kgVal = weightUnit.toKg(parsedUnit).coerceAtLeast(0.0)
                        onUpdate(kgVal, plan.reps)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(
                        color = textColor,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Editable Reps box
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = fieldBg,
            border = BorderStroke(1.dp, fieldBorder),
            modifier = Modifier
                .weight(0.85f)
                .height(32.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp)
            ) {
                BasicTextField(
                    value = repsText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() }.take(3)
                        repsText = cleaned
                        val repsVal = cleaned.toIntOrNull()?.coerceIn(1, 100) ?: 1
                        onUpdate(plan.weightKg, repsVal)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(
                        color = textColor,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        IconButton(
            onClick = onRemove,
            enabled = canRemove,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove set $setNumber",
                tint = if (canRemove) MaterialTheme.colorScheme.onSurfaceVariant else Color.Transparent,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveWorkoutContent(
    activeWorkout: WorkoutWithSets,
    exerciseCatalog: List<ExerciseCatalogEntity>,
    personalRecords: List<ExercisePersonalRecord>,
    userBodyWeightKg: Double,
    overloadSuggestions: List<OverloadSuggestion>,
    preferences: UserPreferences,
    restTimerStateFlow: StateFlow<RestTimerState>,
    onRenameWorkout: (String) -> Unit,
    onFinishWorkout: () -> Unit,
    onDiscardWorkout: () -> Unit,
    onAddExercise: (String, MuscleGroup) -> Unit,
    onAddCustomExercise: (String, MuscleGroup) -> Unit,
    onApplyOverloadSuggestion: (OverloadSuggestion) -> Unit,
    onUpdateExerciseNote: (String, String) -> Unit,
    onSetExerciseRestSeconds: (String, Int?) -> Unit,
    onMoveExercise: (String, Int) -> Unit,
    onAddSet: (String, MuscleGroup) -> Unit,
    onUpdateSet: (ExerciseSetEntity, Double, Int) -> Unit,
    onToggleSetCompleted: (ExerciseSetEntity) -> Unit,
    onDeleteSet: (ExerciseSetEntity) -> Unit,
    onRemoveExercise: (String) -> Unit,
    onShowRestTimer: () -> Unit,
    onStartRestAtSet: (Long) -> Unit,
    onSetCustomRestSeconds: (Int) -> Unit,
    onToggleRestPause: () -> Unit,
    onAdjustRest: (Int) -> Unit,
    onSkipRest: () -> Unit
) {
    val weightUnit = preferences.weightUnit
    val defaultRestSeconds = preferences.defaultRestSeconds
    val coachSuggestionsEnabled = preferences.coachSuggestionsEnabled
    val coachSuggestionFrequency = preferences.coachSuggestionFrequency

    var swapSet by remember { mutableStateOf<ExerciseSetEntity?>(null) }
    var showExerciseSheet by remember { mutableStateOf(false) }
    var inspectedExercise by remember { mutableStateOf<ExerciseCatalogEntity?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showFinishDialog by remember { mutableStateOf(false) }
    val fullScreenFx = LocalFullScreenEffectController.current
    val exerciseAnimEvents = remember { mutableStateMapOf<String, SetCompleteAnimationEvent>() }
    var animNonce by remember { mutableIntStateOf(0) }

    fun triggerSetCompleteAnimation(
        exerciseName: String,
        overrideStyle: SetCompletionAnimationStyle? = null,
        isWorkoutComplete: Boolean = false
    ) {
        val style = overrideStyle
            ?: if (isWorkoutComplete && preferences.completionAnimationsEnabled) {
                preferences.themeMode.defaultAnimation
            } else {
                SetCompletionAnimationRouter.resolveStyle(preferences, animNonce++)
            }
            ?: return
        val ev = fullScreenFx.triggerSetCompleteAnimation(
            style = style,
            exerciseName = exerciseName,
            isWorkoutComplete = isWorkoutComplete
        )
        exerciseAnimEvents[exerciseName] = ev
    }

    val catalogByName = remember(exerciseCatalog) {
        exerciseCatalog.associateBy { it.name.lowercase() }
    }

    // Group exercises ordered by user-defined exerciseOrder, then insertion ID
    val groupedExercises = remember(activeWorkout.sets) {
        activeWorkout.sets
            .groupBy { it.exerciseName }
            .entries
            .sortedWith(
                compareBy<Map.Entry<String, List<ExerciseSetEntity>>> { entry ->
                    entry.value.minOf { it.exerciseOrder }
                }.thenBy { entry ->
                    entry.value.minOf { it.id }
                }
            )
            .map { (name, sets) ->
                val sorted = sets.sortedBy { it.setNumber }
                val group = MuscleGroup.fromNameOrDefault(sorted.first().muscleGroup)
                Triple(name, group, sorted)
            }
    }

    // Select which exercises receive Coach suggestions based on Settings toggle & frequency
    val activeSuggestionsByExercise = remember(
        groupedExercises,
        activeWorkout.workout,
        overloadSuggestions,
        coachSuggestionsEnabled,
        coachSuggestionFrequency
    ) {
        if (!coachSuggestionsEnabled) {
            emptyMap()
        } else {
            val matched = groupedExercises.mapIndexedNotNull { idx, (name, _, _) ->
                val rows = groupedExercises[idx].third
                val sug = overloadSuggestions.firstOrNull { it.exerciseName == name } ?: return@mapIndexedNotNull null
                val template = activeWorkout.workout.sourceTemplateId != null
                val engine = ProgressiveOverloadEngine
                if (engine.special.containsMatchIn(activeWorkout.workout.name) ||
                    rows.none { !it.isWarmup && it.tags and 24 == sug.variation } ||
                    (template && rows.none { engine.range(it.notes)!=null }) ||
                    (sug.canApply && engine.applicable(sug,rows,template).isEmpty())) null
                else Triple(name,sug,idx)
            }
            val maxAllowed = when (coachSuggestionFrequency) {
                CoachSuggestionFrequency.LOW -> 1
                CoachSuggestionFrequency.MEDIUM -> if (matched.size <= 3) minOf(2, matched.size) else 3
                CoachSuggestionFrequency.HIGH -> matched.size
            }
            matched
                .sortedWith(compareByDescending<Triple<String, OverloadSuggestion, Int>> { it.second.priorityScore }.thenBy { it.third })
                .take(maxAllowed)
                .associate { it.first to it.second }
        }
    }

    // Only react to timer visibility & anchor changes (NOT every 1-second tick!)
    val restAnchorInfo by remember(restTimerStateFlow) {
        restTimerStateFlow
            .map { it.isVisible to it.anchorSetId }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false to null)
    val isRestTimerVisible = restAnchorInfo.first
    val restAnchorSetId = restAnchorInfo.second

    val effectiveRestAnchorSetId = remember(isRestTimerVisible, restAnchorSetId, activeWorkout.sets) {
        if (!isRestTimerVisible) {
            null
        } else {
            val anchor = restAnchorSetId
            if (anchor != null && activeWorkout.sets.any { it.id == anchor }) {
                anchor
            } else {
                activeWorkout.sets.lastOrNull { it.isCompleted }?.id
                    ?: activeWorkout.sets.firstOrNull()?.id
            }
        }
    }

    val sessionId = activeWorkout.workout.id
    val context = androidx.compose.ui.platform.LocalContext.current
    activeWorkout.workout.sourceTemplateId?.let { templateId ->
        val prefs = remember { context.getSharedPreferences("next_workout_notes", 0) }
        var note by remember(sessionId) { mutableStateOf(prefs.getString(templateId.toString(), null)) }
        fun dismissNote() {
            prefs.edit().remove(templateId.toString()).apply()
            note = null
        }
        note?.let { message ->
            AlertDialog(onDismissRequest = { dismissNote() },
                title = { Text("Notes for " + activeWorkout.workout.name) },
                text = { Text(message, Modifier.verticalScroll(rememberScrollState())) },
                confirmButton = { TextButton(onClick = { dismissNote() }) { Text("Got it") } })
        }
    }
    var completedLift by remember(sessionId) { mutableStateOf<String?>(null) }
    ExerciseOrderArea(
        names = groupedExercises.map { it.first },
        completed = groupedExercises.filter { it.third.all { row -> row.isCompleted } }.map { it.first }.toSet(),
        headerCount = 1,
        modifier = Modifier.fillMaxSize(),
        onMove = { from, to -> onMoveExercise(groupedExercises[from].first, to - from) }
    ) { drag, list ->
        var extraSpace by remember(sessionId) { mutableStateOf(0.dp) }
        val density = androidx.compose.ui.platform.LocalDensity.current
        LaunchedEffect(completedLift, groupedExercises) {
            val name = completedLift ?: return@LaunchedEffect
            val index = groupedExercises.indexOfFirst { it.first == name }
            if (index < 0 || groupedExercises[index].third.any { !it.isCompleted }) return@LaunchedEffect
            val next = (index + 1 until groupedExercises.size).firstOrNull { i ->
                groupedExercises[i].third.any { !it.isCompleted }
            }
            if (next != null) {
                val target = next + 1 // The workout header occupies item zero.
                extraSpace = 0.dp
                androidx.compose.runtime.withFrameNanos { }
                list.scrollToItem(target)
                val offset = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }?.offset ?: 0
                if (offset > 0) {
                    // A short final exercise needs enough trailing space to reach the top.
                    extraSpace = with(density) { offset.toDp() }
                    androidx.compose.runtime.withFrameNanos { }
                    list.scrollToItem(target)
                }
            }
            completedLift = null
        }
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 14.dp + extraSpace),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "active_workout_header") {
                CyberCard(accentColor = MaterialTheme.colorScheme.secondary) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showRenameDialog = true }
                        ) {
                            Text(
                                text = activeWorkout.workout.name,
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Rename",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onShowRestTimer) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "Start rest timer",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LiveElapsedMetricPill(
                            workoutId = activeWorkout.workout.id,
                            startedAtEpochMs = activeWorkout.workout.startedAtEpochMs,
                            modifier = Modifier.weight(1f)
                        )
                        SessionMetricPill(
                            label = "SETS",
                            value = "${activeWorkout.performedSetCount}/${activeWorkout.sets.size}",
                            modifier = Modifier.weight(1f)
                        )
                        SessionMetricPill(
                            label = "VOLUME",
                            value = weightUnit.format(activeWorkout.totalVolumeKg),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CyberOutlinedButton(
                            onClick = { showDiscardDialog = true },
                            accentColor = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("DISCARD", maxLines = 1)
                        }
                        CyberButton(
                            onClick = { showFinishDialog = true },
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("FINISH", maxLines = 1)
                        }
                    }
                }
            }

            if (groupedExercises.isEmpty()) {
                item(key = "active_empty_hint") {
                    CyberCard(accentColor = MaterialTheme.colorScheme.outline) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FitnessCenter,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("No exercises added yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Tap + Add Exercise to browse ${exerciseCatalog.size}+ lifts or create your own.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(groupedExercises, key = { _, triple -> triple.first }) { index, (exerciseName, muscleGroup, sets) ->
                    val suggestion = activeSuggestionsByExercise[exerciseName]
                    val activeAnimEvent = exerciseAnimEvents[exerciseName]
                    val fallbackStyle = preferences.themeMode.defaultAnimation
                    val prSetIds = remember(sets) {
                        sets.filter { it.isCompleted && it.isPr }.map { it.id }.toSet()
                    }
                    val exerciseRestSec = preferences.restSecondsForExercise(exerciseName)
                    val hasCustomRest = preferences.exerciseRestSeconds.containsKey(exerciseName.trim().lowercase())
                    ExerciseCard(
                        compound = exerciseCatalog.firstOrNull { it.name == exerciseName }?.isCompound
                            ?: TemplateDefaultsHelper.isHeavyCompoundMovement(exerciseName),
                        barbell = exerciseCatalog.firstOrNull { it.name == exerciseName }?.usesBar()
                            ?: TemplateDefaultsHelper.isHeavyCompoundMovement(exerciseName),
                        drag = drag, exerciseIndex = index,
                        otherExercises = groupedExercises.map { it.first }.filterNot { it == exerciseName },
                        onSwap = { swapSet = sets.first(); showExerciseSheet = true },
                        exerciseName = exerciseName,
                        muscleGroup = muscleGroup,
                        sets = sets,
                        prSetIds = prSetIds,
                        weightUnit = weightUnit,
                        defaultRestSeconds = exerciseRestSec,
                        hasCustomRestSeconds = hasCustomRest,
                        restTimerStateFlow = restTimerStateFlow,
                        isRestTimerVisible = isRestTimerVisible,
                        activeRestAnchorSetId = effectiveRestAnchorSetId,
                        suggestion = suggestion,
                        showNewLiftHint = coachSuggestionsEnabled && coachSuggestionFrequency == CoachSuggestionFrequency.HIGH && personalRecords.none { it.exerciseName == exerciseName },
                        canMoveUp = index > 0,
                        canMoveDown = index < groupedExercises.lastIndex,
                        activeAnimEvent = activeAnimEvent,
                        fallbackBadgeStyle = fallbackStyle,
                        onReplayCompletionAnimation = {
                            triggerSetCompleteAnimation(exerciseName)
                        },
                        onMoveUp = { onMoveExercise(exerciseName, -1) },
                        onMoveDown = { onMoveExercise(exerciseName, 1) },
                        onInspectExercise = {
                            inspectedExercise = catalogByName[exerciseName.lowercase()]
                                ?: ExerciseCatalogEntity(
                                    name = exerciseName,
                                    muscleGroup = muscleGroup.name,
                                    primaryMuscle = muscleGroup.displayName,
                                    equipment = "custom",
                                    isCompound = muscleGroup in setOf(MuscleGroup.LEGS, MuscleGroup.BACK, MuscleGroup.CHEST)
                                )
                        },
                        onApplySuggestion = {
                            if (suggestion != null) {
                                onApplyOverloadSuggestion(suggestion.copy(exerciseName = exerciseName))
                            }
                        },
                        onUpdateNote = { note -> onUpdateExerciseNote(exerciseName, note) },
                        onSetExerciseRestSeconds = { sec -> onSetExerciseRestSeconds(exerciseName, sec) },
                        onAddSet = { onAddSet(exerciseName, muscleGroup) },
                        onUpdateSet = onUpdateSet,
                        onToggleCompleted = onToggleSetCompleted,
                        onDeleteSet = onDeleteSet,
                        onRemoveExercise = { onRemoveExercise(exerciseName) },
                        onStartRestAtSet = onStartRestAtSet,
                        onSetCustomRestSeconds = onSetCustomRestSeconds,
                        onToggleRestPause = onToggleRestPause,
                        onAdjustRest = onAdjustRest,
                        onSkipRest = onSkipRest
                    )
                }
            }

            item {
                CyberTonalButton(
                    onClick = { showExerciseSheet = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("ADD EXERCISE", maxLines = 1)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    inspectedExercise?.let { ex ->
        val matchedPr = StatsCalculator.findPersonalRecordFor(ex.name, personalRecords)
        ExerciseDetailBottomSheet(
            exercise = ex,
            userBodyWeightKg = userBodyWeightKg,
            userPr = matchedPr,
            weightUnit = weightUnit,
            showAddToWorkoutButton = false,
            onDismiss = { inspectedExercise = null }
        )
    }

    val gymActions = LocalGym.current
    LaunchedEffect(gymActions, sessionId) {
        gymActions.finishRequest.collect { requested ->
            if (requested == sessionId) showFinishDialog = true
            if (requested != null) gymActions.finishRequest.compareAndSet(requested, null)
        }
    }
    var pendingFinish by remember(sessionId) { mutableStateOf(false) }
    val latestPreferences by androidx.compose.runtime.rememberUpdatedState(preferences)
    LaunchedEffect(gymActions, sessionId, weightUnit) {
        gymActions.completions.collect { completion ->
            val set = completion.set
            if (set.workoutId != sessionId) return@collect
            pendingFinish = completion.workoutDone
            if (completion.exerciseDone && !completion.workoutDone) completedLift = set.exerciseName
            if (!set.isPr) {
                if (completion.exerciseDone) triggerSetCompleteAnimation(set.exerciseName)
                return@collect
            }
            if (!latestPreferences.completionAnimationsEnabled) return@collect
            val labels = com.antigravity.ironlog.util.StrengthAnalytics.badges(set.prMask, set.reps)
            val estimate = com.antigravity.ironlog.util.LiftingMath.estimate(set, gymActions.equipment.value.formula)
            fullScreenFx.triggerPrBlast(PrCelebrationEvent(exerciseName = set.exerciseName, exerciseDone = completion.exerciseDone,
                setLabel = labels.joinToString(" · "), est1RmLabel = weightUnit.format(estimate)))
        }
    }
    if (showExerciseSheet) {
        ExercisePickerSheet(
            replacing = swapSet != null,
            source = swapSet,
            previous = personalRecords.associateBy { it.exerciseName },
            unit = weightUnit,
            excluded = groupedExercises.map { it.first }.toSet(),
            catalog = exerciseCatalog,
            performedKeys = remember(personalRecords) {
                com.antigravity.ironlog.util.ExerciseSearchEngine.buildPerformedKeys(personalRecords)
            },
            onDismiss = { showExerciseSheet = false; swapSet = null },
            onSelectExercise = { name, group ->
                val source = swapSet
                if (source != null) gymActions.swap(source, name, group.name) else onAddExercise(name, group)
                swapSet = null
                showExerciseSheet = false
            },
            onCreateCustom = { name, group ->
                val source = swapSet
                if (source != null) gymActions.swap(source, name, group.name) else onAddCustomExercise(name, group)
                swapSet = null
                showExerciseSheet = false
            }
        )
    }

    if (showRenameDialog) {
        var nameInput by remember { mutableStateOf(activeWorkout.workout.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("RENAME WORKOUT") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Workout name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                CyberButton(onClick = {
                    onRenameWorkout(nameInput)
                    showRenameDialog = false
                }) { Text("SAVE") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("DISCARD SESSION?") },
            text = { Text("Delete this in-progress workout?") },
            confirmButton = {
                CyberButton(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    onClick = {
                        showDiscardDialog = false
                        onDiscardWorkout()
                    }
                ) { Text("DISCARD") }
            },
            dismissButton = {
                CyberOutlinedButton(
                    onClick = { showDiscardDialog = false },
                    accentColor = MaterialTheme.colorScheme.primary
                ) { Text("KEEP") }
            }
        )
    }

    val allDone = activeWorkout.sets.isNotEmpty() && activeWorkout.sets.all { it.isCompleted }
    val celebrating = fullScreenFx.activePrEvent != null || fullScreenFx.activeSetEvent != null
    LaunchedEffect(pendingFinish, allDone, celebrating) {
        if (pendingFinish && allDone && !celebrating) {
            pendingFinish = false
            showFinishDialog = true
        }
    }
    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text(if (allDone) "All sets complete. Finish workout?" else "COMPLETE SESSION?") },
            text = {
                Text(
                    "Save \"${activeWorkout.workout.name}\" with ${activeWorkout.performedSetCount} completed sets (${weightUnit.format(activeWorkout.totalVolumeKg)})?"
                )
            },
            confirmButton = {
                CyberButton(onClick = {
                    showFinishDialog = false
                    triggerSetCompleteAnimation(activeWorkout.workout.name, isWorkoutComplete = true)
                    onFinishWorkout()
                }) { Text("SAVE") }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SessionMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CyberChipShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LiveElapsedMetricPill(
    workoutId: Long,
    startedAtEpochMs: Long,
    modifier: Modifier = Modifier
) {
    var elapsedSeconds by remember(workoutId) {
        mutableLongStateOf(
            ((System.currentTimeMillis() - startedAtEpochMs) / 1000L).coerceAtLeast(0L)
        )
    }
    LaunchedEffect(workoutId) {
        while (true) {
            elapsedSeconds = ((System.currentTimeMillis() - startedAtEpochMs) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }
    SessionMetricPill(
        label = "ELAPSED",
        value = StatsCalculator.formatDuration(elapsedSeconds),
        modifier = modifier
    )
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ExerciseCard(
    barbell: Boolean,
    compound: Boolean,
    drag: ExerciseDrag, exerciseIndex: Int,
    otherExercises: List<String>,
    onSwap: () -> Unit,
    exerciseName: String,
    muscleGroup: MuscleGroup,
    sets: List<ExerciseSetEntity>,
    prSetIds: Set<Long>,
    weightUnit: WeightUnit,
    defaultRestSeconds: Int,
    hasCustomRestSeconds: Boolean,
    restTimerStateFlow: StateFlow<RestTimerState>,
    isRestTimerVisible: Boolean,
    activeRestAnchorSetId: Long?,
    suggestion: OverloadSuggestion?,
    showNewLiftHint: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    activeAnimEvent: SetCompleteAnimationEvent?,
    fallbackBadgeStyle: SetCompletionAnimationStyle,
    onReplayCompletionAnimation: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onInspectExercise: () -> Unit,
    onApplySuggestion: () -> Unit,
    onUpdateNote: (String) -> Unit,
    onSetExerciseRestSeconds: (Int?) -> Unit,
    onAddSet: () -> Unit,
    onUpdateSet: (ExerciseSetEntity, Double, Int) -> Unit,
    onToggleCompleted: (ExerciseSetEntity) -> Unit,
    onDeleteSet: (ExerciseSetEntity) -> Unit,
    onRemoveExercise: () -> Unit,
    onStartRestAtSet: (Long) -> Unit,
    onSetCustomRestSeconds: (Int) -> Unit,
    onToggleRestPause: () -> Unit,
    onAdjustRest: (Int) -> Unit,
    onSkipRest: () -> Unit
) {
    val badgeColor = com.antigravity.ironlog.ui.theme.liftAccent(Color(muscleGroup.accentHex))
    val currentNote = remember(sets) {
        sets.firstOrNull { it.notes.isNotBlank() }?.notes.orEmpty()
    }
    val allCompleted = sets.isNotEmpty() && sets.all { it.isCompleted }
    var expandedAt by rememberSaveable(sets.first().workoutId, exerciseName, allCompleted) { mutableStateOf(-1) }
    val collapsed = allCompleted && expandedAt != drag.generation
    fun toggleExpanded() { expandedAt = if (collapsed) drag.generation else -1 }
    val context = androidx.compose.ui.platform.LocalContext.current
    val workoutId = sets.first().workoutId
    val coach = remember(context) { context.getSharedPreferences("workout_coach", 0) }
    var hideCoach by remember(workoutId, exerciseName) {
        mutableStateOf(coach.getLong("workout", -1L) == workoutId && coach.getBoolean("hidden:$exerciseName", false))
    }
    fun dismissCoach() {
        hideCoach = true
        val editor = coach.edit()
        if (coach.getLong("workout", -1L) != workoutId) editor.clear()
        editor.putLong("workout", workoutId).putBoolean("hidden:$exerciseName", true).apply()
    }
    val sourceId = remember(sets) { com.antigravity.ironlog.util.SessionRules.backoffSource(sets) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showExerciseRestDialog by remember { mutableStateOf(false) }

    ExerciseFinishAnimatedContainer(
        isAllCompleted = allCompleted,
        activeEvent = activeAnimEvent
    ) {
        val linkColor = MaterialTheme.colorScheme.primary
        CyberCard(modifier = if (sets.first().supersetGroupId == null) Modifier else Modifier.drawBehind {
            drawLine(linkColor, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(0f, size.height), 6.dp.toPx())
        }.padding(start = 7.dp), accentColor = if (allCompleted) MaterialTheme.colorScheme.primary else badgeColor) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { if (allCompleted) toggleExpanded() else onInspectExercise() }
                        .then(dragHandle(drag, exerciseIndex, otherExercises.size + 1))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = exerciseName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(6.dp))
                        val restMins = defaultRestSeconds / 60
                        val restRem = defaultRestSeconds % 60
                        val restLabel = if (restMins > 0) String.format(java.util.Locale.US, "%d:%02d", restMins, restRem) else "${defaultRestSeconds}s"
                        Surface(
                            shape = CyberChipShape,
                            color = if (hasCustomRestSeconds) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (hasCustomRestSeconds) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.clickable { showExerciseRestDialog = true }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = "Adjust rest for $exerciseName",
                                    tint = if (hasCustomRestSeconds) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = restLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (hasCustomRestSeconds) FontWeight.Bold else FontWeight.Medium,
                                    color = if (hasCustomRestSeconds) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        if (allCompleted) {
                            Spacer(Modifier.width(6.dp))
                            AnimatedCompletionStatusBadge(
                                isAllCompleted = true,
                                style = activeAnimEvent?.style ?: fallbackBadgeStyle,
                                triggerId = activeAnimEvent?.id ?: 0L,
                                onClick = onReplayCompletionAnimation
                            )
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CyberChipShape,
                            color = badgeColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = muscleGroup.displayName.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (allCompleted) IconButton(onClick = { toggleExpanded() }) {
                        Icon(if (collapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess, if (collapsed) "Expand exercise" else "Collapse exercise")
                    }
                    ExerciseTools(sets, otherExercises, weightUnit, barbell, compound, onSwap,
                        onMoveUp.takeIf { canMoveUp }, onMoveDown.takeIf { canMoveDown },
                        { showNoteDialog = true }, onInspectExercise, onRemoveExercise)
                }
            }

            if (collapsed) {
                Text("✓ ${sets.size} sets complete", style = MaterialTheme.typography.labelSmall)
                if (isRestTimerVisible && sets.any { it.id == activeRestAnchorSetId }) {
                    LiveInlineRestTimerBar(restTimerStateFlow, onToggleRestPause, onAdjustRest, onSetCustomRestSeconds, onSkipRest)
                }
                return@CyberCard
            }
            if (currentNote.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    onClick = { showNoteDialog = true },
                    shape = CyberChipShape,
                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = currentNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Inline per-exercise last-session Coach suggestion strip
            if (!hideCoach && suggestion != null) {
                Spacer(Modifier.height(8.dp))
                val sugColor = when (suggestion.actionType) {
                    SuggestionActionType.INCREASE_WEIGHT -> LocalRpeThemeTokens.current.positiveAccent
                    SuggestionActionType.TOP_SET_BACKOFF -> MaterialTheme.colorScheme.secondary
                    SuggestionActionType.ADD_SET -> MaterialTheme.colorScheme.primary
                    SuggestionActionType.ADD_REPS -> MaterialTheme.colorScheme.tertiary
                    SuggestionActionType.TEMPO_PAUSE -> accentInk(Color(0xFFA855F7))
                    SuggestionActionType.AMRAP_FINISHER -> accentInk(Color(0xFFFF5E3A))
                    SuggestionActionType.DELOAD_CHECK -> MaterialTheme.colorScheme.secondary
                    SuggestionActionType.RPE11_FAILURE -> accentInk(Color(0xFFFF1E3C))
                }
                Surface(
                    shape = CyberChipShape,
                    color = sugColor.copy(alpha = 0.12f),
                    border = if (suggestion.isRpe11Mode) BorderStroke(1.dp, sugColor.copy(alpha = 0.65f)) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                    contentDescription = null,
                                    tint = sugColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Surface(
                                    shape = CyberChipShape,
                                    color = sugColor.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = suggestion.actionType.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = sugColor,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = suggestion.lastSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { dismissCoach() }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Close, "Hide suggestion", Modifier.size(17.dp))
                            }
                            if (suggestion.canApply) Surface(
                                onClick = { dismissCoach(); onApplySuggestion() },
                                shape = CyberChipShape,
                                color = sugColor.copy(alpha = 0.24f),
                                border = BorderStroke(1.dp, sugColor.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = "APPLY",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = sugColor,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = suggestion.headline,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = sugColor
                        )
                    }
                }
            } else if (showNewLiftHint && !hideCoach) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = CyberChipShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onInspectExercise)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Keep logging sets to track progress • Tap for cues",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                        IconButton(onClick = { dismissCoach() }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Close, "Hide suggestion", Modifier.size(17.dp))
                        }
                    }
                }
            }

            sets.first().supersetGroupId?.let {
                Text("Superset · ${it.take(4).uppercase()}", color = MaterialTheme.colorScheme.primary)
            }
            sets.first().originalExercise?.let { Text("Today only · replaces $it") }
            Spacer(Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
            ) {
                Text(
                    text = "#",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(30.dp)
                )
                Text(
                    text = "WEIGHT (${weightUnit.symbol.uppercase()})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "REPS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.75f)
                )
                Spacer(Modifier.width(46.dp))
            }

            Spacer(Modifier.height(6.dp))

            sets.forEach { set ->
                key(set.id) {
                    val isPr = set.id in prSetIds
                    val dialog = remember { mutableStateOf(false) }
                    SwipeableSetEditorRow(
                        onTags = { dialog.value = true },
                        set = set,
                        isPr = isPr,
                        weightUnit = weightUnit,
                        onUpdate = { weight, reps -> onUpdateSet(set, weight, reps) },
                        onToggleCompleted = { onToggleCompleted(set) },
                        onDelete = { onDeleteSet(set) }
                    )
                    SetTools(set, weightUnit, dialog, set.id == sourceId)
                    // Show rest timer bar or divider after EVERY set (including the last set of the exercise)
                    if (isRestTimerVisible && activeRestAnchorSetId == set.id) {
                        LiveInlineRestTimerBar(
                            restTimerStateFlow = restTimerStateFlow,
                            onTogglePause = onToggleRestPause,
                            onAdjust = onAdjustRest,
                            onSetCustomSeconds = onSetCustomRestSeconds,
                            onSkip = onSkipRest
                        )
                    } else {
                        InlineRestDivider(
                            defaultRestSeconds = com.antigravity.ironlog.util.LiftingMath.restSeconds(set, sets, defaultRestSeconds),
                            onClick = { onStartRestAtSet(set.id) }
                        )
                    }
                }
            }

            CyberTonalButton(
                onClick = onAddSet,
                accentColor = badgeColor,
                contentPadding = PaddingValues(vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("ADD SET", style = MaterialTheme.typography.labelSmall)
            }
        }
    }

    if (showNoteDialog) {
        var noteInput by remember(currentNote) { mutableStateOf(currentNote) }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("$exerciseName NOTE") },
            text = {
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Cues, seat pin, grip, pain, tempo...") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                CyberButton(onClick = {
                    onUpdateNote(noteInput)
                    showNoteDialog = false
                }) { Text("SAVE") }
            },
            dismissButton = {
                Row {
                    if (currentNote.isNotBlank()) {
                        TextButton(onClick = {
                            onUpdateNote("")
                            showNoteDialog = false
                        }) { Text("Clear") }
                    }
                    TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") }
                }
            }
        )
    }

    if (showExerciseRestDialog) {
        var customInput by remember(defaultRestSeconds) { mutableStateOf(defaultRestSeconds.toString()) }
        AlertDialog(
            onDismissRequest = { showExerciseRestDialog = false },
            title = { Text("REST FOR $exerciseName") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Choose a custom rest timer specifically for this exercise.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        listOf(45 to "45s", 60 to "1m", 90 to "90s", 120 to "2m", 180 to "3m", 240 to "4m").forEach { (sec, lbl) ->
                            FilterChip(
                                selected = defaultRestSeconds == sec && hasCustomRestSeconds,
                                onClick = {
                                    onSetExerciseRestSeconds(sec)
                                    showExerciseRestDialog = false
                                },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { raw -> customInput = raw.filter { it.isDigit() }.take(3) },
                        label = { Text("Custom seconds (10–600)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                CyberButton(onClick = {
                    val parsed = customInput.toIntOrNull()?.coerceIn(10, 600)
                    if (parsed != null) {
                        onSetExerciseRestSeconds(parsed)
                    }
                    showExerciseRestDialog = false
                }) { Text("SAVE") }
            },
            dismissButton = {
                Row {
                    if (hasCustomRestSeconds) {
                        TextButton(onClick = {
                            onSetExerciseRestSeconds(null)
                            showExerciseRestDialog = false
                        }) { Text("Use Default") }
                    }
                    TextButton(onClick = { showExerciseRestDialog = false }) { Text("Cancel") }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableSetEditorRow(
    onTags: () -> Unit,
    set: ExerciseSetEntity,
    isPr: Boolean,
    weightUnit: WeightUnit,
    onUpdate: (Double, Int) -> Unit,
    onToggleCompleted: () -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart || value == SwipeToDismissBoxValue.StartToEnd) {
                onDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val dir = dismissState.dismissDirection
            val isSwiping = dir == SwipeToDismissBoxValue.EndToStart || dir == SwipeToDismissBoxValue.StartToEnd
            if (!isSwiping) {
                // Keep background completely clear while resting so nothing ever bleeds through
                Box(modifier = Modifier.fillMaxSize())
            } else {
                val alignment = if (dir == SwipeToDismissBoxValue.StartToEnd) {
                    Alignment.CenterStart
                } else {
                    Alignment.CenterEnd
                }
                Box(
                    contentAlignment = alignment,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CyberChipShape)
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.88f))
                        .padding(horizontal = 16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete set",
                            tint = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "DELETE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onError
                        )
                    }
                }
            }
        }
    ) {
        SetEditorRow(
            onTags = onTags,
            set = set,
            isPr = isPr,
            weightUnit = weightUnit,
            onUpdate = onUpdate,
            onToggleCompleted = onToggleCompleted
        )
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun SetEditorRow(
    onTags: () -> Unit,
    set: ExerciseSetEntity,
    isPr: Boolean,
    weightUnit: WeightUnit,
    onUpdate: (Double, Int) -> Unit,
    onToggleCompleted: () -> Unit
) {
    var weightText by remember(set.id, set.weightKg, weightUnit) {
        mutableStateOf(weightUnit.formatInput(set.weightKg))
    }
    var repsText by remember(set.id, set.reps) {
        mutableStateOf(if (set.reps == 0) "" else set.reps.toString())
    }
    var expandedForEdit by remember(set.id) { mutableStateOf(false) }

    LaunchedEffect(set.isCompleted) {
        if (set.isCompleted) {
            expandedForEdit = false
        }
    }

    val tokens = LocalRpeThemeTokens.current
    val baseSurface = MaterialTheme.colorScheme.surfaceContainer
    // Always composite over an opaque base surface so the swipe background NEVER shows underneath
    val opaqueRowBg = when {
        isPr -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f).compositeOver(baseSurface)
        set.isCompleted && tokens.useStarHeartAccents -> CyberColors.PastelButter.copy(alpha = 0.65f).compositeOver(baseSurface)
        set.isCompleted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f).compositeOver(baseSurface)
        else -> baseSurface
    }
    val rowBorder = when {
        isPr -> BorderStroke(tokens.buttonBorderWidth, MaterialTheme.colorScheme.primary.copy(alpha = 0.8f))
        set.isCompleted && tokens.useStarHeartAccents -> BorderStroke(1.5.dp, CyberColors.PastelPlum)
        set.isCompleted -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        tokens.useStarHeartAccents -> BorderStroke(1.dp, CyberColors.PastelPlum.copy(alpha = 0.4f))
        else -> null
    }

    Surface(
        shape = CyberChipShape,
        color = opaqueRowBg,
        border = rowBorder,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        if (set.isCompleted && !expandedForEdit) {
            // Compact collapsed completed set bar (tap anywhere to edit, tap checkmark to uncheck)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expandedForEdit = true }
                    .padding(horizontal = 6.dp, vertical = 5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .combinedClickable(onClick = onTags, onLongClick = onTags, onLongClickLabel = "Edit set tags")
                            .clip(if (isPr) CyberChipShape else CircleShape)
                            .background(
                                if (isPr) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                            )
                    ) {
                        Text(set.setNumber.toString(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(10.dp))
                    val weightLabel = if (set.weightKg <= 0.0) "BW" else weightUnit.format(set.weightKg)
                    Text(
                        text = "$weightLabel  ×  ${set.reps} reps",
                        fontFamily = tokens.numberFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isPr) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = CyberChipShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                        ) {
                            Text(
                                text = "PR",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Tap to edit completed set",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(14.dp)
                    )
                    Surface(
                        onClick = onToggleCompleted,
                        shape = CyberChipShape,
                        color = when {
                            isPr -> MaterialTheme.colorScheme.primary
                            tokens.useStarHeartAccents -> CyberColors.PastelLavender
                            else -> MaterialTheme.colorScheme.primary
                        },
                        border = if (tokens.useStarHeartAccents) BorderStroke(1.5.dp, CyberColors.PastelPlum) else null,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (!isPr && tokens.useStarHeartAccents) {
                                Text(
                                    text = "★",
                                    color = CyberColors.PastelPlum,
                                    fontWeight = FontWeight.Black,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            } else {
                                Icon(
                                    imageVector = if (isPr) Icons.Rounded.EmojiEvents else Icons.Rounded.Check,
                                    contentDescription = "Uncheck set",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Full inline editor row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 3.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .combinedClickable(onClick = onTags, onLongClick = onTags, onLongClickLabel = "Edit set tags")
                        .clip(if (isPr) CyberChipShape else CircleShape)
                        .background(
                            if (isPr) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                ) {
                    Text(set.setNumber.toString(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.width(4.dp))

                OutlinedTextField(
                    value = weightText,
                    onValueChange = { raw ->
                        val filtered = raw.replace(',', '.').filter { it.isDigit() || it == '.' }.take(8)
                        if (filtered.count { it == '.' } <= 1) {
                            weightText = filtered
                            onUpdate(filtered.toDoubleOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0)
                        }
                    },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = CyberChipShape,
                    modifier = Modifier.weight(1f)
                )

                Spacer(Modifier.width(6.dp))

                OutlinedTextField(
                    value = repsText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() }.take(4)
                        repsText = filtered
                        onUpdate(weightText.toDoubleOrNull() ?: 0.0, filtered.toIntOrNull() ?: 0)
                    },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = CyberChipShape,
                    modifier = Modifier.weight(0.75f)
                )

                Spacer(Modifier.width(6.dp))

                Surface(
                    onClick = {
                        if (set.isCompleted && expandedForEdit) {
                            expandedForEdit = false
                        } else {
                            onToggleCompleted()
                        }
                    },
                    shape = CyberChipShape,
                    color = when {
                        isPr -> MaterialTheme.colorScheme.primary
                        set.isCompleted -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPr) Icons.Rounded.EmojiEvents else Icons.Rounded.Check,
                            contentDescription = "Complete set",
                            tint = when {
                                isPr -> MaterialTheme.colorScheme.onPrimary
                                set.isCompleted -> MaterialTheme.colorScheme.onPrimary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveInlineRestTimerBar(
    restTimerStateFlow: StateFlow<RestTimerState>,
    onTogglePause: () -> Unit,
    onAdjust: (Int) -> Unit,
    onSetCustomSeconds: (Int) -> Unit,
    onSkip: () -> Unit
) {
    val state by restTimerStateFlow.collectAsStateWithLifecycle()
    InlineRestTimerBar(
        state = state,
        onTogglePause = onTogglePause,
        onAdjust = onAdjust,
        onSetCustomSeconds = onSetCustomSeconds,
        onSkip = onSkip
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExercisePickerSheet(
    replacing: Boolean, source: ExerciseSetEntity?, excluded: Set<String>,
    previous: Map<String, ExercisePersonalRecord>, unit: WeightUnit,
    catalog: List<ExerciseCatalogEntity>,
    performedKeys: Set<String>,
    onDismiss: () -> Unit,
    onSelectExercise: (String, MuscleGroup) -> Unit,
    onCreateCustom: (String, MuscleGroup) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<MuscleGroup?>(null) }
    var showCustomDialog by remember { mutableStateOf(false) }

    val results = rememberCatalogResults(catalog, performedKeys, searchQuery, selectedGroup)
    val recommended by rememberResult<List<ExerciseCatalogEntity>?>(null, catalog, source, previous, excluded) {
        if (source == null) emptyList() else {
            val origin = catalog.firstOrNull { it.name.equals(source.exerciseName, true) }
                ?: ExerciseCatalogEntity(name=source.exerciseName, muscleGroup=source.muscleGroup)
            com.antigravity.ironlog.util.ExerciseTaxonomy.rank(origin,
                catalog.filterNot { it.name in excluded }, previous.keys)
        }
    }
    val browsing = replacing && searchQuery.isBlank() && selectedGroup == null
    val top = if (browsing) recommended.orEmpty() else emptyList()
    val filtered = remember(results, top, replacing, excluded, browsing, recommended) {
        when {
            !replacing -> results.take(80)
            browsing && recommended == null -> emptyList()
            else -> top + results.filterNot { it.name in excluded || it in top }
        }
    }

    val pickerListState = rememberLazyListState()
    LaunchedEffect(searchQuery, selectedGroup) {
        pickerListState.scrollToItem(0)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (replacing) "Replace · ${source?.exerciseName}" else "ADD EXERCISE", style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${catalog.size} lifts loaded",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.width(8.dp))
                // Compact cyberpunk "+" button (no cut-off "Custom" text)
                CyberTonalButton(
                    onClick = { showCustomDialog = true },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add custom exercise", modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search name or equipment...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                shape = CyberButtonShape,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = selectedGroup == null,
                    onClick = { selectedGroup = null },
                    label = { Text("All") }
                )
                MuscleGroup.entries.forEach { group ->
                    FilterChip(
                        selected = selectedGroup == group,
                        onClick = {
                            selectedGroup = if (selectedGroup == group) null else group
                        },
                        label = { Text(group.displayName) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            LazyColumn(
                state = pickerListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 180.dp, max = 380.dp)
            ) {
                if (filtered.isEmpty() && searchQuery.isNotBlank() && catalog.none { it.name.equals(searchQuery.trim(), true) }) {
                    item {
                        CyberTonalButton(
                            onClick = {
                                onCreateCustom(searchQuery.trim(), selectedGroup ?: MuscleGroup.FULL_BODY)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Create \"${searchQuery.trim()}\"", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                itemsIndexed(filtered, key = { _, item -> item.id }) { index, exercise ->
                    if (top.isNotEmpty() && (index == 0 || index == top.size))
                        Text(if (index == 0) "Recommended" else "All exercises", style = MaterialTheme.typography.labelMedium)
                    val group = MuscleGroup.fromNameOrDefault(exercise.muscleGroup)
                    val isPerformed = com.antigravity.ironlog.util.ExerciseDeduplicator.canonicalKey(exercise.name) in performedKeys
                    val cleanEquip = exercise.equipment.takeUnless { it.contains("import", ignoreCase = true) || it.isBlank() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectExercise(exercise.name, group) }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = exercise.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isPerformed) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            text = "LOGGED",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = buildString {
                                    append(group.displayName)
                                    if (cleanEquip != null) append(" • $cleanEquip")
                                    val last = previous[exercise.name]
                                    if (index < top.size && last != null) append(" • Last: ${unit.format(last.lastWeightKg)} × ${last.lastReps}")
                                    else append(" • ${exercise.metValue} MET")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = com.antigravity.ironlog.ui.theme.liftAccent(Color(group.accentHex))
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }

    if (showCustomDialog) {
        var customName by remember { mutableStateOf(searchQuery) }
        var customGroup by remember { mutableStateOf(selectedGroup ?: MuscleGroup.CHEST) }
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("NEW EXERCISE") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Exercise name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Muscle Group", style = MaterialTheme.typography.labelMedium)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        MuscleGroup.entries.forEach { group ->
                            FilterChip(
                                selected = customGroup == group,
                                onClick = { customGroup = group },
                                label = { Text(group.displayName) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                CyberButton(
                    enabled = customName.isNotBlank(),
                    onClick = {
                        showCustomDialog = false
                        onCreateCustom(customName.trim(), customGroup)
                    }
                ) { Text("ADD") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") }
            }
        )
    }
}
