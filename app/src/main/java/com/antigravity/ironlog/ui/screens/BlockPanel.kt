package com.antigravity.ironlog.ui.screens
import androidx.compose.foundation.*

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.ui.Alignment
import java.time.format.DateTimeFormatter
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

import com.antigravity.ironlog.blocks.*
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.util.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.*
import java.time.temporal.TemporalAdjusters

private val titles=listOf("Powerlifting / Strength","Powerbuilding","Bodybuilding")
private val samples=listOf("35 days · 4 days/week · SBD skill · Squat + bench 5s","40 days · 3 on / 1 off · Strength + size · Heavy legs","42 days · 3 on / 1 off · Muscle growth · Push A")
private val quick=listOf(Triple(0,1,"Strength Volume 5s"),Triple(0,4,"Strength Singles & Triples"),
    Triple(1,1,"Powerbuilding Heavy Legs"),Triple(1,2,"Powerbuilding Push"),Triple(2,1,"Bodybuilding Push"),Triple(2,2,"Bodybuilding Pull"))

@Composable internal fun BlockGoal(){
    val (goal,save)=viewPreference("blockGoal","automatic")
    var open by remember{mutableStateOf(false)}
    Box{
        TextButton({open=true}){Text("Goal · "+(titles.getOrNull(modes.indexOf(goal))?:"Automatic"))}
        DropdownMenu(open,{open=false}){
            (listOf("Automatic")+titles).forEachIndexed{i,t->DropdownMenuItem({Text(t)},{save(modes.getOrNull(i-1)?:"automatic");open=false})}
        }
    }
}

