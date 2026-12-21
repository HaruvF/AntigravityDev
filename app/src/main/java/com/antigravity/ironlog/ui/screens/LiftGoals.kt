package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.ui.components.CyberCard
import com.antigravity.ironlog.util.StatsCalculator
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private data class LiftGoal(val name: String, val kg: Double)

@Composable
internal fun LiftGoals(
    pinned: List<String>, best: Map<String, ExerciseSetEntity>,
    catalog: List<ExerciseCatalogEntity>, unit: WeightUnit
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("lift_goals", 0) }
    val defaults = remember(pinned) {
        (pinned + listOf("Bench Press", "Squat", "Deadlift")).distinctBy(StatsCalculator::profileKey).take(3)
    }
    var months by remember { mutableIntStateOf(prefs.getInt("months", 1)) }
    var revision by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    val goals = remember(months, revision, defaults) {
        defaults.mapIndexed { i, name ->
            LiftGoal(prefs.getString("$months.name.$i", null) ?: name,
                prefs.getString("$months.kg.$i", null)?.toDoubleOrNull() ?: 0.0)
        }
    }
    val date = remember(months, revision) { prefs.getString("$months.due", null)?.let(LocalDate::parse) }
    val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    CyberCard(onClick = { editing = true }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("LIFT GOALS", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { editing = true }) { Text(if (date == null) "Set goals" else "Edit") }
        }
        if (date == null) {
            Text("Set weight targets for the next month or year.", style = MaterialTheme.typography.bodyMedium)
        } else {
            Text((if (months == 1) "Monthly" else "Yearly") + " • Due " + date.format(format),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            goals.filter { it.kg > 0 }.forEach { goal ->
                val current = best[StatsCalculator.profileKey(goal.name)]?.weightKg ?: 0.0
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(goal.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text((if (current >= goal.kg) "✓ " else "") + unit.format(current) + " / " + unit.format(goal.kg),
                        style = MaterialTheme.typography.labelMedium)
                }
                LinearProgressIndicator(progress = { (current / goal.kg).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            }
        }
    }
    if (!editing) return
    var period by remember { mutableIntStateOf(months) }
    val namesByPeriod = remember { mutableMapOf<Int, androidx.compose.runtime.snapshots.SnapshotStateList<String>>() }
    val valuesByPeriod = remember { mutableMapOf<Int, androidx.compose.runtime.snapshots.SnapshotStateList<String>>() }
    val names = namesByPeriod.getOrPut(period) {
        defaults.mapIndexed { i, name -> prefs.getString("$period.name.$i", null) ?: name }.toMutableStateList()
    }
    val values = valuesByPeriod.getOrPut(period) {
        List(3) { i -> prefs.getString("$period.kg.$i", null)?.toDoubleOrNull()?.let(unit::formatInput).orEmpty() }
            .toMutableStateList()
    }
    var replacing by remember(period) { mutableStateOf<Int?>(null) }
    val due = remember(period) {
        prefs.getString("$period.due", null)?.let(LocalDate::parse)?.takeIf { it.isAfter(LocalDate.now()) }
            ?: LocalDate.now().plusMonths(period.toLong())
    }
    val targets = values.mapIndexed { i, input ->
        val saved = prefs.getString("$period.kg.$i", null)?.toDoubleOrNull()
        if (input.isBlank()) 0.0 else if (saved != null && input == unit.formatInput(saved)) saved
        else input.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it <= 9999 }?.let(unit::toKg)
    }
    AlertDialog(
        onDismissRequest = { editing = false },
        title = { Text("Lift goals") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(period == 1, { period = 1 }, { Text("1 month") })
                    FilterChip(period == 12, { period = 12 }, { Text("1 year") })
                }
                Text("Due " + due.format(format) + " • Tap a lift to change it. Leave a target blank to clear it.",
                    style = MaterialTheme.typography.bodySmall)
                names.forEachIndexed { i, name ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f).clickable { replacing = i }.padding(vertical = 8.dp)) {
                            Text(name, color = MaterialTheme.colorScheme.primary)
                            best[StatsCalculator.profileKey(name)]?.let {
                                Text("Best " + unit.format(it.weightKg), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        OutlinedTextField(values[i], { values[i] = it }, Modifier.width(110.dp),
                            label = { Text("Goal (" + unit.symbol + ")") }, isError = targets[i] == null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = targets.none { it == null }, onClick = {
                val editor = prefs.edit().putInt("months", period)
                editor.putString("$period.due", if (targets.any { it != 0.0 }) due.toString() else null)
                names.forEachIndexed { i, name ->
                    editor.putString("$period.name.$i", name).putString("$period.kg.$i", targets[i].toString())
                }
                editor.apply()
                months = period
                revision++
                editing = false
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } }
    )
    replacing?.let { i ->
        ReplaceLiftDialog(names[i], names, best, catalog, { replacing = null }) {
            names[i] = it
            values[i] = ""
            replacing = null
        }
    }
}
