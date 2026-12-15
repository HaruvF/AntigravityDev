package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.util.LiftingMath
import com.antigravity.ironlog.viewmodel.GymActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val LocalGym = staticCompositionLocalOf<GymActions> { error("Missing workout actions") }

@Composable
private fun Pill(label: String, click: () -> Unit) {
    Surface(onClick = click, shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 7.dp), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun ExerciseTools(
    sets: List<ExerciseSetEntity>, others: List<String>, unit: WeightUnit, barbell: Boolean,
    swap: () -> Unit, up: (() -> Unit)?, down: (() -> Unit)?, note: () -> Unit,
    inspect: () -> Unit, remove: () -> Unit
) {
    val gym = LocalGym.current
    val first = sets.first()
    val group = first.supersetGroupId
    var link by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Exercise options") }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            @Composable fun action(label: String, click: () -> Unit) {
                DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; click() })
            }
            if (sets.none { it.isWarmup || it.isCompleted }) action("Generate warmup") { preview = true }
            action("Exercise notes", note)
            action("Form & muscles", inspect)
            if (sets.none { it.isCompleted }) action("Swap for today only", swap)
            if (others.isNotEmpty() || group != null) action("Link superset") { link = true }
            up?.let { action("Move up", it) }
            down?.let { action("Move down", it) }
            action("Remove exercise", remove)
        }
    }
    if (preview) WarmupPreview(first.weightKg, unit, barbell, false, { preview = false }) {
        gym.warmup(first, it)
        preview = false
    }
    if (link) AlertDialog(onDismissRequest = { link = false }, title = { Text("Link superset") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            others.forEach { name -> TextButton(onClick = { gym.link(first, name); link = false }) { Text(name) } }
            if (group != null) TextButton(onClick = { gym.link(first, null); link = false }) { Text("Unlink group") }
        } }, confirmButton = { TextButton(onClick = { link = false }) { Text("Done") } })
}

@Composable
internal fun SetTools(set: ExerciseSetEntity, unit: WeightUnit) {
    val gym = LocalGym.current
    val equipment by gym.equipment.collectAsState()
    val ghosts by gym.ghosts.collectAsState()
    val ghost = ghosts[set.id]
    var open by remember { mutableStateOf(false) }
    var plates by remember { mutableStateOf(false) }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        val tags = LiftingMath.tagNames.filterIndexed { index, _ -> set.tags and (1 shl index) != 0 }
        val effort = set.rpe?.let { "RPE $it" } ?: if (tags.isEmpty()) "RPE · Tags" else ""
        Pill((tags + effort).filter { it.isNotBlank() }.joinToString(" · ")) { open = true }
        if (!set.isCompleted) {
            IconButton(onClick = { plates = true }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.FitnessCenter, "Load plates", Modifier.size(18.dp))
            }
            if (ghost != null) {
                TextButton(onClick = { gym.accept(set, ghost) }) {
                    Text("Use last · ${unit.format(ghost.weightKg)} × ${ghost.reps}" + (ghost.rpe?.let { " @ $it" } ?: ""))
                }
            }
        }
        if (set.isCompleted && !set.isWarmup) TextButton(onClick = { open = true }) { Text("Backoff") }
    }
    if (set.isCompleted && set.prMask != 0) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            com.antigravity.ironlog.util.StrengthAnalytics.badges(set.prMask, set.reps).forEach { badge ->
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Text(badge, Modifier.padding(6.dp), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
    if (plates) PlateDialog(set, unit, equipment) { plates = false }
    if (open) {
        var rir by remember { mutableStateOf(false) }
        var drop by remember { mutableIntStateOf(10) }
        var target by remember { mutableStateOf(false) }
        var reps by remember { mutableIntStateOf(5) }
        var rpe by remember { mutableDoubleStateOf(7.5) }
        var count by remember { mutableIntStateOf(3) }
        val max = LiftingMath.estimate(set, equipment.formula)
        val raw = if (target) max * LiftingMath.fraction(reps, rpe) else set.weightKg * (100 - drop) / 100
        val kg = kotlin.math.round(raw / equipment.incrementKg) * equipment.incrementKg
        AlertDialog(onDismissRequest = { open = false }, title = { Text("Set ${set.setNumber} · effort") },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row {
                    FilterChip(!rir, { rir = false }, { Text("RPE") })
                    FilterChip(rir, { rir = true }, { Text("RIR") })
                    TextButton(onClick = { gym.rate(set, null) }) { Text("Clear") }
                }
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    for (n in 0..8) {
                        val value = if (rir) 10 - n / 2.0 else 6 + n / 2.0
                        FilterChip(set.rpe == value, { gym.rate(set, value) }, { Text((if (rir) 10 - value else value).toString()) })
                    }
                }
                LiftingMath.tagNames.indices.chunked(2).forEach { indices ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        indices.forEach { index ->
                            val bit = 1 shl index
                            FilterChip(set.tags and bit != 0, { gym.tag(set, bit) }, { Text(LiftingMath.tagNames[index]) })
                        }
                    }
                }
                if (!set.isWarmup && max > 0) {
                    Text("Estimated max · ${unit.format(max)}", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        for (d in listOf(10,12,15)) FilterChip(!target && drop == d, { target = false; drop = d }, { Text("−$d%") })
                        FilterChip(target, { target = true }, { Text("Target RPE") })
                    }
                    if (target) {
                        Text("$count × $reps @ RPE $rpe")
                        Slider(count.toFloat(), { count = it.toInt() }, valueRange = 1f..10f, steps = 8)
                        Slider(reps.toFloat(), { reps = it.toInt() }, valueRange = 1f..12f, steps = 10)
                        Slider(rpe.toFloat(), { rpe = it.toDouble() }, valueRange = 6f..10f, steps = 7)
                    }
                    Button(onClick = { gym.backoff(set, kg, reps.takeIf { target }, count.takeIf { target }); open = false }) {
                        Text("Fill backoffs · ${unit.format(kg)}")
                    }
                }
            } }, confirmButton = { TextButton(onClick = { open = false }) { Text("Done") } })
    }
}

@Composable
private fun PlateDialog(set: ExerciseSetEntity, unit: WeightUnit, equipment: Equipment, close: () -> Unit) {
    val gym = LocalGym.current
    val result by produceState<LiftingMath.Load?>(null, set.weightKg, equipment) {
        value = withContext(Dispatchers.Default) { LiftingMath.load(set.weightKg, equipment) }
    }
    val load = result ?: return
    AlertDialog(onDismissRequest = close, title = { Text("Plates per side") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Target ${unit.format(set.weightKg)} · bar ${unit.format(equipment.barKg)}")
            Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.CenterStart) {
                Box(Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.outline))
                Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    load.side.forEachIndexed { index, kg ->
                        Box(Modifier.width(20.dp).height((32 + 64 * kg / load.side.first()).dp)
                            .background(if (index % 2 == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary, RoundedCornerShape(5.dp)))
                    }
                }
            }
            Text(load.side.groupingBy { it }.eachCount().entries.joinToString(" · ") { "${it.value} × ${unit.format(it.key)}" }.ifEmpty { "Empty bar" })
            Text("Nearest load · ${unit.format(load.total)}")
        } }, confirmButton = { TextButton(onClick = { gym.setLoad(set, load.total); close() }) { Text("Use load") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } })
}
