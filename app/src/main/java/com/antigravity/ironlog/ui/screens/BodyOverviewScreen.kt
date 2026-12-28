package com.antigravity.ironlog.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.antigravity.ironlog.data.health.HealthConnectManager
import com.antigravity.ironlog.data.health.HealthConnectStatus
import com.antigravity.ironlog.data.health.HealthStepsSnapshot
import com.antigravity.ironlog.data.local.BodyMeasurementEntity
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.WeightLogEntity
import com.antigravity.ironlog.data.model.CalorieGoalMode
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.ui.components.CyberButton
import com.antigravity.ironlog.ui.components.CyberButtonShape
import com.antigravity.ironlog.ui.components.CyberCard
import com.antigravity.ironlog.ui.components.CyberChipShape
import com.antigravity.ironlog.ui.components.CyberOutlinedButton
import com.antigravity.ironlog.ui.components.CyberTonalButton
import com.antigravity.ironlog.ui.components.MetricTrendLineChart
import com.antigravity.ironlog.ui.components.MetricTrendPoint
import com.antigravity.ironlog.ui.components.WeeklyBodyHeatmapCard
import com.antigravity.ironlog.ui.theme.CyberColors
import com.antigravity.ironlog.util.AchievementsEngine
import com.antigravity.ironlog.util.AchievementsOverview
import com.antigravity.ironlog.util.BodyMetricsCalculator
import com.antigravity.ironlog.util.DailyMaintenanceSummary
import com.antigravity.ironlog.util.WeeklyMuscleRecord
import com.antigravity.ironlog.util.WeightGoalStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun BodyOverviewScreen(
    history:List<com.antigravity.ironlog.data.local.WorkoutWithSets> = emptyList(),
    patterns:List<com.antigravity.ironlog.util.OverloadSuggestion> = emptyList(),
    effort: com.antigravity.ironlog.util.SessionRules.Effort,
    measurements: List<BodyMeasurementEntity>,
    weightLogs: List<WeightLogEntity>,
    weeklyMuscleRecords: List<WeeklyMuscleRecord>,
    exerciseCatalog: List<ExerciseCatalogEntity>,
    achievements: AchievementsOverview,
    weightUnit: WeightUnit,
    calorieGoalMode: CalorieGoalMode,
    healthSteps: HealthStepsSnapshot,
    isRefreshingSteps: Boolean,
    manualStepsToday: Int,
    dailyMaintenance: DailyMaintenanceSummary,
    healthConnectManager: HealthConnectManager,
    onSetWeeklyGoal: (Int) -> Unit,
    onRefreshHealthSteps: (showFeedback: Boolean) -> Unit,
    onSetManualSteps: (Int) -> Unit,
    onSelectCalorieGoalMode: (CalorieGoalMode) -> Unit,
    onSetCustomCalorieDelta: (Int) -> Unit,
    onLogQuickWeight: (Double, String) -> Unit,
    onDeleteWeightLog: (Long) -> Unit,
    onSaveMeasurement: (
        weightKg: Double,
        heightCm: Double,
        waistCm: Double,
        neckCm: Double,
        hipCm: Double?,
        age: Int,
        isFemale: Boolean
    ) -> Unit,
    onDeleteMeasurement: (Long) -> Unit,
    onInspectExercise: (ExerciseCatalogEntity) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val latest = measurements.firstOrNull()
    val latestWeightLog = weightLogs.firstOrNull()
    val latestWeightKg = when {
        latestWeightLog != null && latest != null ->
            if (latestWeightLog.recordedAtEpochMs >= latest.recordedAtEpochMs) {
                latestWeightLog.weightKg
            } else {
                latest.weightKg
            }
        latestWeightLog != null -> latestWeightLog.weightKg
        latest != null -> latest.weightKg
        else -> null
    }
    val weightGoalEval = remember(weightLogs, calorieGoalMode, weightUnit) {
        AchievementsEngine.evaluateWeightGoal(weightLogs, calorieGoalMode, weightUnit)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onRefreshHealthSteps(false)
    }

    var weightHistoryExpanded by rememberSaveable { mutableStateOf(false) }
    var bfHistoryExpanded by rememberSaveable { mutableStateOf(false) }

    var quickWeightInput by remember(latestWeightKg, weightUnit) {
        mutableStateOf(
            latestWeightKg?.let { weightUnit.formatInput(it) } ?: if (weightUnit == WeightUnit.KG) "78" else "172"
        )
    }
    var quickWeightNote by remember { mutableStateOf("") }

    var weightText by remember(latest?.id, weightUnit) {
        mutableStateOf(
            latest?.let { weightUnit.formatInput(it.weightKg) } ?: if (weightUnit == WeightUnit.KG) "78" else "172"
        )
    }
    var heightText by remember(latest?.id) {
        mutableStateOf(latest?.heightCm?.roundToInt()?.toString() ?: "178")
    }
    var waistText by remember(latest?.id) {
        mutableStateOf(latest?.waistCm?.toString() ?: "82")
    }
    var neckText by remember(latest?.id) {
        mutableStateOf(latest?.neckCm?.toString() ?: "39")
    }
    var hipText by remember(latest?.id) {
        mutableStateOf(latest?.hipCm?.toString() ?: "96")
    }
    var ageText by remember(latest?.id) {
        mutableStateOf(latest?.age?.toString() ?: "28")
    }
    var isFemale by remember(latest?.id) {
        mutableStateOf(latest?.isFemale ?: false)
    }

    val healthPermissions = healthConnectManager.requiredPermissions
    val healthPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        if (granted.containsAll(healthPermissions)) {
            onNotify("Health Connect granted! Syncing steps...")
        } else {
            onNotify("Steps permission not granted — open HC Settings to enable")
        }
        onRefreshHealthSteps(true)
    }

    val parsedWeightKg = (weightText.toDoubleOrNull() ?: 0.0).let { weightUnit.toKg(it) }
    val parsedHeightCm = heightText.toDoubleOrNull() ?: 0.0
    val parsedWaistCm = waistText.toDoubleOrNull() ?: 0.0
    val parsedNeckCm = neckText.toDoubleOrNull() ?: 0.0
    val parsedHipCm = if (isFemale) hipText.toDoubleOrNull() else null
    val parsedAge = ageText.toIntOrNull() ?: 28

    val liveEstimate = remember(
        parsedWeightKg,
        parsedHeightCm,
        parsedWaistCm,
        parsedNeckCm,
        parsedHipCm,
        isFemale
    ) {
        BodyMetricsCalculator.calculateArmyNavyAverageBodyFat(
            weightKg = parsedWeightKg,
            heightCm = parsedHeightCm,
            waistCm = parsedWaistCm,
            neckCm = parsedNeckCm,
            isFemale = isFemale,
            hipCm = parsedHipCm
        )
    }

    val activeSteps = healthSteps.syncedStepsToday?.takeIf { it > 0 } ?: manualStepsToday
    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US) }

    val weightChartPoints = remember(weightLogs, weightUnit) {
        weightLogs.map { MetricTrendPoint(it.recordedAtEpochMs, weightUnit.fromKg(it.weightKg)) }
    }
    val bfChartPoints = remember(measurements) {
        measurements.map { MetricTrendPoint(it.recordedAtEpochMs, it.estimatedBodyFatPct) }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            CyberCard {
                Text("PRODUCTIVE EFFORT  •  RPE 7.5–9", style = MaterialTheme.typography.labelLarge)
                Text(if (effort.rated == 0) "Rate a working set to start tracking." else
                    "${effort.productive} / ${effort.rated} rated sessions • ${(100.0 * effort.productive / effort.rated + 0.5).toInt()}%")
                Text("Goal 80% • ${effort.high} consecutive sessions at 9.5–10", style = MaterialTheme.typography.bodySmall)
            }
        }
        // 1. Muscle Heatmap
        item {
            WeeklyBodyHeatmapCard(
                weeklyRecords = weeklyMuscleRecords,history=history,patterns=patterns,
                exerciseCatalog = exerciseCatalog,
                onInspectExercise = onInspectExercise
            )
        }

        // 2. Weekly Workout Goal (moved from Achievements, right below Muscle Heatmap)
        item {
            CyberCard(accentColor = MaterialTheme.colorScheme.primary) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "WEEKLY WORKOUT GOAL",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Streak: ${achievements.consecutiveGoalWeeks} wk • Cut/Bulk on-goal: ${achievements.goalPhaseWeeksAdhered} wk",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${achievements.workoutsThisWeek}/${achievements.weeklyGoalTarget}",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 24.sp,
                        color = if (achievements.workoutsThisWeek >= achievements.weeklyGoalTarget) {
                            com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))

                LinearProgressIndicator(
                    progress = {
                        (achievements.workoutsThisWeek.toFloat() / achievements.weeklyGoalTarget.coerceAtLeast(1))
                            .coerceIn(0f, 1f)
                    },
                    color = if (achievements.workoutsThisWeek >= achievements.weeklyGoalTarget) {
                        com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    (2..7).forEach { days ->
                        FilterChip(
                            selected = achievements.weeklyGoalTarget == days,
                            onClick = { onSetWeeklyGoal(days) },
                            label = { Text("$days days", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                        )
                    }
                }
            }
        }

        // 3. Daily Calorie Target
        item {
            CyberCard(accentColor = MaterialTheme.colorScheme.primary) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "DAILY CALORIE TARGET",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "MAINT: ${dailyMaintenance.totalMaintenanceKcal} kcal",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${dailyMaintenance.selectedTargetKcal}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 36.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "KCAL / DAY",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    val deltaSign = if (dailyMaintenance.selectedCalorieDelta >= 0) "+" else ""
                    Surface(
                        shape = CyberChipShape,
                        color = when {
                            dailyMaintenance.selectedCalorieDelta < 0 -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                            dailyMaintenance.selectedCalorieDelta > 0 -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f)
                            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        }
                    ) {
                        Text(
                            text = "$deltaSign${dailyMaintenance.selectedCalorieDelta} kcal",
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                dailyMaintenance.selectedCalorieDelta < 0 -> MaterialTheme.colorScheme.secondary
                                dailyMaintenance.selectedCalorieDelta > 0 -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "SELECT PHASE (CUT / MAINTAIN / BULK)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    CalorieGoalMode.entries.forEach { mode ->
                        val sign = if (mode.deltaKcal > 0) "+" else ""
                        val deltaStr = if (mode.deltaKcal == 0) "0" else "$sign${mode.deltaKcal}"
                        FilterChip(
                            selected = dailyMaintenance.selectedCalorieDelta == mode.deltaKcal,
                            onClick = { onSelectCalorieGoalMode(mode) },
                            label = { Text("${mode.label} ($deltaStr)", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Slider(
                    value = dailyMaintenance.selectedCalorieDelta.toFloat().coerceIn(-800f, 800f),
                    onValueChange = { raw ->
                        val snapped = (raw / 50f).roundToInt() * 50
                        onSetCustomCalorieDelta(snapped)
                    },
                    valueRange = -800f..800f
                )

                val totalF = dailyMaintenance.totalMaintenanceKcal.coerceAtLeast(1).toFloat()
                val baseW = (dailyMaintenance.baseDailyKcal / totalF).coerceAtLeast(0.1f)
                val stepW = (dailyMaintenance.stepCaloriesKcal / totalF).coerceAtLeast(0.02f)
                val wktW = (dailyMaintenance.workoutCaloriesKcal / totalF).coerceAtLeast(0.02f)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                ) {
                    Box(Modifier.weight(baseW).height(10.dp).background(MaterialTheme.colorScheme.primary))
                    Box(Modifier.weight(stepW).height(10.dp).background(com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent))
                    Box(Modifier.weight(wktW).height(10.dp).background(MaterialTheme.colorScheme.secondary))
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    EnergyPill("BASE", "${dailyMaintenance.baseDailyKcal}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    EnergyPill("STEPS", "+${dailyMaintenance.stepCaloriesKcal}", com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent, Modifier.weight(1f))
                    EnergyPill("WORKOUT", "+${dailyMaintenance.workoutCaloriesKcal}", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                }

                if (dailyMaintenance.todayWorkoutBreakdowns.isNotEmpty()) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                    dailyMaintenance.todayWorkoutBreakdowns.forEach { b ->
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = "${b.workoutName} (${b.durationMinutes}m • ${b.averageMet} MET)",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "+${b.caloriesBurned} kcal",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }

        // 4. Health Connect / Steps
        item {
            val triggerRefreshOrPermission: () -> Unit = {
                if (healthSteps.status == HealthConnectStatus.AVAILABLE_NEEDS_PERMISSION) {
                    healthPermissionLauncher.launch(healthPermissions)
                } else {
                    onRefreshHealthSteps(true)
                }
            }

            CyberCard(accentColor = com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent) {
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
                            imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                            contentDescription = null,
                            tint = com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "HEALTH CONNECT // STEPS",
                            style = MaterialTheme.typography.labelLarge,
                            color = com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        enabled = !isRefreshingSteps,
                        onClick = triggerRefreshOrPermission,
                        modifier = Modifier.size(34.dp)
                    ) {
                        if (isRefreshingSteps) {
                            CircularProgressIndicator(
                                color = com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh daily steps",
                                tint = com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "%,d".format(activeSteps),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 30.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "SOURCE: ${healthSteps.sourceLabel.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent,
                            maxLines = 1
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    if (healthSteps.status == HealthConnectStatus.AVAILABLE_NEEDS_PERMISSION) {
                        CyberButton(onClick = { healthPermissionLauncher.launch(healthPermissions) }) {
                            Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("ALLOW", maxLines = 1)
                        }
                    } else {
                        CyberTonalButton(
                            enabled = !isRefreshingSteps,
                            onClick = triggerRefreshOrPermission,
                            accentColor = com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent
                        ) {
                            Text(if (isRefreshingSteps) "..." else "SYNC", maxLines = 1)
                        }
                    }
                }

                if (!healthSteps.diagnosticMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = healthSteps.diagnosticMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CyberOutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(healthConnectManager.createHealthConnectSettingsIntent())
                            }.onFailure {
                                onNotify("Health Connect Settings unavailable on this device")
                            }
                        },
                        accentColor = com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("HC SETTINGS", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }

                    if (healthSteps.samsungHealthInstalled) {
                        CyberOutlinedButton(
                            onClick = {
                                val intent = healthConnectManager.createSamsungHealthIntent()
                                if (intent != null) {
                                    context.startActivity(intent)
                                } else {
                                    onNotify("Samsung Health not installed")
                                }
                            },
                            accentColor = com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("S. HEALTH", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }

                if (healthSteps.syncedStepsToday == null || healthSteps.syncedStepsToday == 0) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Manual Steps Fallback ($manualStepsToday steps)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = manualStepsToday.toFloat().coerceIn(0f, 25_000f),
                        onValueChange = { onSetManualSteps((it / 250f).roundToInt() * 250) },
                        valueRange = 0f..25_000f
                    )
                }
            }
        }

        // 5. Weight Log (with Graph + History Collapsed by Default)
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
                            imageVector = Icons.Rounded.Scale,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "WEIGHT LOG",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = "${achievements.goalPhaseWeeksAdhered} WK STREAK",
                        style = MaterialTheme.typography.labelSmall,
                        color = com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent,
                        maxLines = 1
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Cutting / Maintaining / Bulking goal selector
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = calorieGoalMode.isCut,
                        onClick = { onSelectCalorieGoalMode(CalorieGoalMode.CUT) },
                        label = { Text("Cutting", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                    )
                    FilterChip(
                        selected = !calorieGoalMode.isCut && !calorieGoalMode.isBulk,
                        onClick = { onSelectCalorieGoalMode(CalorieGoalMode.MAINTENANCE) },
                        label = { Text("Maintaining", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                    )
                    FilterChip(
                        selected = calorieGoalMode.isBulk,
                        onClick = { onSelectCalorieGoalMode(CalorieGoalMode.BULK) },
                        label = { Text("Bulking", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                    )
                }

                Spacer(Modifier.height(6.dp))

                // Live On-Goal / Off-Goal Status Banner
                val statusColor = when (weightGoalEval.status) {
                    WeightGoalStatus.ON_GOAL -> com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent
                    WeightGoalStatus.OFF_GOAL -> MaterialTheme.colorScheme.secondary
                    WeightGoalStatus.NEED_DATA -> MaterialTheme.colorScheme.primary
                }
                Surface(
                    shape = CyberButtonShape,
                    color = statusColor.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = weightGoalEval.headline,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = CyberChipShape,
                                color = statusColor.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = weightGoalEval.status.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = weightGoalEval.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Weight Trend Graph
                Spacer(Modifier.height(10.dp))
                MetricTrendLineChart(
                    points = weightChartPoints,
                    unitSuffix = weightUnit.symbol,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    emptyText = "Log weigh-ins to plot your weight trend graph."
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = quickWeightInput,
                        onValueChange = { quickWeightInput = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Weight (${weightUnit.symbol})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = quickWeightNote,
                        onValueChange = { quickWeightNote = it },
                        label = { Text("Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                }

                Spacer(Modifier.height(8.dp))

                CyberButton(
                    enabled = (quickWeightInput.toDoubleOrNull() ?: 0.0) > 20.0,
                    onClick = {
                        val parsed = quickWeightInput.toDoubleOrNull() ?: return@CyberButton
                        onLogQuickWeight(parsed, quickWeightNote)
                        quickWeightNote = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("REPORT WEIGHT")
                }

                // Collapsible Weight History (collapsed by default)
                if (weightLogs.isNotEmpty()) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { weightHistoryExpanded = !weightHistoryExpanded }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = "WEIGHT HISTORY (${weightLogs.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Icon(
                            imageVector = if (weightHistoryExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (weightHistoryExpanded) "Collapse weight history" else "Expand weight history",
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    if (weightHistoryExpanded) {
                        Spacer(Modifier.height(4.dp))
                        weightLogs.take(15).forEach { w ->
                            val d = dateFormatter.format(
                                Instant.ofEpochMilli(w.recordedAtEpochMs).atZone(ZoneId.systemDefault())
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${weightUnit.format(w.weightKg)} • $d${if (w.note.isNotBlank()) " (${w.note})" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onDeleteWeightLog(w.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete weight log",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. BF Estimate (with Graph + History Collapsed by Default)
        item {
            CyberCard(accentColor = MaterialTheme.colorScheme.secondary) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.MonitorWeight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "BF ESTIMATE",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                // BF% Trend Graph
                Spacer(Modifier.height(8.dp))
                MetricTrendLineChart(
                    points = bfChartPoints,
                    unitSuffix = "%",
                    accentColor = MaterialTheme.colorScheme.secondary,
                    emptyText = "Save BF check-ins to plot your body fat trend graph."
                )

                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isFemale,
                        onClick = { isFemale = false },
                        label = { Text("Male") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = isFemale,
                        onClick = { isFemale = true },
                        label = { Text("Female") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Weight (${weightUnit.symbol})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Height (cm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = waistText,
                        onValueChange = { waistText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Waist (cm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = neckText,
                        onValueChange = { neckText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Neck (cm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isFemale) {
                        OutlinedTextField(
                            value = hipText,
                            onValueChange = { hipText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Hip (cm)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { ageText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Age") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (liveEstimate != null) {
                    Surface(
                        shape = CyberButtonShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = "${liveEstimate.bodyFatPercent}% BF",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 26.sp,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "CLASS: ${liveEstimate.category.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "LBM: ${weightUnit.format(liveEstimate.leanBodyMassKg)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "FAT: ${weightUnit.format(liveEstimate.fatMassKg)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Enter valid measurements (waist > neck) to calculate BF Estimate.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(10.dp))

                CyberButton(
                    enabled = liveEstimate != null,
                    onClick = {
                        onSaveMeasurement(
                            parsedWeightKg,
                            parsedHeightCm,
                            parsedWaistCm,
                            parsedNeckCm,
                            parsedHipCm,
                            parsedAge,
                            isFemale
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SAVE BF ESTIMATE")
                }

                // Collapsible BF Estimate History (collapsed by default)
                if (measurements.isNotEmpty()) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { bfHistoryExpanded = !bfHistoryExpanded }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = "BF ESTIMATE HISTORY (${measurements.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Icon(
                            imageVector = if (bfHistoryExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (bfHistoryExpanded) "Collapse BF history" else "Expand BF history",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (bfHistoryExpanded) {
                        Spacer(Modifier.height(4.dp))
                        measurements.take(15).forEach { m ->
                            val formattedDate = dateFormatter.format(
                                Instant.ofEpochMilli(m.recordedAtEpochMs).atZone(ZoneId.systemDefault())
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${m.estimatedBodyFatPct}% BF • ${weightUnit.format(m.weightKg)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "$formattedDate • W ${m.waistCm}cm / N ${m.neckCm}cm • LBM ${weightUnit.format(m.leanBodyMassKg)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteMeasurement(m.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete measurement",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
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

@Composable
private fun EnergyPill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CyberButtonShape,
        color = color.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = color,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
