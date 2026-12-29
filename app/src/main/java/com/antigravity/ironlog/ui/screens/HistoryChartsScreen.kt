package com.antigravity.ironlog.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import com.antigravity.ironlog.util.PerformedLiftSummary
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.ironlog.data.local.WorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.PrTimeRange
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.ui.components.CyberButtonShape
import com.antigravity.ironlog.ui.components.CyberCard
import com.antigravity.ironlog.ui.theme.recordInk
import com.antigravity.ironlog.ui.theme.CyberColors
import com.antigravity.ironlog.ui.components.CyberChipShape
import com.antigravity.ironlog.ui.components.Lift30DayBestSetChart
import com.antigravity.ironlog.ui.components.WeeklyVolumeBarChart
import com.antigravity.ironlog.util.LiftProgressSummary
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
    OVERVIEW("Overview"),
    HISTORY("Workout Log")
}

@Composable
fun HistoryChartsScreen(
    catalog:List<com.antigravity.ironlog.data.local.ExerciseCatalogEntity> = emptyList(),phase:String="",
    weightLogs: List<com.antigravity.ironlog.data.local.WeightLogEntity>,
    measurements: List<com.antigravity.ironlog.data.local.BodyMeasurementEntity>,
    workouts: List<WorkoutWithSets>,
    outlierSetIds: Set<Long>,
    stats: WorkoutStatsSummary,
    weightUnit: WeightUnit,
    prTimeRange: PrTimeRange,
    onResumeWorkout: (Long) -> Unit = {},
    onRepeatWorkout: (WorkoutWithSets) -> Unit,
    onSaveAsTemplate: (WorkoutWithSets) -> Unit,
    onDeleteWorkout: (WorkoutEntity) -> Unit,
    onImportCsv: (String) -> Unit,
    onSeedSampleWorkouts: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var subTab by rememberSaveable { mutableStateOf(HistoryChartsSubTab.OVERVIEW) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var liftSearchQuery by rememberSaveable { mutableStateOf("") }
    var showAllLifts by rememberSaveable { mutableStateOf(false) }
    var selectedLiftName by remember { mutableStateOf<String?>(null) }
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

    val equipment by LocalGym.current.equipment.collectAsState()
    val formula = equipment.formula
    val trendSessions = remember(workouts, outlierSetIds) {
        workouts.map { w -> w.copy(sets = w.sets.filter { it.id !in outlierSetIds && it.tags and com.antigravity.ironlog.util.LiftingMath.VARIATIONS == 0 }) }
    }
    val performedLifts by rememberResult<List<PerformedLiftSummary>>(emptyList(), trendSessions, outlierSetIds, prTimeRange, formula) {
        StatsCalculator.buildPerformedLiftsIndex(trendSessions, outlierSetIds, prTimeRange = prTimeRange, formulaPreference = formula)
    }

    val liftQuery = liftSearchQuery.trim()
    val lifts = performedLifts
    val filteredPerformedLifts by rememberResult<List<PerformedLiftSummary>>(emptyList(), lifts, liftQuery) {
        if (liftQuery.isEmpty()) lifts.take(25)
        else lifts.asSequence().filter {
            com.antigravity.ironlog.util.ExerciseSearchEngine.matchesAllTokens(
                liftQuery, it.exerciseName, it.muscleGroup.displayName
            )
        }.take(50).toList()
    }

    val selectedLiftProgress = remember(selectedLiftName, trendSessions, outlierSetIds, formula) {
        selectedLiftName?.let { name ->
            StatsCalculator.buildLiftProgress(
                exerciseName = name,
                completedWorkouts = trendSessions,
                formulaPreference = formula,
                outlierSetIds = outlierSetIds
            )
        }
    }

    val workoutQuery = searchQuery.trim()
    val filteredWorkouts by rememberResult(emptyList<WorkoutWithSets>(), workouts, workoutQuery) {
        if (workoutQuery.isEmpty()) workouts
        else workouts.filter { w ->
            w.workout.name.contains(workoutQuery, ignoreCase = true) ||
                w.sets.any { it.exerciseName.contains(workoutQuery, ignoreCase = true) }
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                HistoryChartsSubTab.entries.forEach { tab ->
                    FilterChip(
                        selected = subTab == tab,
                        onClick = { subTab = tab },
                        label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.weight(1f)
                    )
                }
                FilledTonalButton(
                    onClick = {
                        csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                    },
                    shape = CyberButtonShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = "CSV Import", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("CSV", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }

        if (subTab == HistoryChartsSubTab.OVERVIEW) {
            item { ComparePeriods(workouts,catalog,outlierSetIds,equipment,weightUnit,phase,
                measurements.map { it.recordedAtEpochMs to it.weightKg }+weightLogs.map { it.recordedAtEpochMs to it.weightKg }) }
            item { StrengthCharts(workouts, trendSessions, measurements, weightLogs, weightUnit) }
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
                            value = performedLifts.size.toString(),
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
                            text = "Use CSV Import above or load sample sessions to populate history, lift charts, and achievements.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    csvImportLauncher.launch(arrayOf("text/csv", "text/plain", "*/*"))
                                },
                                shape = CyberButtonShape
                            ) {
                                Text("CSV Import")
                            }
                            OutlinedButton(
                                onClick = onSeedSampleWorkouts,
                                shape = CyberButtonShape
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

            // Performed Lifts Search (collapsed by default with only search visible)
            item {
                val isListVisible = showAllLifts || liftSearchQuery.isNotBlank()
                CyberCard(accentColor = MaterialTheme.colorScheme.tertiary) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAllLifts = !showAllLifts }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "PERFORMED LIFTS (${performedLifts.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (isListVisible) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isListVisible) "Collapse" else "Expand",
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = liftSearchQuery,
                        onValueChange = { liftSearchQuery = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (liftSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { liftSearchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        placeholder = { Text("Search performed lifts...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        shape = CyberButtonShape,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (isListVisible) {
                        Spacer(Modifier.height(10.dp))

                        if (performedLifts.isEmpty()) {
                            Text(
                                text = "Log or import workouts to search your performed lifts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (filteredPerformedLifts.isEmpty()) {
                            Text(
                                text = "No performed lifts matching \"$liftSearchQuery\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            filteredPerformedLifts.forEachIndexed { index, lift ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedLiftName = lift.exerciseName }
                                        .padding(vertical = 2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(com.antigravity.ironlog.ui.theme.liftAccent(Color(lift.muscleGroup.accentHex)))
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = lift.exerciseName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val lastDesc = if (lift.lastWeightKg > 0.0) {
                                                "Last: ${weightUnit.format(lift.lastWeightKg)} × ${lift.lastReps}"
                                            } else {
                                                "Last: BW × ${lift.lastReps}"
                                            }
                                            Text(
                                                text = "$lastDesc • ${lift.sessionCount} sessions",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(horizontalAlignment = Alignment.End) {
                                            val bestLabel = when {
                                                lift.bestWeightKg > 0.0 -> "${weightUnit.format(lift.bestWeightKg)} × ${lift.bestReps}"
                                                lift.bestReps > 0 -> "${lift.bestReps} reps"
                                                else -> "No ${prTimeRange.shortLabel.lowercase()} PR"
                                            }
                                            Text(
                                                text = bestLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "30d chart",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary,
                                                maxLines = 1
                                            )
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                                            contentDescription = "Open lift chart",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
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
                val latest=workouts.maxWithOrNull(compareBy({it.workout.finishedAtEpochMs},{it.workout.id}))?.workout?.id
                items(filteredWorkouts.take(120), key = { it.workout.id }) { session ->
                    HistorySessionCard(
                        session = session,
                        outlierSetIds = outlierSetIds,
                        weightUnit = weightUnit,
                        dateFormatter = dateFormatter,
                        resume = if(session.workout.id==latest) ({onResumeWorkout(session.workout.id)}) else null,
                        onRepeat = { onRepeatWorkout(session) },
                        onSaveAsTemplate = { onSaveAsTemplate(session) },
                        onDelete = { pendingDelete = session.workout }
                    )
                }
            }
        }
    }

    selectedLiftProgress?.let { progress ->
        LiftProgressBottomSheet(
            progress = progress,
            weightUnit = weightUnit,
            prTimeRange = prTimeRange,
            onDismiss = { selectedLiftName = null }
        )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiftProgressBottomSheet(
    progress: LiftProgressSummary,
    weightUnit: WeightUnit,
    prTimeRange: PrTimeRange,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = com.antigravity.ironlog.ui.theme.liftAccent(Color(progress.muscleGroup.accentHex))
    val dayFmt = remember { DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US) }
    val shortDayFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.US) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Column {
                Text(
                    text = progress.exerciseName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${progress.muscleGroup.displayName.uppercase()} // ${progress.totalSessionsLogged} SESSIONS LOGGED",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }

            // 1. Best Set (respects PR timeframe setting: Last 12 Months vs All Time)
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
                        text = "BEST SET // ${prTimeRange.label.uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                Spacer(Modifier.height(8.dp))
                val bestInWindow = if (prTimeRange == PrTimeRange.LAST_YEAR) {
                    progress.bestSetLastYear
                } else {
                    progress.bestSetAllTime
                }
                if (bestInWindow != null) {
                    val bestSetLabel = if (bestInWindow.isWeighted) {
                        "${weightUnit.format(bestInWindow.weightKg)} × ${bestInWindow.reps} reps"
                    } else {
                        "Bodyweight × ${bestInWindow.reps} reps"
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bestSetLabel,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 22.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Performed on ${dayFmt.format(bestInWindow.date)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (bestInWindow.isWeighted && bestInWindow.estimatedOneRepMaxKg > 0.0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = weightUnit.format(bestInWindow.estimatedOneRepMaxKg),
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "EST. 1RM",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "No completed sets logged in ${prTimeRange.label.lowercase()}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (prTimeRange == PrTimeRange.LAST_YEAR) {
                        progress.bestSetAllTime?.let { allTime ->
                            Spacer(Modifier.height(4.dp))
                            val label = if (allTime.isWeighted) {
                                "${weightUnit.format(allTime.weightKg)} × ${allTime.reps}"
                            } else {
                                "BW × ${allTime.reps}"
                            }
                            Text(
                                text = "Older all-time best: $label (${dayFmt.format(allTime.date)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 2. 30-Day Best Performed Sets Chart + Session List
            CyberCard(accentColor = accent) {
                Text(
                    text = "30-DAY BEST PERFORMED SETS",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
                Text(
                    text = "Top clean working set from each session in the last 30 days",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                Lift30DayBestSetChart(
                    points = progress.last30DayPoints,
                    weightUnit = weightUnit,
                    accentColor = accent
                )

                if (progress.last30DayPoints.isNotEmpty()) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                    progress.last30DayPoints.asReversed().forEach { pt ->
                        val setText = if (pt.isWeighted) {
                            "${weightUnit.format(pt.weightKg)} × ${pt.reps}"
                        } else {
                            "BW × ${pt.reps} reps"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Text(
                                text = shortDayFmt.format(pt.date),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = setText,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (pt.isWeighted) {
                                Text(
                                    text = "1RM ${weightUnit.format(pt.estimatedOneRepMaxKg)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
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
internal fun HistorySessionCard(
    inspect:Boolean=false,
    session: WorkoutWithSets,
    outlierSetIds: Set<Long>,
    weightUnit: WeightUnit,
    dateFormatter: DateTimeFormatter,
    resume:(()->Unit)?,
    onRepeat: () -> Unit,
    onSaveAsTemplate: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(inspect) }

    val formattedDate = remember(session.workout.startedAtEpochMs) {
        dateFormatter.format(
            Instant.ofEpochMilli(session.workout.startedAtEpochMs).atZone(ZoneId.systemDefault())
        )
    }

    val cleanSets = remember(session.sets, outlierSetIds) {
        session.sets.filterNot { it.id in outlierSetIds || it.isWarmup }
    }
    val cleanVolumeKg = remember(cleanSets) {
        cleanSets.filter { it.isCompleted }.sumOf { it.weightKg * it.reps }
    }
    val groupedSets = remember(session.sets,inspect) {
        com.antigravity.ironlog.util.SessionRules.historyExercises(if(inspect)session.sets.filter{it.isCompleted} else session.sets)
    }
    val prCount = remember(session.sets) {
        session.sets.count { it.isCompleted && it.isPr }
    }

    CyberCard(
        accentColor = if (prCount > 0) recordInk else MaterialTheme.colorScheme.primary,
        onClick = { expanded = !expanded }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = session.workout.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (prCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = recordInk.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, recordInk)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = "PRs hit",
                                    tint = recordInk,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = "$prCount PR${if (prCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = recordInk
                                )
                            }
                        }
                    }
                }
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = if (prCount > 0) recordInk else MaterialTheme.colorScheme.primary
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
                text = "${session.performedSetCount} sets",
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
                resume?.let { action -> androidx.compose.material3.TextButton(onClick=action){Text("Resume workout")} }
                ShareCardButton(session, weightUnit)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(8.dp))

                groupedSets.forEach { (exerciseName, sets) ->
                    Text(
                        text = exerciseName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val exerciseNote = sets.firstOrNull { it.notes.isNotBlank() }?.notes.orEmpty()
                    if (exerciseNote.isNotBlank()) {
                        Text(
                            text = "Note: $exerciseNote",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                        )
                    }
                    sets.sortedBy { it.setNumber }.forEach { s ->
                        val isOutlier = s.id in outlierSetIds
                        val detail = when {
                            s.durationSeconds > 0 && s.reps == 0 -> "${s.durationSeconds}s"
                            s.weightKg == 0.0 -> "${s.reps} reps (BW)"
                            else -> "${weightUnit.format(s.weightKg)} × ${s.reps} reps"
                        }
                        val rpeTag = s.rpe?.let {
                            val rpeDisplay = if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
                            " • RPE $rpeDisplay"
                        } ?: ""
                        val prTag = if (s.prMask != 0) com.antigravity.ironlog.util.StrengthAnalytics.badges(s.prMask, s.reps).joinToString("") { " · $it" }
                            else if (s.isPr) "  🏆 PR" else ""
                        val tags = com.antigravity.ironlog.util.LiftingMath.tagNames.filterIndexed { i, _ -> s.tags and (1 shl i) != 0 }
                        val outlierTag = if (isOutlier) " [OUTLIER EXCLUDED]" else ""
                        Text(
                            text = "  #${s.setNumber}: $detail$rpeTag$prTag$outlierTag" + tags.joinToString("") { " · $it" },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (s.isPr) FontWeight.Bold else FontWeight.Normal,
                            color = when {
                                isOutlier -> MaterialTheme.colorScheme.error
                                s.isPr -> recordInk
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }

                if(!inspect) Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onRepeat,
                        shape = CyberButtonShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Repeat", style = MaterialTheme.typography.labelSmall)
                    }
                    FilledTonalButton(
                        onClick = onSaveAsTemplate,
                        shape = CyberButtonShape,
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
