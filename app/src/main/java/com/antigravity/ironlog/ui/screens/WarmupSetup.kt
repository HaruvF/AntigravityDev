package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.model.*
import com.antigravity.ironlog.util.LiftingMath
import com.antigravity.ironlog.util.TemplateDefaultsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun ExerciseCatalogEntity.usesBar() =
    equipment.equals("barbell", true) || (isCustom && TemplateDefaultsHelper.isHeavyCompoundMovement(name))

@Composable
internal fun TemplateSetup(
    exercise: ExerciseCatalogEntity, previous: Double?, unit: WeightUnit,
    close: () -> Unit, add: (TemplateExerciseDraft) -> Unit
) {
    if (exercise.isCompound) {
        WarmupPreview(previous ?: 0.0, unit, exercise.usesBar(), true, close) { plan ->
            add(TemplateExerciseDraft(exercise.name, MuscleGroup.fromNameOrDefault(exercise.muscleGroup),
                plan.size, plan.first { !it.isWarmup }.reps, plan.first { !it.isWarmup }.weightKg, plan))
        }
        return
    }
    var input by remember { mutableStateOf(previous?.let { unit.formatInput(it).ifBlank { "0" } }.orEmpty()) }
    val kg = input.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..9999.0 }?.let(unit::toKg)
    AlertDialog(onDismissRequest = close, title = { Text(exercise.name) }, text = {
        Column {
            OutlinedTextField(input, { input = it }, singleLine = true,
                label = { Text("Working weight (${unit.symbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Text("3 × 8 reps · Enter 0 for bodyweight")
        }
    }, confirmButton = { TextButton(enabled = kg != null, onClick = {
        add(TemplateDefaultsHelper.buildDefaultDraft(exercise.name,
            MuscleGroup.fromNameOrDefault(exercise.muscleGroup), false, kg ?: return@TextButton))
    }) { Text("Add exercise") } }, dismissButton = { TextButton(onClick = close) { Text("Cancel") } })
}

@Composable
internal fun WarmupPreview(
    weight: Double, unit: WeightUnit, barbell: Boolean, template: Boolean,
    close: () -> Unit, apply: (List<TemplateSetPlan>) -> Unit
) {
    var repInput by remember { mutableStateOf("5") }
    val reps = repInput.toIntOrNull()?.takeIf { it in 1..999 }
    val prefs by LocalGym.current.equipment.collectAsState()
    val initial = unit.formatInput(weight).ifBlank { if (template) "0" else "" }
    var input by remember { mutableStateOf(initial) }
    var build by remember { mutableStateOf(!template) }
    var backoffs by remember { mutableStateOf(false) }
    var drop by remember { mutableIntStateOf(15) }
    val top = input.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..9999.0 }
        ?.let { if (input == initial) weight else unit.toKg(it) }
    AlertDialog(onDismissRequest = close, title = { Text(if (template) "Plan working sets" else "Build warmup sets") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(input, { input = it }, singleLine = true,
                    label = { Text("Top set weight (${unit.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(repInput, { if (it.length <= 3 && it.all(Char::isDigit)) repInput = it },
                    singleLine = true, label = { Text("Top set reps") }, isError = reps == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                if (template) Text("Enter 0 for bodyweight.", style = MaterialTheme.typography.bodySmall)
                if (template) Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(build, { build = it })
                    Text("Build warmup sets")
                }
                if (build) Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(backoffs, { backoffs = it })
                    Text("Add two backoff sets")
                }
                if (build && backoffs) Row(Modifier.horizontalScroll(rememberScrollState())) {
                    for (percent in listOf(10, 12, 15, 20, 25)) {
                        FilterChip(drop == percent, { drop = percent }, { Text("−$percent%") }, Modifier.padding(end = 4.dp))
                    }
                }
                if (!template) Text("Replaces the planned sets for this exercise.", style = MaterialTheme.typography.bodySmall)
                if (top != null && reps != null) key(top, reps, prefs, build, backoffs, drop) {
                    val plan by produceState<List<TemplateSetPlan>?>(null) {
                        value = withContext(Dispatchers.Default) {
                            if (build) LiftingMath.rampPlan(top, reps, prefs, barbell, backoffs, drop)
                            else List(3) { TemplateSetPlan(reps, top) }
                        }
                    }
                    if (plan == null) LinearProgressIndicator()
                    else if (plan.isNullOrEmpty()) Text("Choose a heavier top weight or turn off backoffs.")
                    else plan.orEmpty().forEach { p ->
                        val label = when (p.tags) { 1 -> "Warmup"; 2 -> "Top"; 4 -> "Backoff"; else -> "Work" }
                        Text("$label    ${unit.format(p.weightKg)} × ${p.reps}")
                    }
                    Button(enabled = !plan.isNullOrEmpty(), onClick = { apply(plan.orEmpty()) }) {
                        Text(if (template) "Add exercise" else "Build sets")
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = close) { Text("Cancel") } })
}
