package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.util.LiftingMath
import com.antigravity.ironlog.util.TrainingTools
import com.antigravity.ironlog.viewmodel.GymActions

internal val LocalGym = staticCompositionLocalOf<GymActions> { error("Missing workout actions") }

@Composable
internal fun ExerciseTools(
    sets: List<ExerciseSetEntity>, others: List<String>, unit: WeightUnit, barbell: Boolean, compound: Boolean,
    swap: () -> Unit, up: (() -> Unit)?, down: (() -> Unit)?, note: () -> Unit,
    inspect: () -> Unit, remove: () -> Unit
) {
    val gym = LocalGym.current
    val first = sets.first()
    val group = first.supersetGroupId
    var link by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Exercise options") }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            @Composable fun action(label: String, click: () -> Unit) {
                DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; click() })
            }
            if (sets.any { !it.isCompleted && !it.isWarmup && it.weightKg>0 } && !LiftingMath.assisted(first.exerciseName)) action("Build warmup sets") { preview = true }
            if(barbell)action("Plate calculator"){loading=true}
            action("Exercise notes", note)
            action("Form & muscles", inspect)
            if (sets.any { !it.isCompleted }) action("Replace exercise", swap)
            if (others.isNotEmpty() || group != null) action("Link superset") { link = true }
            up?.let { action("Move up", it) }
            down?.let { action("Move down", it) }
            action("Remove exercise", remove)
        }
    }
    if(loading) PlateDialog(sets,unit){loading=false}
    if(preview) WarmupSheet(sets,unit,barbell,compound){preview=false}
    if (link) AlertDialog(onDismissRequest = { link = false }, title = { Text("Link superset") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            others.forEach { name -> TextButton(onClick = { gym.link(first, name); link = false }) { Text(name) } }
            if (group != null) TextButton(onClick = { gym.link(first, null); link = false }) { Text("Unlink group") }
        } }, confirmButton = { TextButton(onClick = { link = false }) { Text("Done") } })
}

