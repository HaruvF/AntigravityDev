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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.antigravity.ironlog.ui.components.CyberButtonShape
import com.antigravity.ironlog.ui.components.CyberCard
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

    val performedKeys = remember(personalRecords) {
        com.antigravity.ironlog.util.ExerciseSearchEngine.buildPerformedKeys(personalRecords)
    }

    val filtered = rememberCatalogResults(catalog, performedKeys, searchQuery, selectedGroup)

    val listState = rememberLazyListState()
    LaunchedEffect(searchQuery, selectedGroup) {
        listState.scrollToItem(0)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Search ${catalog.size} lifts...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = CyberButtonShape,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = { showCustomDialog = true },
                    shape = CyberButtonShape,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add custom exercise", modifier = Modifier.size(22.dp))
                }
            }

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

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            items(filtered.take(120), key = { it.id }) { exercise ->
            val group = MuscleGroup.fromNameOrDefault(exercise.muscleGroup)
            val accent = com.antigravity.ironlog.ui.theme.liftAccent(Color(group.accentHex))
            val pr = remember(exercise.name, personalRecords) {
                com.antigravity.ironlog.util.StatsCalculator.findPersonalRecordFor(exercise.name, personalRecords)
            }
            val isPerformed = pr != null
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = exercise.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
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
                            val cleanEquip = exercise.equipment.takeUnless { it.contains("import", ignoreCase = true) || it.isBlank() }
                            Text(
                                text = if (cleanEquip != null) "${guidance.repRangeLabel} • $cleanEquip" else guidance.repRangeLabel,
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
    }

    // Exercise Intel Modal Sheet (with Da Vinci Muscle Activation Map + Cues)
    inspectedExercise?.let { exercise ->
        val group = MuscleGroup.fromNameOrDefault(exercise.muscleGroup)
        val pr = com.antigravity.ironlog.util.StatsCalculator.findPersonalRecordFor(exercise.name, personalRecords)
        com.antigravity.ironlog.ui.components.ExerciseDetailBottomSheet(
            exercise = exercise,
            userBodyWeightKg = userBodyWeightKg,
            userPr = pr,
            weightUnit = weightUnit,
            showAddToWorkoutButton = hasActiveWorkout,
            onAddToWorkout = { onAddExerciseToActiveWorkout(exercise.name, group) },
            onDismiss = { inspectedExercise = null }
        )
    }

    if (showCustomDialog) {
        val (aliases,writeAliases)=viewPreference("aliases","{}")
        var alias by remember { mutableStateOf("") }
        var customName by remember { mutableStateOf("") }
        var customGroup by remember { mutableStateOf(MuscleGroup.CHEST) }
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("Add Custom Exercise") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(alias,{alias=it},label={Text("Search aliases (optional)")},singleLine=true)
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
                        if(alias.isNotBlank()) writeAliases(org.json.JSONObject(aliases).put(customName.trim(),alias.trim()).toString())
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
