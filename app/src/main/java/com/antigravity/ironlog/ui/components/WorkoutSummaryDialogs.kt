package com.antigravity.ironlog.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.ui.theme.CyberColors
import com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens
import com.antigravity.ironlog.util.StatsCalculator
import com.antigravity.ironlog.util.WeeklySummaryReport
import com.antigravity.ironlog.viewmodel.PostWorkoutSummaryData
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Post-workout celebration modal:
 * - "YOU CRUSHED IT TODAY!"
 * - Workouts remaining this week toward weekly goal
 * - Auto-selects the hardest set (by weight) and asks the user to rate RPE 1–10
 *   with a SECRET RPE 11 option unlocked by tapping 10!
 */
@Composable
fun PostWorkoutSummaryDialog(
    summary: PostWorkoutSummaryData,
    weightUnit: WeightUnit,
    onSaveRpe: (setId: Long, rpe: Double) -> Unit,
    onDone: () -> Unit
) {
    val tokens = LocalRpeThemeTokens.current
    var selectedRpe by remember(summary.finishedWorkout.workout.id) {
        mutableIntStateOf(summary.hardestSet?.rpe?.toInt() ?: 0)
    }
    var secret11Unlocked by remember(summary.finishedWorkout.workout.id) {
        mutableStateOf((summary.hardestSet?.rpe ?: 0.0) >= 10.0)
    }

    Dialog(
        onDismissRequest = onDone,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = tokens.cardShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Whatshot,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "YOU CRUSHED IT TODAY!",
                    fontFamily = tokens.headerFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 21.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = summary.finishedWorkout.workout.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(12.dp))

                // Weekly Goal Progress Banner
                val goalBannerText = if (summary.workoutsRemainingThisWeek <= 0) {
                    "WEEKLY GOAL CRUSHED! (${summary.workoutsThisWeek}/${summary.weeklyGoal} this week)"
                } else {
                    val unitWord = if (summary.workoutsRemainingThisWeek == 1) "workout" else "workouts"
                    "You have ${summary.workoutsRemainingThisWeek} $unitWord remaining this week to crush your goal (${summary.workoutsThisWeek}/${summary.weeklyGoal})"
                }
                Surface(
                    shape = tokens.chipShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = goalBannerText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Session Metrics Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SummaryStatChip("TIME", StatsCalculator.formatDuration(summary.durationSeconds), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    SummaryStatChip("SETS", "${summary.completedSetsCount}", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                    SummaryStatChip("VOLUME", weightUnit.format(summary.totalVolumeKg), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                }

                if (summary.prsHitCount > 0) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = tokens.chipShape,
                        color = CyberColors.GoldTrophy.copy(alpha = 0.20f),
                        border = BorderStroke(1.5.dp, CyberColors.GoldTrophy)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Icon(Icons.Rounded.EmojiEvents, null, tint = CyberColors.GoldTrophy, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${summary.prsHitCount} NEW PR${if (summary.prsHitCount == 1) "" else "S"} HIT THIS SESSION!",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = CyberColors.GoldTrophy
                            )
                        }
                    }
                }

                // Auto-selected Hardest Set RPE Rater (1-10 + Secret 11)
                summary.hardestSet?.let { hardest ->
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "RATE YOUR HARDEST SET (RPE)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(4.dp))
                    val loadText = if (hardest.weightKg > 0.0) {
                        "${weightUnit.format(hardest.weightKg)} × ${hardest.reps} reps"
                    } else {
                        "BW × ${hardest.reps} reps"
                    }
                    Text(
                        text = "${hardest.exerciseName} • $loadText",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))

                    // Row 1: 1..5
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        (1..5).forEach { r ->
                            RpePillButton(
                                value = r,
                                selected = selectedRpe == r,
                                isSecret11 = false,
                                onClick = { selectedRpe = r },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    // Row 2: 6..10
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        (6..10).forEach { r ->
                            RpePillButton(
                                value = r,
                                selected = selectedRpe == r,
                                isSecret11 = false,
                                onClick = {
                                    if (r == 10) {
                                        if (selectedRpe == 10) {
                                            secret11Unlocked = true
                                        } else {
                                            selectedRpe = 10
                                            secret11Unlocked = true
                                        }
                                    } else {
                                        selectedRpe = r
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Secret RPE 11 option revealed once the athlete dares to tap 10!
                    AnimatedVisibility(visible = secret11Unlocked) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        ) {
                            Surface(
                                onClick = { selectedRpe = 11 },
                                shape = tokens.chipShape,
                                color = if (selectedRpe == 11) Color(0xFFFF1E27) else Color(0xFF2B0A0D),
                                border = BorderStroke(
                                    width = if (selectedRpe == 11) 2.5.dp else 1.5.dp,
                                    color = if (selectedRpe == 11) CyberColors.GoldTrophy else Color(0xFFFF4D00)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = if (selectedRpe == 11) Color.White else CyberColors.GoldTrophy,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (selectedRpe == 11) "RPE 11 SELECTED — BEYOND FAILURE 🔥"
                                        else "SECRET: PUSH TO RPE 11?",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                CyberButton(
                    onClick = {
                        val target = summary.hardestSet
                        if (target != null && selectedRpe in 1..11) {
                            onSaveRpe(target.id, selectedRpe.toDouble())
                        }
                        onDone()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (selectedRpe > 0) "SAVE RPE $selectedRpe & CONTINUE" else "LET'S GOOO!", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun RpePillButton(
    value: Int,
    selected: Boolean,
    isSecret11: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when {
        isSecret11 -> Color(0xFFFF1E27)
        value >= 9 -> MaterialTheme.colorScheme.secondary
        value >= 7 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.tertiary
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent else MaterialTheme.colorScheme.surfaceContainer)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Text(
            text = "$value",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            fontSize = 14.sp,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Prompt shown after closing the post-workout summary if the session did NOT originate from a template.
 */
@Composable
fun SaveWorkoutAsTemplateDialog(
    workout: WorkoutWithSets,
    existingFolders: List<String>,
    onConfirmSave: (title: String, folderName: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(workout.workout.id) { mutableStateOf(workout.workout.name) }
    var selectedFolder by remember(workout.workout.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("SAVE AS TEMPLATE?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Turn this custom session (${workout.exerciseCount} exercises) into a reusable workout template?",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Template Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (existingFolders.isNotEmpty()) {
                    Text(
                        text = "Folder (optional)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = selectedFolder.isBlank(),
                            onClick = { selectedFolder = "" },
                            label = { Text("None") }
                        )
                        existingFolders.forEach { folder ->
                            FilterChip(
                                selected = selectedFolder == folder,
                                onClick = { selectedFolder = folder },
                                label = { Text(folder) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            CyberButton(
                onClick = { onConfirmSave(title.trim().ifEmpty { workout.workout.name }, selectedFolder) }
            ) {
                Text("SAVE TEMPLATE")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("NOT NOW")
            }
        }
    )
}

/**
 * Weekly Summary Popup showing workouts, combined workout+steps calories, volume lifted, PRs hit,
 * and a high-energy motivation message from the 10-message hype pool.
 */
@Composable
fun WeeklySummaryDialog(
    report: WeeklySummaryReport,
    weightUnit: WeightUnit,
    onDismiss: () -> Unit
) {
    val tokens = LocalRpeThemeTokens.current
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.US) }
    val rangeLabel = "${report.weekStartDate.format(dateFmt)} – ${report.weekEndDate.format(dateFmt)}"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = tokens.cardShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.secondary),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FitnessCenter,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(38.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "WEEKLY SUMMARY",
                    fontFamily = tokens.headerFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = rangeLabel.uppercase(Locale.US),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SummaryStatChip(
                        label = "WORKOUTS",
                        value = "${report.workoutsCompleted}/${report.weeklyGoal}",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStatChip(
                        label = "PRS HIT",
                        value = "${report.prsHitCount}",
                        color = CyberColors.GoldTrophy,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SummaryStatChip(
                        label = "WEIGHT LIFTED",
                        value = weightUnit.format(report.totalVolumeKg),
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStatChip(
                        label = "CALORIES BURNED",
                        value = "${report.totalCaloriesBurned} kcal",
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Workouts: ${report.workoutCaloriesBurned} kcal  •  Steps: ${report.stepCaloriesBurned} kcal",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(14.dp))

                // Motivation banner
                Surface(
                    shape = tokens.chipShape,
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                                    )
                                )
                            )
                            .padding(14.dp)
                    ) {
                        Text(
                            text = report.motivationMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                CyberButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("LET'S GOOO!! 🔥", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SummaryStatChip(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Text(
                text = value,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 15.sp,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
