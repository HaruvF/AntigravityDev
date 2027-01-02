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
 */
@Composable
fun PostWorkoutSummaryDialog(
    summary: PostWorkoutSummaryData,
    onReview:(com.antigravity.ironlog.blocks.Review,Boolean)->Unit,
    weightUnit: WeightUnit,
    onSaveRpe: (setId: Long, rpe: Double) -> Unit,
    onResume: () -> Unit = {},
    onDone: (String) -> Unit
) {
    val tokens = LocalRpeThemeTokens.current
    var nextNote by androidx.compose.runtime.saveable.rememberSaveable(summary.finishedWorkout.workout.id) { mutableStateOf("") }
    var selectedRpe by remember(summary.finishedWorkout.workout.id) {
        mutableStateOf(summary.hardestSet?.rpe?.takeIf { it in 5.0..10.0 } ?: 0.0)
    }

    Dialog(
        onDismissRequest = { onDone(nextNote) },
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

                summary.reviews.forEach{review->
                    val a=review.change
                    var details by remember(a){mutableStateOf(false)}
                    val m=review.block.plan.maxes.getValue(a.base)
                    fun reference(value:Double)=java.math.BigDecimal.valueOf(weightUnit.fromKg(value/m.factor)).setScale(4,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()+" "+weightUnit.symbol
                    if(a.heavy!=null)Text("Next heavy "+a.base+" · "+a.heavy.loads.joinToString(" / "){weightUnit.format(it)}+" × "+a.heavy.reps)
                    else Text(a.base.replaceFirstChar{it.uppercase()}+" max · "+reference(a.before)+" → "+reference(a.after))
                    Text(a.reason+" · "+a.changes.size+if(review.applied)" updated" else " upcoming",style=MaterialTheme.typography.bodySmall)
                    Row{
                        androidx.compose.material3.TextButton({onReview(review,true)}){Text(if(review.applied)"Undo" else "Apply")}
                        androidx.compose.material3.TextButton({details=!details}){Text(if(review.applied)"View changes" else "Preview")}
                        if(!review.applied)androidx.compose.material3.TextButton({onReview(review,false)}){Text("Dismiss")}
                    }
                    if(details)Text(a.changes.joinToString("\n"),style=MaterialTheme.typography.bodySmall)
                }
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
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Icon(Icons.Rounded.EmojiEvents, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${summary.prsHitCount} NEW PR${if (summary.prsHitCount == 1) "" else "S"} HIT THIS SESSION!",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                androidx.compose.material3.TextButton(onClick=onResume){Text("Resume workout")}
                com.antigravity.ironlog.ui.screens.ShareCardButton(summary.finishedWorkout, weightUnit)

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = nextNote, onValueChange = { nextNote = it },
                    label = { Text("Notes for next workout") },
                    supportingText = { Text(if (summary.wasFromTemplate) "Shown next time you start this template."
                        else "Shown next time if you save this workout as a template.") },
                    modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4
                )

                // Hardest working set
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

                    (10..20).chunked(4).forEach { group ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            group.forEach { half ->
                                val value = half / 2.0
                                androidx.compose.material3.FilterChip(
                                    selected = selectedRpe == value,
                                    onClick = { selectedRpe = value },
                                    label = { Text(value.toString()) }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                CyberButton(
                    onClick = {
                        val target = summary.hardestSet
                        if (target != null && selectedRpe in 5.0..10.0 && selectedRpe != target.rpe) {
                            onSaveRpe(target.id, selectedRpe)
                        }
                        onDone(nextNote)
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
                        color = MaterialTheme.colorScheme.primary,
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
                    Text("Let’s keep it pushin!", maxLines = 1)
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
