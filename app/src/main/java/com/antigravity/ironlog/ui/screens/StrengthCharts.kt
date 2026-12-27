package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.ui.components.CyberCard
import com.antigravity.ironlog.util.StrengthAnalytics
import kotlinx.coroutines.*

@Composable
internal fun StrengthCharts(workouts: List<WorkoutWithSets>, standard: List<WorkoutWithSets>, measurements: List<BodyMeasurementEntity>,
    weightLogs: List<com.antigravity.ironlog.data.local.WeightLogEntity>, unit: WeightUnit) {
    val equipment by LocalGym.current.equipment.collectAsState()
    val prefs = equipment
    val estimates by produceState<Map<String, Double>>(emptyMap(), standard, prefs.formula) {
        value = withContext(Dispatchers.Default) { StrengthAnalytics.currentMaxes(standard, prefs.formula) }
    }
    var expanded by remember { mutableStateOf(false) }
    CyberCard {
        Text("Current estimated 1RM", style = MaterialTheme.typography.titleMedium)
        Text("Best set from each lift’s latest session", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((lift, label) in listOf("bench press" to "Bench", "deadlift" to "Deadlift", "squat" to "Squat")) {
                Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(Modifier.padding(8.dp)) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                        Text(estimates[lift]?.let(unit::format) ?: "—", color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
        if (workouts.any { it.workout.sourceTemplateId != null }) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Hide rotation trends" else "Show rotation trends")
            }
        }
    }
    if (!expanded) return
    Spacer(Modifier.height(12.dp))
    var selected by remember { mutableStateOf<String?>(null) }
    var muscle by remember { mutableStateOf<String?>(null) }
    val lift = selected
    val points by produceState<List<StrengthAnalytics.Point>>(emptyList(), workouts, measurements, weightLogs, prefs, lift) {
        value = withContext(Dispatchers.Default) { StrengthAnalytics.trends(workouts, measurements, prefs, true, lift, 0, weightLogs = weightLogs) }
    }
    val names = remember(workouts) { workouts.flatMap { it.completedSets }.map { it.exerciseName }.distinct().sorted() }
    val visible = points.takeLast(12)
    var offset by remember(selected, points) { mutableIntStateOf(0) }
    val point = visible.getOrNull(visible.lastIndex - offset)
    CyberCard {
        Text("Rotation trends", style = MaterialTheme.typography.titleMedium)
        Text("Every ${prefs.cycleLength} completed template days", style = MaterialTheme.typography.bodySmall)
        var choose by remember { mutableStateOf(false) }
        TextButton(onClick = { choose = true }) { Text((lift ?: "Squat + bench + deadlift") + " ▾") }
        if (choose) AlertDialog(onDismissRequest = { choose = false }, title = { Text("Compare lift") },
            text = { androidx.compose.foundation.lazy.LazyColumn {
                item { TextButton(onClick = { selected = null; choose = false }) { Text("Squat + bench + deadlift") } }
                items(names.size) { i -> TextButton(onClick = { selected = names[i]; choose = false }) { Text(names[i]) } }
            } }, confirmButton = { TextButton(onClick = { choose = false }) { Text("Done") } })
        if (point == null) {
            Text("No rotation sessions yet.")
            return@CyberCard
        }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            visible.asReversed().forEachIndexed { index, p ->
                FilterChip(offset == index, { offset = index }, { Text(p.label) })
            }
        }
        Trend("Tonnage", visible.map { it.tonnage }, offset, unit::format)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            FilterChip(muscle == null, { muscle = null }, { Text("All muscles") })
            visible.flatMap { it.hard.keys }.distinct().forEach { group ->
                FilterChip(muscle == group, { muscle = group }, { Text(group.lowercase()) })
            }
        }
        Trend("Hard sets", visible.map { (if (muscle == null) it.hard.values.sum() else it.hard[muscle] ?: 0).toDouble() }, offset) { it.toInt().toString() }
        Text("RPE 7+ and unrated working sets", style = MaterialTheme.typography.bodySmall)
        Trend("Estimated max", visible.map { it.max }, offset, unit::format)
        Trend("DOTS", visible.map { it.dots }, offset) { "%.1f".format(it) }
        Trend("IPF GL", visible.map { it.gl }, offset) { "%.1f".format(it) }
        Text(when {
            point.max == null -> "Choose a single lift if this period has no full three-lift total."
            point.gl == null -> "Relative strength requires a weigh-in at or before each lift."
            else -> "Training estimates · prior weigh-ins · " + (if (prefs.female) "female" else "male") +
                (if (prefs.equipped) " equipped" else " classic") + if (lift != null) " · single-lift proxy" else ""
        }, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Trend(label: String, data: List<Double?>, offset: Int, format: (Double) -> String) {
    val color = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.tertiary
    val index = data.lastIndex - offset
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text(data.getOrNull(index)?.let(format) ?: "—", color = color)
    }
    val max = data.filterNotNull().maxOrNull()?.coerceAtLeast(1.0) ?: return
    Canvas(Modifier.fillMaxWidth().height(54.dp).padding(6.dp)) {
        var previous: Offset? = null
        data.forEachIndexed { i, number ->
            val p = number?.let { Offset(size.width * i / data.lastIndex.coerceAtLeast(1), size.height * (1f - (it/max).toFloat())) }
            if (p != null) {
                previous?.let { drawLine(color, it, p, 2.dp.toPx(), StrokeCap.Round) }
                drawCircle(if (i == index) accent else color, (if (i == index) 5.dp else 3.dp).toPx(), p)
            }
            previous = p
        }
    }
}
