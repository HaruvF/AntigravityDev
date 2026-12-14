package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Info
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.local.WorkoutTemplateWithExercises
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.TemplateExerciseDraft
import com.antigravity.ironlog.data.model.UserPreferences
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.ui.components.CyberCard
import com.antigravity.ironlog.ui.components.CyberSectionHeader
import com.antigravity.ironlog.ui.components.ExerciseDetailBottomSheet
import com.antigravity.ironlog.ui.components.InlineRestDivider
import com.antigravity.ironlog.ui.components.InlineRestTimerBar
import com.antigravity.ironlog.ui.components.RestTimerBanner
import com.antigravity.ironlog.ui.theme.CyberColors
import com.antigravity.ironlog.util.ExercisePersonalRecord
import com.antigravity.ironlog.util.OverloadSuggestion
import com.antigravity.ironlog.util.ProgressiveOverloadEngine
import com.antigravity.ironlog.util.StatsCalculator
import com.antigravity.ironlog.util.SuggestionActionType
import com.antigravity.ironlog.viewmodel.RestTimerState
import kotlinx.coroutines.delay

@Composable
fun WorkoutScreen(
    activeWorkout: WorkoutWithSets?,
    templates: List<WorkoutTemplateWithExercises>,
    templateFolders: List<String>,
    exerciseCatalog: List<ExerciseCatalogEntity>,
    personalRecords: List<ExercisePersonalRecord>,
    userBodyWeightKg: Double,
    overloadSuggestions: List<OverloadSuggestion>,
    preferences: UserPreferences,
    restTimerState: RestTimerState,
    totalCompletedWorkouts: Int,
    weeklyStreak: Int,
    onOpenCoachChat: () -> Unit,
    onStartEmptyWorkout: (String) -> Unit,
    onStartTemplate: (WorkoutTemplateWithExercises) -> Unit,
    onCreateTemplate: (String, String, List<TemplateExerciseDraft>, String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onMoveTemplateToFolder: (Long, String) -> Unit,
    onDeleteTemplate: (Long) -> Unit,
    onRenameWorkout: (String) -> Unit,
    onFinishWorkout: () -> Unit,
    onDiscardWorkout: () -> Unit,
    onAddExercise: (String, MuscleGroup) -> Unit,
    onAddCustomExercise: (String, MuscleGroup) -> Unit,
    onApplyOverloadSuggestion: (OverloadSuggestion) -> Unit,
    onUpdateExerciseNote: (String, String) -> Unit,
    onAddSet: (String, MuscleGroup) -> Unit,
    onUpdateSet: (ExerciseSetEntity, Double, Int) -> Unit,
    onToggleSetCompleted: (ExerciseSetEntity) -> Unit,
    onDeleteSet: (ExerciseSetEntity) -> Unit,
    onRemoveExercise: (String) -> Unit,
    onShowRestTimer: () -> Unit,
    onStartRestAtSet: (Long) -> Unit,
    onToggleRestPause: () -> Unit,
    onAdjustRest: (Int) -> Unit,
    onResetRest: () -> Unit,
    onSkipRest: () -> Unit,
    onStartRestPreset: (Int) -> Unit
) {
    if (activeWorkout == null) {
        WorkoutTemplatesDashboard(
            templates = templates,
            templateFolders = templateFolders,
            exerciseCatalog = exerciseCatalog,
            overloadSuggestions = overloadSuggestions,
            totalCompletedWorkouts = totalCompletedWorkouts,
            weeklyStreak = weeklyStreak,
            restTimerState = restTimerState,
            onOpenCoachChat = onOpenCoachChat,
            onStartEmptyWorkout = onStartEmptyWorkout,
            onStartTemplate = onStartTemplate,
            onCreateTemplate = onCreateTemplate,
            onCreateFolder = onCreateFolder,
            onDeleteFolder = onDeleteFolder,
            onMoveTemplateToFolder = onMoveTemplateToFolder,
            onDeleteTemplate = onDeleteTemplate,
            onShowRestTimer = onShowRestTimer,
            onToggleRestPause = onToggleRestPause,
            onAdjustRest = onAdjustRest,
            onResetRest = onResetRest,
            onSkipRest = onSkipRest,
            onStartRestPreset = onStartRestPreset
        )
    } else {
        ActiveWorkoutContent(
            activeWorkout = activeWorkout,
            exerciseCatalog = exerciseCatalog,
            personalRecords = personalRecords,
            userBodyWeightKg = userBodyWeightKg,
            overloadSuggestions = overloadSuggestions,
            weightUnit = preferences.weightUnit,
            defaultRestSeconds = preferences.defaultRestSeconds,
            restTimerState = restTimerState,
            onRenameWorkout = onRenameWorkout,
            onFinishWorkout = onFinishWorkout,
            onDiscardWorkout = onDiscardWorkout,
            onAddExercise = onAddExercise,
            onAddCustomExercise = onAddCustomExercise,
            onApplyOverloadSuggestion = onApplyOverloadSuggestion,
            onUpdateExerciseNote = onUpdateExerciseNote,
            onAddSet = onAddSet,
            onUpdateSet = onUpdateSet,
            onToggleSetCompleted = onToggleSetCompleted,
            onDeleteSet = onDeleteSet,
            onRemoveExercise = onRemoveExercise,
            onShowRestTimer = onShowRestTimer,
            onStartRestAtSet = onStartRestAtSet,
            onToggleRestPause = onToggleRestPause,
            onAdjustRest = onAdjustRest,
            onSkipRest = onSkipRest
        )
    }
}

@Composable
private fun WorkoutTemplatesDashboard(
    templates: List<WorkoutTemplateWithExercises>,
    templateFolders: List<String>,
    exerciseCatalog: List<ExerciseCatalogEntity>,
    overloadSuggestions: List<OverloadSuggestion>,
    totalCompletedWorkouts: Int,
    weeklyStreak: Int,
    restTimerState: RestTimerState,
    onOpenCoachChat: () -> Unit,
    onStartEmptyWorkout: (String) -> Unit,
    onStartTemplate: (WorkoutTemplateWithExercises) -> Unit,
    onCreateTemplate: (String, String, List<TemplateExerciseDraft>, String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onMoveTemplateToFolder: (Long, String) -> Unit,
    onDeleteTemplate: (Long) -> Unit,
    onShowRestTimer: () -> Unit,
    onToggleRestPause: () -> Unit,
    onAdjustRest: (Int) -> Unit,
    onResetRest: () -> Unit,
    onSkipRest: () -> Unit,
    onStartRestPreset: (Int) -> Unit
) {
    var showCreateTemplateDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showQuickStartDialog by remember { mutableStateOf(false) }
    var templateToMove by remember { mutableStateOf<WorkoutTemplateWithExercises?>(null) }
    val collapsedFolders = remember { mutableStateListOf<String>() }

    // Combine persisted folder names + any folder names present on templates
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
        item {
            CyberSectionHeader(
                title = "Workout Templates",
                subtitle = "$totalCompletedWorkouts SESSIONS // $weeklyStreak WK STREAK // ${exerciseCatalog.size} LIFTS",
                accentColor = MaterialTheme.colorScheme.primary,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onOpenCoachChat) {
                            Icon(
                                imageVector = Icons.Rounded.Forum,
                                contentDescription = "Ask Coach",
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        IconButton(onClick = onShowRestTimer) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "Rest timer",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        }

        item {
            RestTimerBanner(
                state = restTimerState,
                onTogglePause = onToggleRestPause,
                onAdjust = onAdjustRest,
                onReset = onResetRest,
                onSkip = onSkipRest,
                onStartPreset = onStartRestPreset
            )
        }

        // Quick actions card
        item {
            CyberCard(accentColor = MaterialTheme.colorScheme.primary) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { showQuickStartDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Quick Start", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { showCreateTemplateDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Template", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Progressive Overload Suggestions Card + Ask Coach CTA
        item {
            CyberCard(accentColor = MaterialTheme.colorScheme.tertiary) {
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
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "RPE 11 OVERLOAD COACH",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        onClick = onOpenCoachChat,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forum,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Ask Coach",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (overloadSuggestions.isEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Log a workout for automatic targets, or tap Ask Coach to build today's session.",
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
                            SuggestionActionType.INCREASE_WEIGHT -> CyberColors.AcidMint
                            SuggestionActionType.TOP_SET_BACKOFF -> MaterialTheme.colorScheme.secondary
                            SuggestionActionType.ADD_SET -> MaterialTheme.colorScheme.primary
                            SuggestionActionType.ADD_REPS -> MaterialTheme.colorScheme.tertiary
                            SuggestionActionType.TEMPO_PAUSE -> Color(0xFFA855F7)
                            SuggestionActionType.AMRAP_FINISHER -> Color(0xFFFF5E3A)
                            SuggestionActionType.DELOAD_CHECK -> MaterialTheme.colorScheme.secondary
                        }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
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

        // Folders & Routines Header + New Folder Button
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "FOLDERS & ROUTINES (${templates.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = { showCreateFolderDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Folder", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }

        // Render each Folder section (collapsible)
        allFolderNames.forEach { folderName ->
            val folderItems = templatesByFolder[folderName].orEmpty()
            val isCollapsed = folderName in collapsedFolders

            item(key = "folder_$folderName") {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (isCollapsed) collapsedFolders.remove(folderName)
                            else collapsedFolders.add(folderName)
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
                                shape = RoundedCornerShape(6.dp),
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
                                onClick = { onDeleteFolder(folderName) },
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
                                imageVector = if (isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                contentDescription = if (isCollapsed) "Expand" else "Collapse",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (!isCollapsed) {
                if (folderItems.isEmpty()) {
                    item(key = "empty_$folderName") {
                        Text(
                            text = "Empty folder — tap the move icon on any routine to place it here.",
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
                            onDelete = { onDeleteTemplate(item.template.id) }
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
                    onDelete = { onDeleteTemplate(item.template.id) }
                )
            }
        }
    }

    if (showQuickStartDialog) {
        var sessionName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickStartDialog = false },
            title = { Text("Start Custom Workout") },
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
                Button(onClick = {
                    showQuickStartDialog = false
                    onStartEmptyWorkout(sessionName.ifBlank { "Custom Session" })
                }) { Text("Launch") }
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
            title = { Text("Create Template Folder") },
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
                Button(
                    enabled = folderInput.trim().isNotEmpty(),
                    onClick = {
                        onCreateFolder(folderInput.trim())
                        showCreateFolderDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    templateToMove?.let { target ->
        AlertDialog(
            onDismissRequest = { templateToMove = null },
            title = { Text("Move \"${target.template.title}\"") },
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
                            shape = RoundedCornerShape(8.dp),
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

    if (showCreateTemplateDialog) {
        CreateTemplateDialog(
            catalog = exerciseCatalog,
            folders = allFolderNames,
            onDismiss = { showCreateTemplateDialog = false },
            onSave = { title, subtitle, exercises, folder ->
                showCreateTemplateDialog = false
                onCreateTemplate(title, subtitle, exercises, folder)
            }
        )
    }
}

@Composable
private fun TemplateRoutineCard(
    item: WorkoutTemplateWithExercises,
    onStart: () -> Unit,
    onMoveFolder: () -> Unit,
    onDelete: () -> Unit
) {
    CyberCard(
        accentColor = if (item.template.isCustom) {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.primary
        },
        onClick = onStart
    ) {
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
                            shape = RoundedCornerShape(4.dp),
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
                    .joinToString(" • ") { "${it.exerciseName} (${it.defaultSets}×${it.defaultReps})" }
                Text(
                    text = preview.ifEmpty { "Empty template — add exercises during session" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onMoveFolder,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.DriveFileMove,
                        contentDescription = "Move to folder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
                if (item.template.isCustom) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete template",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onStart,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("RUN", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CreateTemplateDialog(
    catalog: List<ExerciseCatalogEntity>,
    folders: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String, List<TemplateExerciseDraft>, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf(folders.firstOrNull() ?: "") }
    var exerciseSearch by remember { mutableStateOf("") }
    var customGroup by remember { mutableStateOf(MuscleGroup.FULL_BODY) }
    val selectedExercises = remember { mutableStateListOf<TemplateExerciseDraft>() }

    val matchingCatalog = remember(catalog, exerciseSearch) {
        if (exerciseSearch.isBlank()) {
            catalog.take(6)
        } else {
            catalog.filter { it.name.contains(exerciseSearch.trim(), ignoreCase = true) }.take(8)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Workout Template") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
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

                // Folder picker chips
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

                OutlinedTextField(
                    value = exerciseSearch,
                    onValueChange = { exerciseSearch = it },
                    label = { Text("Search DB or type custom exercise") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick add custom exercise by name if not found
                if (exerciseSearch.isNotBlank() &&
                    matchingCatalog.none { it.name.equals(exerciseSearch.trim(), ignoreCase = true) }
                ) {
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
                    FilledTonalButton(
                        onClick = {
                            selectedExercises.add(
                                TemplateExerciseDraft(
                                    name = exerciseSearch.trim(),
                                    muscleGroup = customGroup
                                )
                            )
                            exerciseSearch = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add custom \"${exerciseSearch.trim()}\"")
                    }
                }

                // Matching catalog suggestions
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    matchingCatalog.take(4).forEach { ex ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedExercises.add(
                                        TemplateExerciseDraft(
                                            name = ex.name,
                                            muscleGroup = MuscleGroup.fromNameOrDefault(ex.muscleGroup)
                                        )
                                    )
                                    exerciseSearch = ""
                                }
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = ex.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (selectedExercises.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "SELECTED EXERCISES (${selectedExercises.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    selectedExercises.forEachIndexed { idx, draft ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${idx + 1}. ${draft.name} (${draft.defaultSets}×${draft.defaultReps})",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { selectedExercises.removeAt(idx) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = { onSave(title.trim(), subtitle.trim(), selectedExercises.toList(), selectedFolder) }
            ) { Text("Save Template") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveWorkoutContent(
    activeWorkout: WorkoutWithSets,
    exerciseCatalog: List<ExerciseCatalogEntity>,
    personalRecords: List<ExercisePersonalRecord>,
    userBodyWeightKg: Double,
    overloadSuggestions: List<OverloadSuggestion>,
    weightUnit: WeightUnit,
    defaultRestSeconds: Int,
    restTimerState: RestTimerState,
    onRenameWorkout: (String) -> Unit,
    onFinishWorkout: () -> Unit,
    onDiscardWorkout: () -> Unit,
    onAddExercise: (String, MuscleGroup) -> Unit,
    onAddCustomExercise: (String, MuscleGroup) -> Unit,
    onApplyOverloadSuggestion: (OverloadSuggestion) -> Unit,
    onUpdateExerciseNote: (String, String) -> Unit,
    onAddSet: (String, MuscleGroup) -> Unit,
    onUpdateSet: (ExerciseSetEntity, Double, Int) -> Unit,
    onToggleSetCompleted: (ExerciseSetEntity) -> Unit,
    onDeleteSet: (ExerciseSetEntity) -> Unit,
    onRemoveExercise: (String) -> Unit,
    onShowRestTimer: () -> Unit,
    onStartRestAtSet: (Long) -> Unit,
    onToggleRestPause: () -> Unit,
    onAdjustRest: (Int) -> Unit,
    onSkipRest: () -> Unit
) {
    var elapsedSeconds by remember(activeWorkout.workout.id) {
        mutableLongStateOf(
            ((System.currentTimeMillis() - activeWorkout.workout.startedAtEpochMs) / 1000L)
                .coerceAtLeast(0L)
        )
    }

    LaunchedEffect(activeWorkout.workout.id) {
        while (true) {
            elapsedSeconds = ((System.currentTimeMillis() - activeWorkout.workout.startedAtEpochMs) / 1000L)
                .coerceAtLeast(0L)
            delay(1000L)
        }
    }

    var showExerciseSheet by remember { mutableStateOf(false) }
    var inspectedExercise by remember { mutableStateOf<ExerciseCatalogEntity?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showFinishDialog by remember { mutableStateOf(false) }

    val catalogByName = remember(exerciseCatalog) {
        exerciseCatalog.associateBy { it.name.lowercase() }
    }

    val groupedExercises = remember(activeWorkout.sets) {
        activeWorkout.sets
            .groupBy { it.exerciseName }
            .entries
            .map { (name, sets) ->
                val sorted = sets.sortedBy { it.setNumber }
                val group = MuscleGroup.fromNameOrDefault(sorted.first().muscleGroup)
                Triple(name, group, sorted)
            }
    }

    val effectiveRestAnchorSetId = remember(restTimerState.isVisible, restTimerState.anchorSetId, activeWorkout.sets) {
        if (!restTimerState.isVisible) {
            null
        } else {
            val anchor = restTimerState.anchorSetId
            if (anchor != null && activeWorkout.sets.any { it.id == anchor }) {
                anchor
            } else {
                activeWorkout.sets.lastOrNull { it.isCompleted }?.id
                    ?: activeWorkout.sets.firstOrNull()?.id
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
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
                    SessionMetricPill(
                        label = "ELAPSED",
                        value = StatsCalculator.formatDuration(elapsedSeconds),
                        modifier = Modifier.weight(1f)
                    )
                    SessionMetricPill(
                        label = "SETS",
                        value = "${activeWorkout.completedSets.size}/${activeWorkout.sets.size}",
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
                    OutlinedButton(
                        onClick = { showDiscardDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Discard")
                    }
                    Button(
                        onClick = { showFinishDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.5f)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Finish")
                    }
                }
            }
        }

        if (groupedExercises.isEmpty()) {
            item {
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
                            text = "Tap Add Exercise to browse ${exerciseCatalog.size}+ exercises or add your own.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(groupedExercises, key = { it.first }) { (exerciseName, muscleGroup, sets) ->
                val suggestion = remember(exerciseName, overloadSuggestions) {
                    ProgressiveOverloadEngine.findSuggestionFor(exerciseName, overloadSuggestions)
                }
                ExerciseCard(
                    exerciseName = exerciseName,
                    muscleGroup = muscleGroup,
                    sets = sets,
                    weightUnit = weightUnit,
                    defaultRestSeconds = defaultRestSeconds,
                    restTimerState = restTimerState,
                    activeRestAnchorSetId = effectiveRestAnchorSetId,
                    suggestion = suggestion,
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
                    onAddSet = { onAddSet(exerciseName, muscleGroup) },
                    onUpdateSet = onUpdateSet,
                    onToggleCompleted = onToggleSetCompleted,
                    onDeleteSet = onDeleteSet,
                    onRemoveExercise = { onRemoveExercise(exerciseName) },
                    onStartRestAtSet = onStartRestAtSet,
                    onToggleRestPause = onToggleRestPause,
                    onAdjustRest = onAdjustRest,
                    onSkipRest = onSkipRest
                )
            }
        }

        item {
            FilledTonalButton(
                onClick = { showExerciseSheet = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add Exercise (${exerciseCatalog.size} DB + Custom)", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(16.dp))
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

    if (showExerciseSheet) {
        ExercisePickerSheet(
            catalog = exerciseCatalog,
            onDismiss = { showExerciseSheet = false },
            onSelectExercise = { name, group ->
                onAddExercise(name, group)
                showExerciseSheet = false
            },
            onCreateCustom = { name, group ->
                onAddCustomExercise(name, group)
                showExerciseSheet = false
            }
        )
    }

    if (showRenameDialog) {
        var nameInput by remember { mutableStateOf(activeWorkout.workout.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Workout") },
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
                Button(onClick = {
                    onRenameWorkout(nameInput)
                    showRenameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard Session?") },
            text = { Text("Delete this in-progress workout?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDiscardDialog = false
                        onDiscardWorkout()
                    }
                ) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Training") }
            }
        )
    }

    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text("Complete Session?") },
            text = {
                Text(
                    "Save \"${activeWorkout.workout.name}\" with ${activeWorkout.completedSets.size} completed sets (${weightUnit.format(activeWorkout.totalVolumeKg)})?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    showFinishDialog = false
                    onFinishWorkout()
                }) { Text("Save") }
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
        shape = RoundedCornerShape(8.dp),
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
private fun ExerciseCard(
    exerciseName: String,
    muscleGroup: MuscleGroup,
    sets: List<ExerciseSetEntity>,
    weightUnit: WeightUnit,
    defaultRestSeconds: Int,
    restTimerState: RestTimerState,
    activeRestAnchorSetId: Long?,
    suggestion: OverloadSuggestion?,
    onInspectExercise: () -> Unit,
    onApplySuggestion: () -> Unit,
    onUpdateNote: (String) -> Unit,
    onAddSet: () -> Unit,
    onUpdateSet: (ExerciseSetEntity, Double, Int) -> Unit,
    onToggleCompleted: (ExerciseSetEntity) -> Unit,
    onDeleteSet: (ExerciseSetEntity) -> Unit,
    onRemoveExercise: () -> Unit,
    onStartRestAtSet: (Long) -> Unit,
    onToggleRestPause: () -> Unit,
    onAdjustRest: (Int) -> Unit,
    onSkipRest: () -> Unit
) {
    val badgeColor = Color(muscleGroup.accentHex)
    val currentNote = remember(sets) {
        sets.firstOrNull { it.notes.isNotBlank() }?.notes.orEmpty()
    }
    var showNoteDialog by remember { mutableStateOf(false) }

    CyberCard(accentColor = badgeColor) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onInspectExercise)
            ) {
                Text(
                    text = exerciseName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = muscleGroup.displayName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "Tap for cues & muscles",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showNoteDialog = true },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = "Exercise note",
                        tint = if (currentNote.isNotBlank()) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onInspectExercise,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Exercise cues & muscle activation",
                        tint = badgeColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onRemoveExercise,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove exercise",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        if (currentNote.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Surface(
                onClick = { showNoteDialog = true },
                shape = RoundedCornerShape(8.dp),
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
        Spacer(Modifier.height(8.dp))
        if (suggestion != null) {
            val sugColor = when (suggestion.actionType) {
                SuggestionActionType.INCREASE_WEIGHT -> CyberColors.AcidMint
                SuggestionActionType.TOP_SET_BACKOFF -> MaterialTheme.colorScheme.secondary
                SuggestionActionType.ADD_SET -> MaterialTheme.colorScheme.primary
                SuggestionActionType.ADD_REPS -> MaterialTheme.colorScheme.tertiary
                SuggestionActionType.TEMPO_PAUSE -> Color(0xFFA855F7)
                SuggestionActionType.AMRAP_FINISHER -> Color(0xFFFF5E3A)
                SuggestionActionType.DELOAD_CHECK -> MaterialTheme.colorScheme.secondary
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = sugColor.copy(alpha = 0.12f),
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
                                shape = RoundedCornerShape(4.dp),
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
                        Surface(
                            onClick = onApplySuggestion,
                            shape = RoundedCornerShape(6.dp),
                            color = sugColor.copy(alpha = 0.22f)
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
        } else {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onInspectExercise)
            ) {
                Text(
                    text = "NEW LIFT // Log today's sets to unlock last-session coach targets • Tap for cues",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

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
            Spacer(Modifier.width(74.dp))
        }

        Spacer(Modifier.height(6.dp))

        sets.forEachIndexed { idx, set ->
            SetEditorRow(
                set = set,
                weightUnit = weightUnit,
                onUpdate = { weight, reps -> onUpdateSet(set, weight, reps) },
                onToggleCompleted = { onToggleCompleted(set) },
                onDelete = { onDeleteSet(set) }
            )
            if (restTimerState.isVisible && activeRestAnchorSetId == set.id) {
                InlineRestTimerBar(
                    state = restTimerState,
                    onTogglePause = onToggleRestPause,
                    onAdjust = onAdjustRest,
                    onSkip = onSkipRest
                )
            } else if (idx < sets.lastIndex) {
                InlineRestDivider(
                    defaultRestSeconds = defaultRestSeconds,
                    onClick = { onStartRestAtSet(set.id) }
                )
            } else {
                Spacer(Modifier.height(4.dp))
            }
        }

        TextButton(
            onClick = onAddSet,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("ADD SET")
        }
    }

    if (showNoteDialog) {
        var noteInput by remember(currentNote) { mutableStateOf(currentNote) }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("$exerciseName Note") },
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
                Button(onClick = {
                    onUpdateNote(noteInput)
                    showNoteDialog = false
                }) { Text("Save") }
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
}

@Composable
private fun SetEditorRow(
    set: ExerciseSetEntity,
    weightUnit: WeightUnit,
    onUpdate: (Double, Int) -> Unit,
    onToggleCompleted: () -> Unit,
    onDelete: () -> Unit
) {
    var weightText by remember(set.id, set.weightKg, weightUnit) {
        mutableStateOf(weightUnit.formatInput(set.weightKg))
    }
    var repsText by remember(set.id, set.reps) {
        mutableStateOf(if (set.reps == 0) "" else set.reps.toString())
    }

    val rowBg = if (set.isCompleted) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    } else {
        Color.Transparent
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .padding(horizontal = 2.dp, vertical = 3.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Text(
                text = set.setNumber.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.width(4.dp))

        OutlinedTextField(
            value = weightText,
            onValueChange = { raw ->
                val filtered = raw.filter { it.isDigit() || it == '.' }
                if (filtered.count { it == '.' } <= 1) {
                    weightText = filtered
                    onUpdate(filtered.toDoubleOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0)
                }
            },
            placeholder = { Text("0") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(8.dp),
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
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.weight(0.75f)
        )

        Spacer(Modifier.width(6.dp))

        Surface(
            onClick = onToggleCompleted,
            shape = RoundedCornerShape(8.dp),
            color = if (set.isCompleted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Complete set",
                    tint = if (set.isCompleted) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete set",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExercisePickerSheet(
    catalog: List<ExerciseCatalogEntity>,
    onDismiss: () -> Unit,
    onSelectExercise: (String, MuscleGroup) -> Unit,
    onCreateCustom: (String, MuscleGroup) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<MuscleGroup?>(null) }
    var showCustomDialog by remember { mutableStateOf(false) }

    val filtered = remember(catalog, searchQuery, selectedGroup) {
        catalog.filter { item ->
            val matchesGroup = selectedGroup == null ||
                MuscleGroup.fromNameOrDefault(item.muscleGroup) == selectedGroup
            val matchesQuery = searchQuery.isBlank() ||
                item.name.contains(searchQuery.trim(), ignoreCase = true) ||
                item.equipment.contains(searchQuery.trim(), ignoreCase = true)
            matchesGroup && matchesQuery
        }.take(80)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text("Exercise Database", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${catalog.size} exercises loaded (online DB + custom)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                FilledTonalButton(onClick = { showCustomDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Custom")
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search name or equipment...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
            ) {
                if (filtered.isEmpty() && searchQuery.isNotBlank()) {
                    item {
                        FilledTonalButton(
                            onClick = {
                                onCreateCustom(searchQuery.trim(), selectedGroup ?: MuscleGroup.FULL_BODY)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Create & Add \"${searchQuery.trim()}\"")
                        }
                    }
                }

                items(filtered, key = { it.id }) { exercise ->
                    val group = MuscleGroup.fromNameOrDefault(exercise.muscleGroup)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectExercise(exercise.name, group) }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = exercise.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${group.displayName} • ${exercise.equipment} • ${exercise.metValue} MET",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(group.accentHex)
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
            title = { Text("Add Custom Exercise by Name") },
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
                Button(
                    enabled = customName.isNotBlank(),
                    onClick = {
                        showCustomDialog = false
                        onCreateCustom(customName.trim(), customGroup)
                    }
                ) { Text("Save & Add") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") }
            }
        )
    }
}
