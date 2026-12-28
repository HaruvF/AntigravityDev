package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.util.*
import java.time.*
import kotlinx.coroutines.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ComparePeriods(history:List<WorkoutWithSets>,catalog:List<ExerciseCatalogEntity>,excluded:Set<Long>,
                            equipment:Equipment,unit:WeightUnit,phase:String,weights:List<Pair<Long,Double>>){
    var open by remember { mutableStateOf(false) }
    OutlinedButton({open=true}) { Text("Compare periods") }
    if(!open)return
    var count by remember { mutableIntStateOf(7) }
    var end by remember { mutableStateOf(LocalDate.now()) }
    var picker by remember { mutableStateOf(false) }
    if(picker){
        val state=rememberDateRangePickerState()
        DatePickerDialog({picker=false},confirmButton={TextButton({
            val a=state.selectedStartDateMillis
            val b=state.selectedEndDateMillis
            if(a!=null&&b!=null){end=LocalDate.ofEpochDay(b/86400000);count=((b-a)/86400000).toInt()+1;picker=false}
        },enabled=(state.selectedEndDateMillis ?: Long.MAX_VALUE)<=LocalDate.now().toEpochDay()*86400000){Text("Apply")}}){DateRangePicker(state,showModeToggle=false)}
    }
    val range=TrainingWindow(end.minusDays(count-1L),end.plusDays(1),7.0/count)
    var result by remember(range,history,weights,equipment,excluded,catalog){mutableStateOf<List<PeriodStats>>(emptyList())}
    LaunchedEffect(range,history,weights,equipment,excluded,catalog){
        result=withContext(Dispatchers.Default){listOf(range.previous(),range).map { periodStats(it,history,catalog,excluded,equipment,weights) }}
    }
    ModalBottomSheet(onDismissRequest={open=false}){
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
            item {
                Row { listOf(7,28).forEach { TextButton({count=it;end=LocalDate.now()}){Text("${it}D")} };TextButton({picker=true}){Text("Custom")} }
                Text("${range.start} – $end vs preceding $count days")
                Text("Previous  /  Current  /  Change · ${unit.symbol}",style=MaterialTheme.typography.labelMedium)
                Text("Relative = best ÷ median body weight. Scores use weigh-ins at or before each lift.",style=MaterialTheme.typography.bodySmall)
            }
            if(result.size==2){
                val (a,b)=result
                val before=a.metrics["Body weight"]
                val after=b.metrics["Body weight"]
                val stable=b.metrics.keys.firstOrNull { k->k.endsWith(" · best") && a.metrics[k]?.let { kotlin.math.abs(b.metrics.getValue(k)/it-1)<.01 }==true }
                if(stable!=null && before!=null && after!=null && after<before*.985 && minOf(a.daysWeighed,b.daysWeighed)>=3)
                    item { Text((if(phase.contains("CUT")) "Cut · " else "")+stable.substringBeforeLast(" · ")+" held steady as median weight fell.",color=MaterialTheme.colorScheme.primary) }
                val keys=(b.metrics.keys+a.metrics.keys).toList()
                if(keys.isEmpty())item { Text("No records in either period") }
                items(keys){ k->
                    val x=a.metrics[k];val y=b.metrics[k]
                    fun fmt(v:Double?)=when{
                        v==null->"—"
                        k=="Body weight"||k.startsWith("Estimated total")||k.endsWith("RM")||k.endsWith(" · best")->unit.format(v)
                        else->"%.2f".format(v)
                    }
                    Text(k,style=MaterialTheme.typography.labelLarge)
                    Row {listOf(fmt(x),fmt(y),if(x!=null&&x>0&&y!=null)"%+.1f%%".format((y/x-1)*100) else "—").forEach { Text(it,Modifier.weight(1f)) }}
                    b.records[k]?.let { stamp->
                        val old=b.prior[k]
                        Text(stamp+if(old!=null)" · earlier best ${unit.format(old)}" else "",style=MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
