package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    var input by remember { mutableStateOf(previous?.let { unit.formatInput(it).ifEmpty { "0" } }.orEmpty()) }
    var compound by remember { mutableStateOf(exercise.isCompound) }
    var preview by remember { mutableStateOf(false) }
    val entered = input.toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.0..9999.0 }
    val kg = if (previous != null && input == unit.formatInput(previous)) previous else entered?.let(unit::toKg)
    fun save(ramp: List<Pair<Double, Int>>) {
        add(TemplateDefaultsHelper.buildDefaultDraft(exercise.name,
            MuscleGroup.fromNameOrDefault(exercise.muscleGroup), compound, kg ?: return, ramp))
    }
    if (preview && kg != null) {
        WarmupPreview(kg, unit, exercise.usesBar(), true, { preview = false }, ::save)
        return
    }
    AlertDialog(onDismissRequest = close, title = { Text(exercise.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(input, { value ->
                    val normalized = value.replace(',', '.')
                    if (normalized.matches(Regex("[0-9]{0,4}([.][0-9]{0,3})?"))) input = normalized
                }, label = { Text("Current working weight (${unit.symbol})") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(compound, { compound = true }, { Text("Compound") })
                    FilterChip(!compound, { compound = false }, { Text("Isolation") })
                }
                Text("3 working sets × ${if (compound) 5 else 8} reps")
                Text("Enter 0 for bodyweight.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(enabled = kg != null, onClick = {
            if (kg == 0.0) save(emptyList()) else preview = true
        }) { Text(if (kg == 0.0) "Add exercise" else "Next") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } })
}

@Composable
internal fun WarmupPreview(
    weight: Double, unit: WeightUnit, barbell: Boolean, template: Boolean,
    close: () -> Unit, apply: (List<Pair<Double, Int>>) -> Unit
) {
    val prefs by LocalGym.current.equipment.collectAsState()
    key(weight, prefs, barbell) {
        val ramp by produceState<List<Pair<Double, Int>>?>(null) {
            value = withContext(Dispatchers.Default) { LiftingMath.warmups(weight, prefs, barbell) }
        }
        AlertDialog(onDismissRequest = close, title = { Text("Add warmup sets?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Working weight · ${unit.format(weight)}")
                    when {
                        weight <= 0 -> Text("Enter the first working set’s weight first.")
                        ramp == null -> LinearProgressIndicator()
                        ramp.isNullOrEmpty() -> Text("No lighter load available with your equipment.")
                        else -> ramp.orEmpty().forEachIndexed { index, (kg, reps) ->
                            Text("W${index + 1}    ${unit.format(kg)} × $reps")
                        }
                    }
                }
            },
            confirmButton = {
                if (!ramp.isNullOrEmpty()) TextButton(onClick = { apply(ramp.orEmpty()) }) { Text("Add warmups") }
            },
            dismissButton = {
                if (template) {
                    TextButton(onClick = close) { Text("Back") }
                    TextButton(onClick = { apply(emptyList()) }) { Text("Skip warmups") }
                } else TextButton(onClick = close) { Text("Cancel") }
            })
    }
}
