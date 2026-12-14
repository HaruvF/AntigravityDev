package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.antigravity.ironlog.ui.components.CyberCard
import com.antigravity.ironlog.ui.components.CyberSectionHeader
import com.antigravity.ironlog.ui.theme.CyberColors
import com.antigravity.ironlog.util.ExerciseGuidanceEngine
import com.antigravity.ironlog.util.ExerciseLoadTier
import com.antigravity.ironlog.util.ExercisePersonalRecord

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisesScreen(
    catalog: List<ExerciseCatalogEntity>,
    personalRecords: List<ExercisePersonalRecord>,
    userBodyWeightKg: Double,
    weightUnit: WeightUnit,
    hasActiveWorkout: Boolean,
    initialSelectedExercise: ExerciseCatalogEntity?,
    onClearInitialSelected: () -> Unit,
    onAddCustomExercise: (String, MuscleGroup) -> Unit,
    onAddExerciseToActiveWorkout: (String, MuscleGroup) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<MuscleGroup?>(null) }
    var inspectedExercise by remember { mutableStateOf<ExerciseCatalogEntity?>(null) }
    var showCustomDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialSelectedExercise) {
        if (initialSelectedExercise != null) {
            inspectedExercise = initialSelectedExercise
            onClearInitialSelected()
        }
    }

    val prByName = remember(personalRecords) {
        personalRecords.associateBy { it.exerciseName.lowercase() }
    }

    val filtered = remember(catalog, searchQuery, selectedGroup) {
        val q = searchQuery.trim()
        catalog.filter { ex ->
            val groupMatch = selectedGroup == null ||
                MuscleGroup.fromNameOrDefault(ex.muscleGroup) == selectedGroup
            val queryMatch = q.isEmpty() ||
                ex.name.contains(q, ignoreCase = true) ||
                ex.primaryMuscle.contains(q, ignoreCase = true) ||
                ex.equipment.contains(q, ignoreCase = true)
            groupMatch && queryMatch
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            CyberSectionHeader(
                title = "Exercises",
                subtitle = "${catalog.size} MOVEMENTS // CUES, MUSCLES & LOAD GUIDANCE",
                accentColor = MaterialTheme.colorScheme.primary,
                trailing = {
                    FilledTonalButton(
                        onClick = { showCustomDialog = true },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Custom", style = MaterialTheme.typography.labelSmall)
                    }
                }
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search exercise, muscle, or equipment...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = selectedGroup == null,
                    onClick = { selectedGroup = null },
                    label = { Text("All (${catalog.size})", style = MaterialTheme.typography.labelSmall) }
                )
                MuscleGroup.entries.forEach { group ->
                    FilterChip(
                        selected = selectedGroup == group,
                        onClick = { selectedGroup = if (selectedGroup == group) null else group },
                        label = { Text(group.displayName, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        items(filtered.take(120), key = { it.id }) { exercise ->
            val group = MuscleGroup.fromNameOrDefault(exercise.muscleGroup)
            val accent = Color(group.accentHex)
            val pr = prByName[exercise.name.lowercase()]
            val guidance = remember(exercise.id, userBodyWeightKg, pr, weightUnit) {
                ExerciseGuidanceEngine.buildGuidance(exercise, userBodyWeightKg, pr, weightUnit)
            }

            CyberCard(
                accentColor = accent,
                onClick = { inspectedExercise = exercise }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = exercise.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = accent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = (exercise.primaryMuscle.ifBlank { group.displayName }).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "${guidance.repRangeLabel} • ${exercise.equipment}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "View details",
                        tint = accent
                    )
                }
            }
        }
    }

    // Exercise Intel Modal Sheet
    inspectedExercise?.let { exercise ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val group = MuscleGroup.fromNameOrDefault(exercise.muscleGroup)
        val accent = Color(group.accentHex)
        val pr = prByName[exercise.name.lowercase()]
        val guidance = remember(exercise.id, userBodyWeightKg, pr, weightUnit) {
            ExerciseGuidanceEngine.buildGuidance(exercise, userBodyWeightKg, pr, weightUnit)
        }

        ModalBottomSheet(
            onDismissRequest = { inspectedExercise = null },
            sheetState = sheetState
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = exercise.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${guidance.tier.label.uppercase()} // ${exercise.equipment.uppercase()} // ${exercise.metValue} MET",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                }

                // Muscles Used
                CyberCard(accentColor = accent) {
                    Text(
                        text = "MUSCLES TARGETED",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Primary: ${exercise.primaryMuscle.ifBlank { group.displayName }}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (exercise.secondaryMuscles.isNotBlank()) {
                        Text(
                            text = "Secondary: ${exercise.secondaryMuscles}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LoadBox("REP RANGE", guidance.repRangeLabel, tierColor, Modifier.weight(1f))
                        LoadBox("LIGHT / WARM", guidance.lightLoadLabel, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        LoadBox("HEAVY / TOP", guidance.heavyLoadLabel, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = guidance.loadAdvice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (pr != null) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                        Text(
                            text = "YOUR BEST: ${weightUnit.format(pr.maxWeightKg)} × ${pr.repsAtMaxWeight}  •  Est. 1RM (${pr.formulaUsed.label}): ${weightUnit.format(pr.estimatedOneRepMaxKg)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Form Cues & Instructions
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
                }

                if (hasActiveWorkout) {
                    Button(
                        onClick = {
                            onAddExerciseToActiveWorkout(exercise.name, group)
                            inspectedExercise = null
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.FitnessCenter, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add to Active Workout")
                    }
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showCustomDialog) {
        var customName by remember { mutableStateOf("") }
        var customGroup by remember { mutableStateOf(MuscleGroup.CHEST) }
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("Add Custom Exercise") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Exercise name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        MuscleGroup.entries.forEach { g ->
                            FilterChip(
                                selected = customGroup == g,
                                onClick = { customGroup = g },
                                label = { Text(g.displayName) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = customName.isNotBlank(),
                    onClick = {
                        onAddCustomExercise(customName.trim(), customGroup)
                        showCustomDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LoadBox(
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
                style = MaterialTheme.typography.labelMedium,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