@Composable
internal fun SetTools(set: ExerciseSetEntity, unit: WeightUnit, dialog: MutableState<Boolean>, canBackoff: Boolean, rest: () -> Unit, delete: () -> Unit, seconds:Int, editRest:()->Unit) {
    val gym = LocalGym.current
    var open by dialog
    if (open) {
        val equipment by gym.equipment.collectAsState()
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
                Row(verticalAlignment=Alignment.CenterVertically) {
                    TextButton(editRest) { Text("Edit rest · "+restClock(seconds)) }
                    TextButton({ open=false; rest() }) { Text("Start timer") }
                }
                if (set.isCompleted && set.prMask != 0) Text(com.antigravity.ironlog.util.StrengthAnalytics.badges(set.prMask, set.reps).joinToString(" · "))
                Row {
                    TextButton({ open=false; delete() }) { Text("Delete set") }
                }
                Row {
                    FilterChip(!rir, { rir = false }, { Text("RPE") })
                    FilterChip(rir, { rir = true }, { Text("RIR") })
                    TextButton(onClick = { gym.rate(set, null) }) { Text("Clear") }
                }
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    for (n in 0..10) {
                        val value = if (rir) 10 - n / 2.0 else 5 + n / 2.0
                        FilterChip(set.rpe == value, { gym.rate(set, value) }, { Text(if(rir && value==5.0)"5+" else (if (rir) 10 - value else value).toString()) })
                    }
                }
                LiftingMath.tagNames.indices.chunked(2).forEach { indices ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        indices.forEach { index ->
                            val bit = 1 shl index
                            FilterChip(set.tags and bit != 0 && !(bit == 4 && set.tags and LiftingMath.DROP != 0), { gym.tag(set, bit) }, { Text(LiftingMath.tagNames[index]) })
                        }
                    }
                }
                if (canBackoff && max > 0) {
                    Text("Estimated max · ${unit.format(max)}", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        for (d in listOf(10,12,15,20,25)) FilterChip(!target && drop == d, { target = false; drop = d }, { Text("−$d%") })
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

@Composable private fun PlateDialog(rows:List<ExerciseSetEntity>,unit:WeightUnit,close:()->Unit){
    val prefs by LocalGym.current.equipment.collectAsState()
    val last=rows.filter { it.isCompleted }.maxByOrNull { it.completedAtEpochMs ?: it.setNumber.toLong() }
    val next=rows.firstOrNull { !it.isCompleted }
    val original=next?.weightKg ?: last?.weightKg ?: 0.0
    var target by remember(original){mutableStateOf(unit.formatInput(original))}
    val kg=(if(target==unit.formatInput(original))original else target.toDoubleOrNull()?.let(unit::toKg))?.takeIf { it in .001..3000.0 }
    fun label(v:Double)=java.math.BigDecimal.valueOf(unit.fromKg(v)).setScale(4,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    val assumed=remember(last,prefs){last?.let { LiftingMath.load(it.weightKg,prefs).takeIf { l->kotlin.math.abs(l.total-it.weightKg)<.005 }?.side }}
    var current by remember(assumed){mutableStateOf(assumed.orEmpty())}
    val change by rememberResult<LiftingMath.Change?>(null,current,kg,prefs){kg?.let { LiftingMath.change(current,it,prefs) }}
    AlertDialog(onDismissRequest=close,title={Text("Plates per side · ${unit.symbol}")},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            Text("Bar + collars: "+label(prefs.barKg))
            Text("Assumed inside → out: "+(current.joinToString(" + "){label(it)}.ifEmpty { "empty bar" }))
            Text("Current: "+label(prefs.barKg+current.sum()*2))
            Row(Modifier.horizontalScroll(rememberScrollState())){
                TextButton({current=current.dropLast(1)},enabled=current.isNotEmpty()){Text("Remove outer")}
                prefs.plates.split(",").forEach { raw->
                    val p=raw.substringBefore(":").toDouble()
                    TextButton({current=current+p},enabled=current.count { it==p }<raw.substringAfter(":").toInt()/2){Text("+"+label(p))}
                }
            }
            OutlinedTextField(target,{target=it},label={Text("Next total")},singleLine=true)
            val plan=change
            if(plan==null)Text("No exact load · check inventory or target")
            else {
                if(plan.remove.isNotEmpty())Text("Remove "+plan.remove.joinToString(" → "){label(it)})
                if(plan.add.isNotEmpty())Text("Add "+plan.add.joinToString(" → "){label(it)})
                Text("Final: "+plan.side.joinToString(" + "){label(it)}.ifEmpty { "empty bar" })
            }
        }
    },confirmButton={TextButton(close){Text("Done")}})
}

@Composable private fun WarmupSheet(sets:List<ExerciseSetEntity>,unit:WeightUnit,bar:Boolean,compound:Boolean,close:()->Unit){
    val gym=LocalGym.current
    val prefs by gym.equipment.collectAsState()
    val before=remember(sets){sets.sortedBy { it.setNumber }}
    val work=before.firstOrNull { !it.isWarmup && !it.isCompleted } ?: return
    val (saved,save)=viewPreference("warm."+work.exerciseName)
    var spec by remember(work.id){mutableStateOf(saved.ifBlank {
        if(compound)TrainingTools.preference(work.exerciseName,gym.history.value,gym.active.value) else TrainingTools.presets.getValue("Minimal")
    })}
    val plan by rememberResult<List<Pair<Double,Int>>>(emptyList(),spec,before,prefs,bar){TrainingTools.warmup(spec,work.weightKg,prefs,bar,before)}
    val valid=before.dropWhile { it.id!=work.id }.none { it.isCompleted }
    AlertDialog(onDismissRequest=close,title={Text("Warm up to "+unit.format(work.weightKg))},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            Row(Modifier.horizontalScroll(rememberScrollState())){
                TrainingTools.presets.forEach { (label,value)->TextButton({spec=value}){Text(label)} }
            }
            OutlinedTextField(spec,{spec=it},label={Text("Custom · % × reps (43x5,75x2)")})
            plan.forEach { (kg,reps)->Text(unit.format(kg)+" × "+reps) }
            if(plan.isEmpty() || !valid)Text("No suitable insertions")
            TextButton({save(spec)},enabled=plan.isNotEmpty()){Text(if(saved==spec)"Saved for this exercise" else "Save for this exercise")}
            if(before.any(TrainingTools::generated))TextButton({gym.warmup(before,emptyList());close()},enabled=valid){Text("Remove generated warmups")}
        }
    },confirmButton={TextButton({gym.warmup(before,plan);close()},enabled=plan.isNotEmpty()&&valid){Text("Apply")}},
        dismissButton={TextButton(close){Text("Cancel")}})
}

internal fun restClock(seconds:Int) = "${seconds/60}:" + (seconds%60).toString().padStart(2,'0')

@Composable internal fun SetRestDialog(number:Int, current:Int, inherited:Int, close:()->Unit, save:(Int)->Unit) {
    var raw by remember { mutableStateOf(current.toString()) }
    val seconds = raw.toIntOrNull()
    AlertDialog(onDismissRequest=close, title={ Text("Rest after set $number") }, text={
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                TextButton({ raw=((seconds ?: current)-15).coerceIn(5,600).toString() }) { Text("−15s") }
                Text(seconds?.takeIf{it in 5..600}?.let(::restClock) ?: "—",style=MaterialTheme.typography.headlineSmall)
                TextButton({ raw=((seconds ?: current)+15).coerceIn(5,600).toString() }) { Text("+15s") }
            }
            OutlinedTextField(raw, { raw=it.filter(Char::isDigit).take(3) }, singleLine=true,
                label={ Text("Seconds · 5–600") }, isError=seconds !in 5..600,
                keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Number))
            TextButton({ save(0); close() }) { Text("Use default · "+restClock(inherited)) }
        }
    },confirmButton={ Button({ seconds?.let(save); close() }, enabled=seconds in 5..600) { Text("Save") } },
        dismissButton={ TextButton(close) { Text("Cancel") } })
}
