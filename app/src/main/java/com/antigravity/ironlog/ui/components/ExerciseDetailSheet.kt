package com.antigravity.ironlog.ui.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.ui.theme.CyberColors
import com.antigravity.ironlog.util.ExerciseGuidanceEngine
import com.antigravity.ironlog.util.ExerciseLoadTier
import com.antigravity.ironlog.util.ExercisePersonalRecord

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailBottomSheet(
    exercise: ExerciseCatalogEntity,
    userBodyWeightKg: Double,
    userPr: ExercisePersonalRecord?,
    weightUnit: WeightUnit,
    showAddToWorkoutButton: Boolean,
    onAddToWorkout: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val group = MuscleGroup.fromNameOrDefault(exercise.muscleGroup)
    val accent = Color(group.accentHex)
    val guidance = remember(exercise.name, userBodyWeightKg, userPr, weightUnit) {
        ExerciseGuidanceEngine.buildGuidance(exercise, userBodyWeightKg, userPr, weightUnit)
    }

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
                    text = exercise.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                val cleanEquip = exercise.equipment.takeUnless { it.contains("import", ignoreCase = true) || it.isBlank() }
                Text(
                    text = buildString {
                        append(guidance.tier.label.uppercase())
                        if (cleanEquip != null) append(" // ${cleanEquip.uppercase()}")
                        append(" // ${exercise.metValue} MET")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }

            // Visual Muscle Activation Diagram + Percentage Breakdown
            CyberCard(accentColor = accent) {
                Text(
                    text = "MUSCLE ACTIVATION MAP",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
                Spacer(Modifier.height(6.dp))
                ExerciseMuscleActivationVisual(
                    exerciseName = exercise.name,
                    primaryMuscle = exercise.primaryMuscle,
                    secondaryMuscles = exercise.secondaryMuscles,
                    muscleGroup = group
                )
            }

            // Suggested Rep Range & Light/Heavy Load
            val tierColor = when (guidance.tier) {
                ExerciseLoadTier.HEAVY_COMPOUND -> MaterialTheme.colorScheme.secondary
                ExerciseLoadTier.MODERATE_COMPOUND -> MaterialTheme.colorScheme.primary
                ExerciseLoadTier.ISOLATION -> CyberColors.AcidMint
            }
            CyberCard(accentColor = tierColor) {
                Text(
                    text = "SUGGESTED LOAD & REP RANGE",
                    style = MaterialTheme.typography.labelMedium,
                    color = tierColor
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IntelLoadBox("REPS", guidance.repRangeLabel, tierColor, Modifier.weight(1f))
                    IntelLoadBox("LIGHT", guidance.lightLoadLabel, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    IntelLoadBox("HEAVY", guidance.heavyLoadLabel, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = guidance.loadAdvice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (userPr != null) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    Text(
                        text = "LAST SESSION: ${weightUnit.format(userPr.lastWeightKg)} × ${userPr.lastReps}  •  EST. 1RM: ${weightUnit.format(userPr.lastEstimatedOneRepMaxKg)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    if (userPr.maxWeightKg > 0.0) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "BEST RECORD: ${weightUnit.format(userPr.maxWeightKg)} × ${userPr.repsAtMaxWeight}  •  ${userPr.formulaUsed.label} 1RM: ${weightUnit.format(userPr.estimatedOneRepMaxKg)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Form Cues & Instructions + Looping Form Demo Animation right below cues
            CyberCard(accentColor = MaterialTheme.colorScheme.primary) {
                Text(
                    text = "FORM CUES & EXECUTION",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                guidance.defaultCues.forEachIndexed { idx, step ->
                    Text(
                        text = "${idx + 1}. $step",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 3.dp)
                    )
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                ExerciseFormAnimation(
                    exerciseName = exercise.name,
                    muscleGroup = group,
                    accentColor = accent
                )
            }

            if (showAddToWorkoutButton) {
                CyberButton(
                    onClick = {
                        onAddToWorkout()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.FitnessCenter, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ADD TO WORKOUT", maxLines = 1)
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun IntelLoadBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
        ) {
            Text(
                text = value,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