internal class BlockPanel {
    var open by mutableStateOf<LocalDate?>(null)
    var templates by mutableStateOf(false)
    var active by mutableStateOf<Block?>(null)
    var start by mutableStateOf<Slot?>(null)
    var inspect by mutableStateOf<LocalDate?>(null)
    var tool by mutableStateOf("")
    fun show(date:LocalDate,quick:Boolean=false,tool:String=""){this.tool=tool;templates=quick;open=date}
}
private fun Block.labels(s:Slot)=rows(s).first().let{r->
    if(r.recovery)"Recovery" else "Stage ${r.stage} · ${r.session}"
}
private fun Block.summary(history:List<WorkoutWithSets>,unit:WeightUnit,formula:String):String {
    val dates=plan.slots.associateBy{link(it)}
    val done=history.filter{it.workout.exchangeId in dates}.sortedBy{it.workout.startedAtEpochMs}
    val rows=done.flatMap{it.completedSets}.filter{it.reps>0 && it.originalExercise==null}
    val matches=rows.groupBy{Triple(it.exerciseName,it.tags and 95,it.reps)}.values.filter{it.first().workoutId!=it.last().workoutId}
    val tested=tested(done)
    return buildString{
        if(tested.isNotEmpty()){
            append("1RM TESTS · starting reference → lifted\n")
            tested.forEach{(base,kg)->
                val ref=initial.getValue(base)
                val start=ref.value/ref.factor
                append(base.replaceFirstChar{it.uppercase()}+" · "+unit.format(start)+" → "+unit.format(kg)+" ("+(if(kg>=start)"+" else "")+unit.format(kg-start)+")\n")
            }
            if(tested.size==3)append("Combined · "+unit.format(initial.values.sumOf{it.value/it.factor})+" → "+unit.format(tested.values.sum())+"\n")
        }
        append("${done.size}/${plan.slots.count{!rows(it).first().recovery}} sessions · ${rows.count{it.prMask and 2!=0}} rep PR sets")
        plan.maxes.forEach{(key,m)->
            val first=initial[key]?:return@forEach
            append("\n$key training max · "+short(first.value)+" "+first.unit+" → "+short(m.value)+" "+m.unit)
            val performances=done.map{w->w.completedSets.filter{it.exerciseName==lifts[key] && it.tags and 24==0 && !it.missedTarget && it.weightKg>0 && it.reps in 1..12}}.filter{it.isNotEmpty()}
            if(performances.size>=2){
                val a=performances.first();val z=performances.last()
                append("\nLifted · "+unit.format(a.maxOf{it.weightKg})+" → "+unit.format(z.maxOf{it.weightKg}))
                append("\nEst. 1RM · "+unit.format(a.maxOf{LiftingMath.estimate(it,formula)})+" → "+unit.format(z.maxOf{LiftingMath.estimate(it,formula)}))
            }
        }
        matches.distinctBy{it.first().exerciseName}.take(4).forEach{g->
            val a=g.first();val b=g.last()
            append("\n${a.exerciseName} × ${a.reps} · ${a.weightKg} → ${b.weightKg} kg")
            if(a.rpe!=null && b.rpe!=null)append(" · RPE ${a.rpe} → ${b.rpe}")
        }
    }
}
@Composable private fun Field(label:String,value:String,modifier:Modifier=Modifier,number:Boolean=false,change:(String)->Unit){
    OutlinedTextField(value,change,modifier.fillMaxWidth(),singleLine=true,label={Text(label)},
        keyboardOptions=KeyboardOptions(keyboardType=if(number)KeyboardType.Decimal else KeyboardType.Text))
}
@Composable private fun Action(label:String,enabled:Boolean=true,click:()->Unit){
    TextButton(click,Modifier.fillMaxWidth(),enabled=enabled){Text(label)}
}
@Composable private fun Detail(text:String){Text(text,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun TrainingBlocks(panel:BlockPanel,history:List<WorkoutWithSets>,catalog:List<ExerciseCatalogEntity>,
    unit:WeightUnit,manual:List<ScheduledWorkoutEntity>,rotation:Rotation,saveRotation:(Rotation)->Unit,today:LocalDate,folders:List<String>){
    val context=LocalContext.current
    val app=context.applicationContext
    val db=LocalGym.current.db
    val stream=remember(db){db.workoutDao().blocks().map{list->list.map{it.decode()}}.flowOn(Dispatchers.Default)}
    val blocks by stream.collectAsState(emptyList())
    val active=blocks.find{it.status=="active" || it.status=="paused"}
    LaunchedEffect(active){panel.active=active}
    val e by remember{db.workoutDao().equipment()}.collectAsState(null)
    val equipment=e?:Equipment()
    val warmups=blockWarmups()
    val groups=remember(catalog){catalog.associate{it.name to it.muscleGroup}}
    val scope=rememberCoroutineScope()
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    fun runTask(task:suspend ()->Unit){
        if(busy)return
        busy=true;error=""
        scope.launch{
            try{task()}catch(ex:Exception){
                if(ex is CancellationException)throw ex
                error=ex.message?.take(180)?:"Could not open block"
                Toast.makeText(context,error,Toast.LENGTH_LONG).show()
            }finally{busy=false}
        }
    }
    fun launch(b:Block,s:Slot,standalone:Boolean){
        runTask{
            withContext(Dispatchers.Default){
                val rows=b.prescribe(s,history,equipment,groups,awaitAcceptance=true,warmups=warmups)
                db.launchDay(b,s,rows,standalone)
            }
            panel.open=null
        }
    }
    LaunchedEffect(panel.start){
        panel.start?.let{s->panel.start=null;active?.let{launch(it,s,false)}}
    }
    val selected=panel.open?:return
    val files=remember{BlockFiles{app.assets.open("blocks/$it").bufferedReader().use{reader->reader.readText()}}}
    var ready by remember{mutableStateOf(false)}
    LaunchedEffect(files){withContext(Dispatchers.IO){files.programs;files.names};ready=true}
    if(!ready)return
    val live by LocalGym.current.active.collectAsState()
    val done=remember(history,live?.workout?.exchangeId){history.mapNotNull{it.workout.exchangeId}.toSet()}
    val liveLink=live?.workout?.exchangeId
    var original by remember{mutableStateOf(if(panel.templates || panel.tool=="import")null else active)}
    var category by remember{mutableStateOf("powerlifting")}
    var stagedSwaps by remember{mutableStateOf<Map<Int,Map<String,Swap>>>(emptyMap())}
    var goalInputs by remember{mutableStateOf<Map<String,String>>(emptyMap())}
    var swapDay by remember{mutableStateOf<Pair<Slot,String>?>(null)}
    var recoveryMenu by remember{mutableStateOf(false)}
    var adaptive by remember{mutableStateOf(active?.adaptive?:"Assisted")}
    var revisions by remember{mutableStateOf(false)}
    var confirmCancel by remember{mutableStateOf(false)}
    var resetting by remember{mutableStateOf(false)}
    var pickingDate by remember{mutableStateOf(false)}
    var management by remember{mutableStateOf(false)}
    var only by remember{mutableStateOf<String?>(null)}
    var page by remember{mutableStateOf(if(panel.templates)"quick" else if(original!=null)"manage" else "choose")}
    var mode by remember{mutableStateOf(active?.source?.mode?:modes.first())}
    var program by remember{mutableStateOf<Program?>(null)}
    var start by remember{mutableStateOf(selected.toString())}
    var units by remember{mutableStateOf(unit)}
    var values by remember{mutableStateOf<Map<String,String>>(emptyMap())}
    var steps by remember{mutableStateOf<Map<String,String>>(emptyMap())}
    var sources by remember{mutableStateOf<Map<String,String>>(emptyMap())}
    var accepted by remember{mutableStateOf(setOf<String>())}
    var more by remember{mutableStateOf(panel.tool in listOf("import","export"))}
    var full by remember{mutableStateOf(false)}
    var expanded by remember{mutableStateOf(selected.toString())}
    var change by remember{mutableStateOf<Block?>(null)}
    var replace by remember{mutableStateOf<Rx?>(null)}
    var query by remember{mutableStateOf("")}
    var standalone by remember{mutableStateOf(false)}
    var adjusting by remember{mutableStateOf(false)}
    var export by remember{mutableStateOf("")}
    var pauseOld by remember{mutableStateOf(false)}
    val list=rememberLazyListState()
    LaunchedEffect(page,change,replace){
        val index=original?.plan?.slots?.indexOfFirst{it.date==selected.toString()}?:-1
        if(panel.tool=="shift" && page=="manage" && change==null && index>=0)list.scrollToItem(3+index)
        else list.scrollToItem(0)
    }
    val singles=remember(history){lifts.mapValues{(_,key)->
        history.flatMap{w->w.completedSets.filter{it.exerciseName==key && it.tags and 24==0 && it.reps in 1..12 &&
            it.weightKg>0 && !it.missedTarget && it.durationSeconds==0 && !OutlierFilter.isExtremeFirstSetTypo(it)}.map{it to w.workout.startedAtEpochMs}}
    }}
    fun begin(p:Program,quickStart:Boolean=false,old:Block?=null,adjust:Boolean=false,reuse:Block?=null,one:String?=null,results:Map<String,Double> = emptyMap()){
        stagedSwaps=old?.plan?.slots?.associate{it.day to it.swaps}.orEmpty();goalInputs=emptyMap();only=one;adaptive=old?.adaptive?:reuse?.adaptive?:"Assisted"
        original=old;mode=p.mode;standalone=quickStart;adjusting=adjust
        program=if(p.rows.any{it.key.isNotBlank()})p else p.mapped(files.names,catalog)
        val first=when{quickStart->today;adjust->maxOf(selected,today);mode=="powerlifting" && selected==today->today.with(TemporalAdjusters.next(DayOfWeek.MONDAY));else->selected}
        start=first.toString();expanded=start
        units=if(old!=null)WeightUnit.entries.firstOrNull{it.symbol==old.plan.maxes.values.firstOrNull()?.unit}?:unit else if(p.inputs.isNotEmpty())WeightUnit.KG else unit
        goalInputs=old?.plan?.goals?.mapValues{short(units.fromKg(it.value))}.orEmpty()
        val inputs=mutableMapOf<String,String>();val labels=mutableMapOf<String,String>()
        steps=p.required.associateWith{base->
            val prior=(old?:reuse?:active?.takeIf{quickStart})?.plan?.maxes?.get(base)
            val best=singles[base]?.filter{it.first.reps==1}?.maxByOrNull{it.first.weightKg}
            val v=when{
                base in results->units.fromKg(results.getValue(base))
                prior!=null->units.fromKg(prior.value/prior.factor)
                base in p.inputs->p.inputs[base]
                else->best?.first?.weightKg?.let{units.fromKg(it)}
            }
            inputs[base]=v?.let{short(it)}.orEmpty()
            labels[base]=when{
                base in results->"Tested single"
                prior!=null->"Training max"
                base in p.inputs->"Workbook input"
                best!=null->"Single · ${best.first.exerciseName} · ${Instant.ofEpochMilli(best.second).atZone(ZoneId.systemDefault()).toLocalDate()}"
                else->"Training max"
            }
            short(prior?.let{units.fromKg(it.step/it.factor)}?:p.step?:units.fromKg(equipment.incrementKg))
        }
        values=inputs;sources=labels;accepted=if(one!=null)p.required.toSet()-one else emptySet();page="setup";change=null;error="";more=false
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)runTask{
            val p=withContext(Dispatchers.IO){context.contentResolver.openInputStream(uri)!!.use{files.read(it,mode)}}
            begin(p)
        }
    }
    val writer=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){uri->
        if(uri!=null)runTask{withContext(Dispatchers.IO){context.contentResolver.openOutputStream(uri,"wt")!!.use{it.write(export.toByteArray())}}}
    }
    LaunchedEffect(panel.tool){
        if(panel.tool=="import")picker.launch(arrayOf("*/*"))
        if(panel.tool=="export"){
            export=active?.let{files.export(files.current(it))}?:files.export()
            writer.launch(if(active==null)"Blank-Block.csv" else "$mode.csv")
        }
    }
    val p=program
    val baseBlock=original
    val date=runCatching{LocalDate.parse(start)}.getOrNull()
    val maxes=p?.required.orEmpty().mapNotNull{key->
        val v=values[key]?.numeric()?:return@mapNotNull null
        val step=steps[key]?.numeric()?.takeIf{it in .01..500.0}?:return@mapNotNull null
        key to Max(v,step,units.symbol,sources[key].orEmpty())
    }.toMap()
    val protected=done+listOfNotNull(liveLink)+baseBlock?.protectedLinks(manual.map{it.dateIso}).orEmpty()
    val goals=goalInputs.mapNotNull{(base,text)->text.numeric()?.let{base to units.toKg(it)}}.toMap()
    val preview=remember(p,date,maxes,equipment,adjusting,protected,adaptive,only,goals,stagedSwaps){
        if(p==null || date==null || date.year !in 1900..2200)null
        else if(adjusting && baseBlock!=null)baseBlock.modify(baseBlock.plan.maxes+maxes.filterKeys{only==null || it==only},start,protected,equipment,goals)
        else Block.create(p,date,maxes,equipment).let{it.copy(adaptive=adaptive,plan=it.plan.copy(goals=goals))}.let{if(p.required.all{key->key in maxes})it.upgradeFinish(start,emptySet(),equipment,false) else it}.let{draft->
            draft.copy(plan=draft.plan.copy(slots=draft.plan.slots.map{s->
                val swaps=stagedSwaps[s.day].orEmpty()
                if(swaps.isEmpty())s else s.copy(swaps=swaps,weights=s.weights+draft.rawRows(s).mapNotNull{r->
                    swaps[r.order]?.let{r.order to it.weight(r,equipment)}
                })
            }))
        }.let{if(baseBlock?.status=="draft")it.copy(id=baseBlock.id) else it}
    }
    val b=change?:if(page=="setup")preview else baseBlock
    val occupied=manual.map{it.dateIso}.toSet()
    val conflicts=b?.plan?.slots.orEmpty().filter{it.date in occupied && it !in baseBlock?.plan?.slots.orEmpty()}
    val firstDate=b?.plan?.slots?.firstOrNull()?.let{LocalDate.parse(it.date)}
    val oldRule=firstDate?.let{rotation.rule(it)}
    val laterRule=(change!=null && b!=null && b.status=="active" && b.plan.slots.any{slot->slot !in baseBlock?.plan?.slots.orEmpty() && rotation.at(LocalDate.parse(slot.date))!=null}) || page=="setup" && !standalone && !adjusting && firstDate!=null && rotation.rules.any{
        it.from>firstDate && it.from.toString()<=b.plan.slots.last().date && !it.paused && it.days.isNotEmpty()
    }
    val askPause=page=="setup" && !standalone && !adjusting && oldRule!=null && !oldRule.paused && oldRule.days.isNotEmpty()
    fun save(incoming:Block){
        val edits=if(resetting)emptyList() else incoming.plan.maxes.mapNotNull{(key,m)->
            val prior=baseBlock?.plan?.maxes?.get(key)?:return@mapNotNull null
            if(prior.value/prior.factor==m.value/m.factor || incoming.adjustments!=baseBlock.adjustments)null
            else Adjustment(key,prior.value/prior.factor*m.factor,m.value,"Manual revision",start,unit=m.unit)
        }
        val candidate=incoming.copy(adjustments=incoming.adjustments+edits)
        runTask{
            withContext(Dispatchers.IO){db.savePlan(baseBlock,candidate)}
            if(askPause && pauseOld && candidate.status=="active"){
                val from=LocalDate.parse(candidate.plan.slots.first().date)
                val pos=oldRule.index(from)?:0
                val paused=Cycle(from,oldRule.days,pos,oldRule.repeat,true)
                saveRotation(rotation.copy(rules=(rotation.rules.filter{it.from!=from}+paused).sortedBy{it.from}))
            }
            panel.open=null
        }
    }
    fun proposal(action:()->Block){
        runCatching(action).onSuccess{change=it;full=true;error=""}.onFailure{error=it.message?:"Select a valid date"}
    }
    val (customAliases,_)=viewPreference("aliases","{}")
    val aliases=remember(catalog,customAliases){
        val obj=runCatching{org.json.JSONObject(customAliases)}.getOrElse{org.json.JSONObject()}
        ExerciseSearchEngine.Index(catalog,emptySet(),obj.keys().asSequence().associateWith{obj.optString(it)})
    }
    swapDay?.let{(slot,key)->
        if(b!=null)BlockSwapDialog(b,slot,key,catalog,history,protected,equipment,unit,{swapDay=null}){updated->
            swapDay=null
            if(page=="setup")stagedSwaps=updated.plan.slots.filter{it.swaps.isNotEmpty()}.associate{it.day to it.swaps}
            else save(updated)
        }
    }
    val back={resetting=false;page=if(baseBlock!=null && baseBlock.status!="draft")"manage" else if(standalone)"quick" else "choose";program=null;change=null;error="";adjusting=false}
    BlockSheet(list,{panel.open=null}){
        LazyColumn(state=list,modifier=Modifier.fillMaxWidth(),contentPadding=PaddingValues(horizontal=20.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            item{
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                    Text(when{replace!=null->"Match exercise";change!=null->"Review changes";page=="quick"->"Workout Library";page=="manage"->"Manage block";page=="setup"->titles[modes.indexOf(mode)];else->"Training blocks"},Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                    if((page=="manage" || page=="setup" && !standalone) && change==null)TextButton({more=!more}){Text("Tools")}
                    TextButton({panel.open=null}){Text("Close")}
                }
                if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            val replacing=replace
            if(replacing!=null && p!=null){
                item{Detail(replacing.exercise);Field("Search all exercises",query){query=it};Action("Cancel"){replace=null}}
                items(aliases.search(query,null).take(60)){x->Action(x.name){
                    program=p.copy(rows=p.rows.map{r->when{
                        r.exercise!=replacing.exercise || r.key==x.name->r
                        r.key.isBlank()->r.copy(key=x.name,exercise=x.name)
                        else->r.copy(key=x.name,exercise=x.name,base="",percent=null,load=null,unit="",cue="")
                    }})
                    replace=null
                }}
                return@LazyColumn
            }
            if(page=="quick"){
                item{
                    Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){
                        modes.forEach{key->
                            Surface(onClick={category=key},modifier=Modifier.weight(1f),shape=MaterialTheme.shapes.small,
                                color=if(category==key)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant){
                                Text(key.replaceFirstChar{it.uppercase()},Modifier.padding(vertical=12.dp),textAlign=androidx.compose.ui.text.style.TextAlign.Center,style=MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                val source=files.programs.getValue(category)
                val library=source.rows.filter{it.day<=if(category=="powerlifting")7 else 8}.filterNot{it.recovery}.groupBy{it.day}
                items(library.keys.toList()){n->
                    val rows=library.getValue(n)
                    val title=quick.find{modes[it.first]==category && it.second==n}?.third?:rows.first().session
                    val ready=source.quick(n,title).mapped(files.names,catalog)
                    val names=ready.rows.map{it.key}.distinct()
                    val count=rows.sumOf{it.sets}
                    val duration=remember(history,ready){durationEstimate(names.sorted(),count,0,history.filter{it.workout.name==title})}
                    HorizontalDivider()
                    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                        Column(Modifier.weight(1f).clickable{begin(ready,true)}.padding(vertical=8.dp)){
                            Text(title+" ›",style=MaterialTheme.typography.titleSmall)
                            Detail(names.size.toString()+" exercises · $count sets"+duration?.let{" · $it"}.orEmpty())
                            Text(names.take(2).joinToString(", "),style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                        TextButton({
                            if(ready.required.isEmpty() && ready.rows.none{it.key.isBlank()}){
                                val one=Block.create(ready,today,emptyMap(),equipment)
                                launch(one,one.plan.slots.first(),true)
                            }else begin(ready,true)
                        }){Text("Start")}
                    }
                }
                return@LazyColumn
            }
            if(page=="choose"){
                items(3){i->
                    Surface(onClick={begin(files.programs.getValue(modes[i]))},modifier=Modifier.fillMaxWidth(),
                        shape=MaterialTheme.shapes.medium,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline),
                        color=MaterialTheme.colorScheme.surfaceContainer){
                        Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                Text(titles[i],style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.onSurface)
                                Detail(samples[i]+if(i==2)" · deload" else " · taper & 1RM tests")
                            }
                            Icon(Icons.Rounded.ChevronRight,null,tint=MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                items(blocks.filter{it.status=="archived" || it.status=="draft"}){saved->
                    Action("${saved.status} · ${saved.source.mode} · ${saved.plan.slots.first().date}"){
                        if(saved.status=="draft"){begin(saved.source,old=saved);start=saved.plan.slots.first().date}
                        else{original=saved;page="manage";mode=saved.source.mode}
                    }
                }
            }
            if(change==null && page!="quick" && !standalone){
                item{
                    if(page=="choose")OutlinedButton({more=!more},Modifier.fillMaxWidth()){Text(if(more)"Hide tools" else "Import & tools ▾")}
                    if(more){
                        if(page=="choose")Action("Import mode · $mode"){mode=modes[(modes.indexOf(mode)+1)%3]}
                        Action("Export blank template"){export=files.export();writer.launch("Block.csv")}
                        if(b!=null)Action("Export current plan · fixed kg"){export=files.export(files.current(b));writer.launch("$mode.csv")}
                        if(page!="manage")Action("Import CSV/XLSX"){picker.launch(arrayOf("*/*"))}
                        Action("Copy AI prompt"){
                            var prompt=files.asset("$mode-AI.txt")
                            accepted.forEach{key->prompt=prompt.replace("$key [ ]","$key [${values[key]}]",true)}
                            if(accepted.isNotEmpty())prompt=prompt.replace("[kg/lb]",units.symbol)
                            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Block",prompt))
                            Toast.makeText(context,"Prompt copied",Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            if(page=="choose")return@LazyColumn
            if(page=="setup" && p!=null && change==null){
                if(!standalone && !adjusting && p.required.isNotEmpty())item{AdaptiveSelector(adaptive){adaptive=it}}
                if(standalone && b!=null)item{
                    val sets=remember(b,history,equipment,groups,warmups){b.prescribe(b.plan.slots.first(),history,equipment,groups,true,warmups)}
                    WorkoutPreview(p.rows.first().session,sets,unit,history)
                    if(p.required.all{it in accepted && it in maxes} && p.rows.none{it.key.isBlank()})
                        SavePreview(p.rows.first().session,p.mode,sets,folders,today,rotation,true){panel.open=null}
                }
                item{
                    if(!standalone)OutlinedButton({pickingDate=true},Modifier.fillMaxWidth().heightIn(min=48.dp)){
                        Icon(Icons.Rounded.DateRange,null)
                        Spacer(Modifier.width(8.dp))
                        Text(if(adjusting)"Adjust from" else "Start date")
                        Spacer(Modifier.weight(1f))
                        Text(date?.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy"))?:start)
                    }
                    if(date==null || date<today)Detail("Choose today or a future date")
                    if(p.required.isNotEmpty() && only==null)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text("Training maxes",style=MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f))
                        OutlinedButton({
                        val other=if(units==WeightUnit.KG)WeightUnit.LB else WeightUnit.KG
                        fun convert(v:String)=v.numeric()?.let{short(other.fromKg(units.toKg(it)))}.orEmpty()
                        goalInputs=goalInputs.mapValues{convert(it.value)};values=values.mapValues{convert(it.value)};steps=steps.mapValues{convert(it.value)}
                        units=other;accepted=emptySet()
                        }){Text(units.symbol.uppercase()+" ⇄")}
                    }
                }

                items(p.required.filter{only==null || only==it}){key->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        Field(key.replaceFirstChar{it.uppercase()}+" · "+units.symbol,values[key].orEmpty(),Modifier.weight(1f),number=true){
                            values=values+(key to it);sources=sources+(key to "Training max");accepted=accepted-key
                        }
                        Field("Step · "+units.symbol,steps[key].orEmpty(),Modifier.weight(.85f),number=true){steps=steps+(key to it);accepted=accepted-key}
                    }
                    sources[key]?.takeUnless{it.isBlank() || it=="Training max"}?.let{Detail(it)}
                    if(!standalone && p.strengthProgram() && key in maxes){
                        val max=maxes.getValue(key)
                        val goal=units.fromKg(max.copy(value=max.value+goalSteps.getValue(key)*max.factor).weight(100.0,equipment))
                        if(goal<=0)Detail("Check plate inventory")
                        if(key in goalInputs){
                            Field("Test goal · "+units.symbol,goalInputs.getValue(key),number=true){goalInputs=goalInputs+(key to it);accepted=accepted-key}
                            Action("Use adaptive goal"){goalInputs=goalInputs-key}
                        }else Action("Test goal · "+short(goal)+" "+units.symbol+" · edit"){goalInputs=goalInputs+(key to short(goal))}
                    }
                    val best=remember(history,key){singles[key]?.maxByOrNull{LiftingMath.estimate(it.first,equipment.formula)}}
                    if(best!=null){
                        val estimate=LiftingMath.estimate(best.first,equipment.formula)
                        Action("Use estimated 1RM · "+units.format(estimate)){
                            values=values+(key to short(units.fromKg(estimate)));accepted=accepted-key
                            sources=sources+(key to "Estimate · ${best.first.exerciseName} × ${best.first.reps}")
                        }
                    }
                    val valid=key in maxes && (key !in goalInputs || key in goals && goals.getValue(key)>maxes.getValue(key).weight(92.5,equipment))
                    if(key in goalInputs && !valid)Detail("Choose a goal above the opener")
                    OutlinedButton({accepted=accepted+key},Modifier.fillMaxWidth(),enabled=valid,
                        colors=ButtonDefaults.outlinedButtonColors(containerColor=if(key in accepted)MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent,
                            contentColor=if(key in accepted)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary)){
                        Text(if(key in accepted)"✓ Confirmed $key" else "Confirm $key")
                    }
                    HorizontalDivider(Modifier.padding(vertical=6.dp))
                }
                items(p.rows.filter{!it.recovery && it.key.isBlank()}.distinctBy{it.exercise}){r->
                    Action("Match · ${r.exercise}"){query="";replace=r}
                }
            }
            if(b==null)return@LazyColumn
            val slots=b.plan.slots
            val next=slots.firstOrNull{it.date>=today.toString() && b.link(it) !in protected && !b.rows(it).first().recovery}
            item{
                if(!standalone && (page!="manage" || change!=null))Text("${slots.first().date} → ${slots.last().date}",style=MaterialTheme.typography.titleMedium)
                if(!standalone && (page!="manage" || change!=null))Detail("${b.source.mode} · ${slots.count{!b.rows(it).first().recovery}} sessions · ${b.status}")
                if(conflicts.isNotEmpty() && !standalone)Text("Manual dates · "+conflicts.joinToString{it.date}+". Move the block or clear these dates first.",color=MaterialTheme.colorScheme.error)
                if(laterRule)Text("Future rotation change overlaps. Pause it in Manage rotation or choose another start.",color=MaterialTheme.colorScheme.error)
                if(askPause){
                    Detail("An existing rotation overlaps. Pausing saves its position. Resume in Manage rotation.")
                    Action(if(pauseOld)"✓ Pause rotation" else "Pause rotation on start"){pauseOld=!pauseOld}
                }
                if(page=="manage" && change==null){
                    val here=slots.lastOrNull{it.date<=(b.paused?:today.toString())}?:slots.first()
                    val training=slots.filterNot{b.rows(it).first().recovery}
                    val completed=training.count{b.link(it) in done}
                    Text(b.source.mode.replaceFirstChar{it.uppercase()}+" · "+b.status,style=MaterialTheme.typography.titleMedium)
                    Detail(slots.first().date+" → "+slots.last().date)
                    if(b.status!="archived"){
                        Detail(if(here.date>today.toString())"Upcoming" else b.position(here))
                        Detail("$completed/"+training.size+" workouts · "+slots.count{it.date>(b.paused?:today.toString())}+" days left")
                        LinearProgressIndicator(progress={completed.toFloat()/training.size.coerceAtLeast(1)},modifier=Modifier.fillMaxWidth().height(3.dp))
                        slots.firstOrNull{it.date>=today.toString() && it.finish.firstOrNull()?.order=="test1" && b.link(it) !in done}
                            ?.let{Detail("Next test · "+it.date+" · "+b.rows(it).first().session)}
                            ?:slots.firstOrNull{it.date>=today.toString() && b.isDeload(it)}?.let{Detail("Deload · "+it.date)}
                        if(next!=null)Detail("Next · "+next.date+" · "+b.rows(next).first().session)
                    }
                    if(b.status=="archived" || next==null || b.tested(history).isNotEmpty())Detail(remember(history,b,unit,equipment){b.summary(history,unit,equipment.formula)})
                    if(b.status!="archived"){
                        if(b.status=="active" && b.source.strengthProgram() && slots.last().day!=0){
                            Box{
                                TextButton({recoveryMenu=true}){Text("Add post-block deload ▾")}
                                DropdownMenu(recoveryMenu,{recoveryMenu=false}){
                                    (4..7).forEach{n->DropdownMenuItem({Text("$n recovery days")},{recoveryMenu=false;proposal{b.recoveryDays(n)}})}
                                }
                            }
                        }
                        if(b.status=="active" && next?.date==today.toString())Action("Start today’s session"){launch(b,next,false)}
                        HorizontalDivider()
                        if(b.source.required.isNotEmpty()){
                            Text("TRAINING MAXES",style=MaterialTheme.typography.titleSmall)
                            AdaptiveSelector(b.adaptive){proposal{b.copy(adaptive=it)}}
                            b.plan.maxes.forEach{(key,m)->
                                val first=b.initial[key]?:m
                                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                                    TextButton({begin(b.source,old=b,adjust=true,one=key)},Modifier.weight(1f)){
                                        val initialKg=first.value/first.factor
                                        val kg=m.value/m.factor
                                        val before=if(kotlin.math.abs(initialKg-kg)>.0001)short(unit.fromKg(initialKg))+" → " else ""
                                        Text(key.replaceFirstChar{it.uppercase()}+" · "+before+short(unit.fromKg(kg))+" "+unit.symbol+" ›",Modifier.fillMaxWidth())

                                    }
                                    val locked=key in b.lockedLifts
                                    TextButton({proposal{b.copy(lockedLifts=if(locked)b.lockedLifts-key else b.lockedLifts+key)}}){Text(if(locked)"Unlock" else "Lock")}
                                }
                            }

                            val hints=remember(b,history,equipment,today,protected){b.evaluate(history,equipment,today.toString(),protected)}
                            b.source.required.forEach{key->
                                val hint=hints.find{it.base==key}?.after
                                if(hint!=null){
                                    val m=b.plan.maxes.getValue(key)
                                    Action("$key · "+(if(hint<m.value)"hold or reduce to " else "consider ")+unit.format(hint/m.factor)){
                                        begin(b.source,old=b,adjust=true,one=key);values=values+(key to short(hint))
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                        next?.let{target->
                            Action("Edit next session and schedule ›"){
                                expanded=target.date;full=true
                                scope.launch{delay(120);list.scrollToItem(3+slots.indexOf(target))}
                            }
                        }
                        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                            val paused=b.paused
                            if(paused==null)TextButton({proposal{b.copy(status="paused",paused=today.toString())}}){Text("Pause")}
                            else TextButton({proposal{b.shift(paused,today.toEpochDay()-LocalDate.parse(paused).toEpochDay(),done).copy(status="active",paused=null)}}){Text("Resume and shift")}
                            Spacer(Modifier.weight(1f))
                            Box{
                                TextButton({management=true}){Text("Block actions ⋮")}
                                DropdownMenu(management,{management=false}){
                                    if(b.source.required.isNotEmpty())DropdownMenuItem({Text("Adjust all maxes")},{management=false;begin(b.source,old=b,adjust=true)})
                                    if(b.previous.isNotEmpty())DropdownMenuItem({Text("Undo last revision")},{management=false;proposal{b.undo(today.toString(),protected)}})
                                    DropdownMenuItem({Text("Reset block to defaults")},{
                                        management=false
                                        proposal{b.resetSchedule(today,protected,equipment).also{resetting=true}}
                                    })
                                    DropdownMenuItem({Text(if(next==null)"Archive block" else "Cancel block",color=MaterialTheme.colorScheme.error)},
                                        {management=false;confirmCancel=true})
                                    DropdownMenuItem({Text("Return to original maxes")},{management=false;proposal{b.modify(b.initial,today.toString(),protected,equipment)}})
                                }
                            }
                        }
                    }else {
                        val results=b.tested(history)
                        if(results.isNotEmpty())Action("Start next block using tested maxes"){begin(b.source,reuse=b,results=results)}
                        Action("Repeat with new maxes"){begin(b.source)}
                        if(b.plan.maxes.isNotEmpty())Action("Next block · reuse final training maxes"){begin(b.source,reuse=b)}
                    }
                    if(b.adjustments.isNotEmpty()){
                        Action("Adjustment history · "+b.adjustments.size){revisions=!revisions}
                        if(revisions)b.adjustments.asReversed().forEach{a->
                            if(a.heavy!=null){
                                Detail(a.date+" · "+a.base+" · "+a.heavy.label()+" · "+a.reason)
                                if(a.heavy.accepted && b.status=="active" && b.adaptive!="Fixed" &&
                                    b.adjustments.lastOrNull{it.heavy?.token==a.heavy.token && it.heavy.order==a.heavy.order}==a &&
                                    b.plan.slots.any{it.token==a.heavy.token && it.date>=today.toString() && !it.locked && b.link(it) !in protected})
                                    Action("Undo "+a.base+" targets"){proposal{b.revert(a,today.toString(),protected,equipment)}}
                            }else Detail(a.date+" · "+a.base+" · "+short(a.before)+" → "+short(a.after)+" "+a.unit+" · "+a.reason)
                            if(a.after!=a.before && b.status=="active" && b.plan.maxes[a.base]?.value==a.after && b.plan.maxes[a.base]?.unit==a.unit && b.adjustments.lastOrNull{it.base==a.base && it.before!=it.after}==a)
                                Action("Undo "+a.base+" for future sessions"){proposal{b.revert(a,today.toString(),protected,equipment)}}
                        }
                    }
                }
                if(change!=null || page=="setup"){
                    if(change!=null && baseBlock!=null){
                        if(resetting)Detail("Restore original dates, exercises, starting maxes and Assisted progression. This clears edits, locks and undo history. Logged workouts and manual dates stay unchanged.")
                        if(baseBlock.adaptive!=b.adaptive)Detail("Adaptive progression · "+b.adaptive)
                        if(baseBlock.lockedLifts!=b.lockedLifts)Detail("Locked lifts · "+b.lockedLifts.joinToString().ifBlank{"None"})
                    }
                    val valid=!laterRule && conflicts.isEmpty() && (!askPause || pauseOld) && (page!="setup" ||
                        (date!=null && date>=today && b.source.required.all{it in accepted && it in maxes} && b.source.rows.none{!it.recovery && it.key.isBlank()}))
                    if(active!=null && original==null && !standalone)Detail("Save as draft or end the current block before scheduling.")
                    Button({if(standalone)launch(b,slots.first(),true) else save(b)},Modifier.fillMaxWidth(),enabled=!busy && (valid && (active==null || original==active) || standalone && b.source.rows.none{it.key.isBlank()} && b.source.required.all{it in accepted && it in maxes})){
                        Text(when{resetting->"Reset block";standalone->"Start workout";adjusting || change!=null->"Apply · ${b.status}";else->"Schedule entire block"})
                    }
                    if(!standalone && !adjusting && change==null)Action("Save draft",!busy){save(b.copy(status="draft"))}
                    Action("Cancel",!busy){back()}
                }
                if(change!=null && baseBlock!=null){
                    val removed=baseBlock.plan.slots.filter{prior->slots.none{it.token==prior.token}}
                    if(removed.isNotEmpty())Detail("Remove future dates · "+removed.joinToString{it.date})
                }
                if(page=="setup" && !adjusting && p?.rows?.any{it.load!=null}==true)Detail("Fixed loads stay unchanged by max adjustments.")
                if(slots.size>28 && change==null)Action(if(full)"First 28 days" else "Full block"){full=!full}
            }
            if(standalone){
                items(b.source.rows.distinctBy{it.key}){row->Action("Swap · "+row.key){replace=row;query=""}}
                return@LazyColumn
            }
            items(if(full || change!=null || page=="manage" && slots.indexOfFirst{it.date==expanded}>=28)slots else slots.take(28),key={it.token}){s->
                val rows=b.rows(s)
                val before=baseBlock?.plan?.slots?.find{it.token==s.token}
                val linked=b.link(s) in done || b.link(s)==liveLink
                val changed=before!=null && before!=s
                if(before!=null && before.locked!=s.locked)Detail(if(s.locked)"Lock "+s.date else "Unlock "+s.date)
                HorizontalDivider()
                Action((if(linked)"✓ " else if(s.locked)"Locked · " else "")+(if(changed && before?.date!=s.date)"${before?.date} → " else "")+s.date+" · "+b.labels(s)){expanded=if(expanded==s.date)"" else s.date}
                if(changed)for(r in rows)if(before.weights[r.order]!=s.weights[r.order])Detail("${r.exercise} · ${before.weights[r.order]?.let{unit.format(it)}} → ${s.weights[r.order]?.let{unit.format(it)}}")
                if(expanded==s.date){
                    val resolved=remember(b,s,history,equipment,warmups,linked){
                        if(linked)emptyList() else b.prescribe(s,history,equipment,groups,true,warmups)
                    }
                    for(r in rows){
                        if(rows.first{it.key==r.key}==r){
                            val ramp=resolved.filter{it.exerciseName==r.key && it.isWarmup}
                            if(ramp.isNotEmpty())Detail("Warmup · "+ramp.joinToString(" · "){unit.format(it.weightKg)+" × "+it.reps})
                        }
                        val canSwap=page=="manage" && change==null && !linked && !s.locked && b.status=="active" &&
                            !r.recovery && r.base !in b.lockedLifts && !r.order.startsWith("test") && b.link(s) !in protected
                        if(canSwap)TextButton({swapDay=s to r.key}){Text(r.exercise+" · Replace ›")}
                        else Text(r.exercise,style=MaterialTheme.typography.titleSmall)
                        if(!r.recovery){
                            Detail(listOfNotNull(r.key.takeUnless{it==r.exercise},r.role,"${r.sets} × ${r.reps}",if(r.role.contains("goal"))null else r.percent?.let{"$it%"},s.weights[r.order]?.let{unit.format(it)},
                                if(r.rir=="Pump")"Pump" else if(r.rir!="")"${r.rir} RIR" else null,r.rest,r.cue.ifBlank{if(r.order in s.swaps)"" else cues[r.base].orEmpty()}).filter{it.isNotBlank()}.joinToString(" · "))
                            if((r.percent?:0.0)>=97.5)Detail("Optional single · lower or skip if warmups feel hard")
                            if(r.percent!=null && s.weights[r.order]==0.0)Detail("Unavailable with current plates · load unset")
                            if(!linked && r.percent==null && r.order !in s.swaps && r.load==null && r.key.isNotBlank()){
                                val target=resolved.firstOrNull{it.targetInfo()?.order==r.order}?.let{it.weightKg to it.reps}?: (0.0 to r.low)
                                Detail(if(target.first==0.0)"Load unset · choose in logger" else "Suggested · "+unit.format(target.first)+" × "+target.second)
                            }
                            if(page=="setup" && !adjusting && r.key.isNotBlank() && !r.order.startsWith("test") && b.source.required.all{it in maxes})
                                Action("Replace · "+r.key){swapDay=s to r.key}
                        }
                    }
                    if(!rows.first().recovery && change==null && page=="manage"){
                        Action("Save as personal template",!busy){
                            runTask{
                                val drafts=withContext(Dispatchers.Default){b.prescribe(s,history,equipment,groups,true,warmups).drafts()}
                                com.antigravity.ironlog.data.WorkoutRepository(app,db.workoutDao()).createCustomTemplate(rows.first().session,b.source.mode,drafts)
                                Toast.makeText(context,"Template saved",Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    if(page=="manage" && change==null && !linked && b.status=="active"){
                        var move by remember{mutableStateOf(maxOf(today,LocalDate.parse(s.date).plusDays(1)).toString())}
                        Field("Move session and remaining dates",move){move=it}
                        Action("Move session",!s.locked){proposal{
                            val to=LocalDate.parse(move)
                            require(to>=today)
                            b.shift(s.date,to.toEpochDay()-LocalDate.parse(s.date).toEpochDay(),done)
                        }}
                        if(s.date>=today.toString()){
                            Action(if(s.locked)"Unlock this date" else "Lock date and loads"){proposal{b.toggleLock(s)}}
                            if(!s.locked)Action("Insert recovery · shift one day"){proposal{b.recovery(s.date,done)}}
                            if(!s.locked && s.day!=0)Action("Repeat stage"){proposal{b.stage(s.date,false,done)}}
                            if(!s.locked && s.day!=0 && !b.source.custom)Action(if(slots.any{it.finish.isNotEmpty()})"Bring taper and tests forward" else "Bring deload forward"){proposal{b.stage(s.date,true,done)}}
                        }
                    }
                }
            }
        }
    }
    if(pickingDate){
        val state=rememberDatePickerState(initialSelectedDateMillis=(date?:today).toEpochDay()*86400000L)
        DatePickerDialog(onDismissRequest={pickingDate=false},confirmButton={
            TextButton({
                state.selectedDateMillis?.let{start=LocalDate.ofEpochDay(it/86400000L).toString();expanded=start}
                pickingDate=false
            },enabled=(state.selectedDateMillis?:0L)>=today.toEpochDay()*86400000L){Text("Set date")}
        },dismissButton={TextButton({pickingDate=false}){Text("Cancel")}}){
            DatePicker(state,title=null,headline=null,showModeToggle=false)
        }
    }
    if(confirmCancel && baseBlock!=null){
        val remaining=baseBlock.plan.slots.count{baseBlock.link(it) !in protected && it.date>=today.toString() && !baseBlock.rows(it).first().recovery}
        AlertDialog(onDismissRequest={confirmCancel=false},title={Text(if(remaining==0)"Archive block?" else "Cancel block?")},
            text={Text("Remove all planned block dates from Calendar ($remaining upcoming workouts). Active and completed workouts, manual dates and the archived plan stay available.")},
            confirmButton={TextButton({confirmCancel=false;save(baseBlock.cancelSchedule())}){Text(if(remaining==0)"Archive" else "Cancel block",color=MaterialTheme.colorScheme.error)}},
            dismissButton={TextButton({confirmCancel=false}){Text("Keep block")}})
    }
}
private fun short(n:Double)=java.math.BigDecimal.valueOf(n).setScale(4,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

@Composable internal fun BlockOverview(b:Block,today:LocalDate,done:Set<String>,open:()->Unit){
    val slots=b.plan.slots
    val date=b.paused?:today.toString()
    val current=slots.lastOrNull{it.date<=date}?:slots.first()
    val training=slots.filterNot{b.rows(it).first().recovery}
    val count=training.count{b.link(it) in done}
    val label=when{
        b.status=="paused"->"Paused"
        count==training.size->"Completed"
        date<slots.first().date->"Starts "+slots.first().date
        date>slots.last().date->"Ended"
        else->b.position(current)
    }
    Column(Modifier.fillMaxWidth().clickable(onClick=open).padding(vertical=6.dp)){
        Text(b.source.mode.uppercase()+"   ›",style=MaterialTheme.typography.titleMedium)
        Detail(label)
        Detail("$count/"+training.size+" workouts completed")
        LinearProgressIndicator(progress={count.toFloat()/training.size.coerceAtLeast(1)},modifier=Modifier.fillMaxWidth().height(3.dp))
    }
}

@Composable private fun AdaptiveSelector(value:String,onSelect:(String)->Unit){
    var menu by remember{mutableStateOf(false)}
    Box {
        OutlinedButton({menu=true},Modifier.fillMaxWidth()){Text("Adaptive progression · $value ▾")}
        DropdownMenu(menu,{menu=false}){
            listOf("Fixed","Assisted","Automatic").forEach{option->
                val label=when(option){
                    "Fixed"->"Keep planned weights"
                    "Assisted"->"Ask before changes"
                    else->"Apply small increases"
                }
                DropdownMenuItem({Text("$option · $label")},{menu=false;onSelect(option)})
            }
        }
    }
    if(value=="Automatic")Detail("One workout can raise a max by up to 7.5%. Other changes need approval.")
}
