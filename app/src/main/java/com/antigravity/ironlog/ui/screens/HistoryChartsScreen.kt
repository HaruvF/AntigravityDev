package com.antigravity.ironlog.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.ironlog.data.local.WorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.ui.components.CyberCard
import com.antigravity.ironlog.ui.components.CyberSectionHeader
import com.antigravity.ironlog.ui.components.MuscleGroupDistributionChart
import com.antigravity.ironlog.ui.components.WeeklyVolumeBarChart
import com.antigravity.ironlog.util.StatsCalculator
import com.antigravity.ironlog.util.WorkoutStatsSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private enum class HistoryChartsSubTab(val label: String) {
    CHARTS("Charts & PRs"),
    HISTORY("Workout Log")
}

@Composable
fun HistoryChartsScreen(
    workouts: List<WorkoutWithSets>,
    outlierSetIds: Set<Long>,
    stats: WorkoutStatsSummary,
    weightUnit: WeightUnit,
    onRepeatWorkout: (WorkoutWithSets) -> Unit,
    onSaveAsTemplate: (WorkoutWithSets) -> Unit,
    onDeleteWorkout: (WorkoutEntity) -> Unit,
    onImportCsv: (String) -> Unit,
    onSeedSampleWorkouts: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var subTab by rememberSaveable { mutableStateOf(HistoryChartsSubTab.CHARTS) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<WorkoutEntity?>(null) }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("Unable to open CSV file")
                    }
                }.onSuccess { rawCsv ->
                    onImportCsv(rawCsv)
                }.onFailure { err ->
                    onNotify("Could not read CSV: ${err.message}")
                }
            }
        }
    }

    val filteredWorkouts = remember(workouts, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            workouts
        } else {
            workouts.filter { w ->
                w.workout.name.contains(q, ignoreCase = true) ||
                    w.sets.any { it.exerciseName.contains(q, ignoreCase = true) }
            }
        }
    }

    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("EEE, MMM d yyyy • HH:mm", Locale.US)
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            val outlierSuffix = if (stats.discardedOutlierCount > 0) {
                " // ${stats.discardedOutlierCount} OUTLIERS FILTERED"
            } else {
                ""
            }
            CyberSectionHeader(
                title = "History / Charts",
                subtitle = "${stats.totalWorkouts} SESSIONS // ${stats.totalCompletedSets} SETS$outlierSuffix",
                accentColor = MaterialTheme.colorScheme.primary,
                trailing = {
                    FilledTonalButton(
                        onClick = {
                            csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV Import", style = MaterialTheme.typography.labelSmall)
                    }
                }
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                HistoryChartsSubTab.entries.forEach { tab ->
                    FilterChip(
                        selected = subTab == tab,
                        onClick = { subTab = tab },
                        label = { Text(tab.label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (subTab == HistoryChartsSubTab.CHARTS) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CyberKpiCard(
                            title = "WORKOUTS",
                            value = stats.totalWorkouts.toString(),
                            subtitle = "Avg ${stats.averageDurationMinutes} min",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        CyberKpiCard(
                            title = "WEEKLY STREAK",
                            value = "${stats.currentWeeklyStreak} WK",
                            subtitle = if (stats.currentWeeklyStreak > 0) "Active" else "Log 1 this wk",
                            accent = MaterialTheme.colorScheme.tertiary,
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val convertedTotal = weightUnit.fromKg(stats.totalVolumeKg)
                        val volumeLabel = when {
                            convertedTotal >= 1_000_000.0 -> "${((convertedTotal / 100_000.0).roundToInt() / 10.0)}M ${weightUnit.symbol}"
                            convertedTotal >= 1000.0 -> "${((convertedTotal / 100.0).roundToInt() / 10.0)}k ${weightUnit.symbol}"
                            else -> weightUnit.format(stats.totalVolumeKg)
                        }
                        CyberKpiCard(
                            title = "TOTAL VOLUME",
                            value = volumeLabel,
                            subtitle = "Clean sets",
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        CyberKpiCard(
                            title = "TRACKED LIFTS",
                            value = stats.personalRecords.size.toString(),
                            subtitle = "${stats.totalCompletedSets} sets logged",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (stats.totalWorkouts == 0) {
                item {
                    CyberCard(accentColor = MaterialTheme.colorScheme.secondary) {
                        Text(
                            text = "No training data yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Use CSV Import above or load sample sessions to populate charts, PRs, and achievements.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    csvImportLauncher.launch(arrayOf("text/csv", "text/plain", "*/*"))
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("CSV Import")
                            }
                            OutlinedButton(
                                onClick = onSeedSampleWorkouts,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Sample Data")
                            }
                        }
                    }
                }
            }

            item {
                CyberCard(accentColor = MaterialTheme.colorScheme.primary) {
                    Text(
                        text = "WEEKLY VOLUME (${weightUnit.symbol.uppercase()})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Last 6 weeks • typo outliers automatically discarded",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    WeeklyVolumeBarChart(
                        buckets = stats.weeklyBuckets,
                        weightUnit = weightUnit
                    )
                }
            }

            item {
                CyberCard(accentColor = MaterialTheme.colorScheme.secondary) {
                    Text(
                        text = "MUSCLE GROUP BALANCE",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(12.dp))
                    MuscleGroupDistributionChart(
                        stats = stats.muscleGroupBreakdown,
                        weightUnit = weightUnit
                    )
                }
            }

            item {
                CyberCard(accentColor = MaterialTheme.colorScheme.tertiary) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "PERSONAL RECORDS // WATHAN & EPLEY 1RM",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Text(
                        text = "Wathan formula for powerlifting/compounds • Epley default",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))

                    if (stats.personalRecords.isEmpty()) {
                        Text(
                            text = "Log or import weighted sets to unlock your PR leaderboard.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        stats.personalRecords.take(15).forEachIndexed { index, pr ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(Color(pr.muscleGroup.accentHex))
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = pr.exerciseName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Best: ${weightUnit.format(pr.maxWeightKg)} × ${pr.repsAtMaxWeight}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = weightUnit.format(pr.estimatedOneRepMaxKg),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${pr.formulaUsed.label.uppercase()} 1RM",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Filter by workout or exercise...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (filteredWorkouts.isEmpty()) {
                item {
                    CyberCard(accentColor = MaterialTheme.colorScheme.outline) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (workouts.isEmpty()) "No workouts logged yet" else "No matching workouts",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            } else {
                items(filteredWorkouts.take(120), key = { it.workout.id }) { session ->
                    HistorySessionCard(
                        session = session,
                        outlierSetIds = outlierSetIds,
                        weightUnit = weightUnit,
                        dateFormatter = dateFormatter,
                        onRepeat = { onRepeatWorkout(session) },
                        onSaveAsTemplate = { onSaveAsTemplate(session) },
                        onDelete = { pendingDelete = session.workout }
                    )
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Workout?") },
            text = { Text("Remove \"${target.name}\" from History permanently?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteWorkout(target)
                        pendingDelete = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CyberKpiCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null
) {
    CyberCard(accentColor = accent, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            icon?.invoke()
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = accent
        )
    }
}

@Composable
private fun HistorySessionCard(
    session: WorkoutWithSets,
    outlierSetIds: Set<Long>,
    weightUnit: WeightUnit,
    dateFormatter: DateTimeFormatter,
    onRepeat: () -> Unit,
    onSaveAsTemplate: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    val formattedDate = remember(session.workout.startedAtEpochMs) {
        dateFormatter.format(
            Instant.ofEpochMilli(session.workout.startedAtEpochMs).atZone(ZoneId.systemDefault())
        )
    }

    val cleanSets = remember(session.sets, outlierSetIds) {
        session.sets.filterNot { it.id in outlierSetIds }
    }
    val cleanVolumeKg = remember(cleanSets) {
        cleanSets.filter { it.isCompleted }.sumOf { it.weightKg * it.reps }
    }
    val groupedSets = remember(session.sets) {
        session.sets.groupBy { it.exerciseName }
    }

    CyberCard(
        accentColor = MaterialTheme.colorScheme.primary,
        onClick = { expanded = !expanded }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.workout.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = StatsCalculator.formatDuration(session.workout.durationSeconds),
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Text(
                text = "${cleanSets.count { it.isCompleted }} sets",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = weightUnit.format(cleanVolumeKg),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 10.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(8.dp))

                groupedSets.forEach { (exerciseName, sets) ->
                    Text(
                        text = exerciseName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    sets.sortedBy { it.setNumber }.forEach { s ->
                        val isOutlier = s.id in outlierSetIds
                        val detail = when {
                            s.durationSeconds > 0 && s.reps == 0 -> "${s.durationSeconds}s"
                            s.weightKg == 0.0 -> "${s.reps} reps (BW)"
                            else -> "${weightUnit.format(s.weightKg)} × ${s.reps} reps"
                        }
                        val rpeTag = s.rpe?.let { " • RPE $it" } ?: ""
                        val outlierTag = if (isOutlier) " [OUTLIER EXCLUDED]" else ""
                        Text(
                            text = "  #${s.setNumber}: $detail$rpeTag$outlierTag",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isOutlier) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onRepeat,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Repeat", style = MaterialTheme.typography.labelSmall)
                    }
                    FilledTonalButton(
                        onClick = onSaveAsTemplate,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Template", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
