package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.util.*
import com.antigravity.ironlog.data.local.*
import java.time.*

@Composable internal fun rotationState():Pair<Rotation,(Rotation)->Unit>{
    val (raw,write)=viewPreference("rotation")
    return remember(raw){Rotation.decode(raw)} to { write(it.encode()) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun RotationEditor(rotation:Rotation,save:(Rotation)->Unit,today:LocalDate,
    templates:List<WorkoutTemplateWithExercises>,manual:List<ScheduledWorkoutEntity>,
    history:List<WorkoutWithSets>,start:(WorkoutTemplateWithExercises)->Unit,block:com.antigravity.ironlog.blocks.Block?,close:()->Unit){
    val last=rotation.rules.lastOrNull()?.takeIf { it.days.isNotEmpty() } ?: rotation.rule(today)?.takeIf { it.days.isNotEmpty() }
    val names=remember(templates){templates.associateBy { it.template.id }}
    fun name(id:Long?)=when(id){null->"—";0L->"Rest";else->names[id]?.template?.title ?: "Removed template"}
    var conflict by remember{mutableStateOf(false)}
    val y=today.minusDays(1)
    val missed=rotation.at(y)?.let { names[it] }?.takeIf { last!=null && !last.paused && rotation.rule(y)==last &&
        manual.none { it.dateIso==y.toString() } && history.none { w->
            w.workout.sourceTemplateId==it.template.id && Instant.ofEpochMilli(w.workout.startedAtEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()>=y
        } }
    var from by remember { mutableStateOf(maxOf(today,last?.from ?: today)) }
    var days by remember { mutableStateOf(last?.days.orEmpty()) }
    var pos by remember { mutableIntStateOf(last?.index(from) ?: 0) }
    var loop by remember { mutableStateOf(last?.repeat ?: true) }
    var dates by remember { mutableStateOf(false) }
    var pick by remember { mutableStateOf(false) }
    var rememberChoice by remember { mutableStateOf(rotation.preference.isNotEmpty()) }
    fun commit(r:Rotation){
        if(block?.plan?.slots?.any{val d=LocalDate.parse(it.date);d>=today && r.at(d)!=null && r.at(d)!=rotation.at(d)}==true){
            conflict=true
            return
        }
        save(r);close()
    }
    if(dates){
        val state=rememberDatePickerState(initialSelectedDateMillis=from.toEpochDay()*86400000)
        DatePickerDialog({dates=false},confirmButton={TextButton({
            state.selectedDateMillis?.let { from=LocalDate.ofEpochDay(it/86400000) };dates=false
        },enabled=(state.selectedDateMillis ?: 0)>=today.toEpochDay()*86400000){Text("Apply")}}){DatePicker(state)}
    }
    ModalBottomSheet(onDismissRequest=close){
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            if(conflict)Text("Block overlap · choose a start after "+block?.plan?.slots?.last()?.date,color=MaterialTheme.colorScheme.error)
            Text("Workout rotation",style=MaterialTheme.typography.titleLarge)
            if(missed!=null && y !in (last?.holds ?: emptySet())){
                Text("Yesterday · ${missed.template.title} missed")
                Row(verticalAlignment=Alignment.CenterVertically){ Checkbox(rememberChoice,{rememberChoice=it});Text("Remember preferred action") }
                listOf("Keep schedule","Skip","Shift forward","Train today").sortedByDescending { it==rotation.preference }.forEach { action ->
                    TextButton({
                        val r=rotation.copy(preference=if(rememberChoice) action else "")
                        commit(when(action){
                            "Shift forward"->r.shift(y)
                            "Skip"->r.copy(skip=r.skip+y)
                            else->r
                        })
                        if(action=="Train today") start(missed)
                    }){Text(action)}
                }
            }
            if(last!=null && !last.paused && last.days.any { it!=0L && it !in names }) Text("A template was removed. Replace or remove that day.")
            if(last!=null){
                Row {
                    TextButton({commit(rotation.change(Cycle(from,last.days,last.index(from) ?: 0,last.repeat,!last.paused)))}){Text(if(last.paused)"Resume" else "Pause")}
                    TextButton({commit(rotation.change(Cycle(from,last.days,0,last.repeat)))}){Text("Restart")}
                    TextButton({commit(rotation.change(Cycle(from,emptyList())))}){Text("Stop from date")}
                }
            }
            TextButton({dates=true}){Text("From $from · select starting day below")}
            days.forEachIndexed { i,id->
                Row(verticalAlignment=Alignment.CenterVertically){
                    RadioButton(i==pos,{pos=i})
                    Text("${i+1}. ${name(id)}",Modifier.weight(1f))
                    fun move(j:Int){days=days.toMutableList().apply{add(j,removeAt(i))}}
                    IconButton({move(i-1)},enabled=i>0){Text("↑")}
                    IconButton({move(i+1)},enabled=i<days.lastIndex){Text("↓")}
                    IconButton({days=days.filterIndexed { k,_->k!=i };pos=pos.coerceAtMost(days.lastIndex.coerceAtLeast(0))}){Text("×")}
                }
            }
            Row { TextButton({pick=!pick}){Text("+ Template")};TextButton({days=days+0L}){Text("+ Rest")} }
            if(pick && templates.isEmpty())Text("Save a routine from Workout Library first.")
            if(pick) templates.forEach { t-> TextButton({days=days+t.template.id;pick=false}){Text(t.template.title)} }
            Row(verticalAlignment=Alignment.CenterVertically){Switch(loop,{loop=it});Text("  Repeat continuously")}
            if(days.isNotEmpty()){
                val draft=Cycle(from,days,pos,loop)
                Text("Preview · manual dates take priority",style=MaterialTheme.typography.labelMedium)
                repeat(minOf(10,days.size+if(loop)1 else 0)){ i->
                    val date=from.plusDays(i.toLong())
                    val override=manual.find { it.dateIso==date.toString() }
                    Text("$date   "+when { override!=null->name(override.templateId)+" · manual";date in rotation.skip->"Skipped";else->name(draft.at(date)) })
                }
                Button({commit(rotation.change(draft))},enabled=days.any { it in names }){Text("Save rotation")}
            }
        }
    }
}
