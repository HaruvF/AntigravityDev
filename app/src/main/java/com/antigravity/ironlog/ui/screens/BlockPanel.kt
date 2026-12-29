package com.antigravity.ironlog.ui.screens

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
    fun show(date:LocalDate,quick:Boolean=false){templates=quick;open=date}
}
private fun Block.labels(s:Slot)=rows(s).first().let{r->
    if(r.recovery)"Recovery" else "Stage ${r.stage} · ${r.session}"
}
private fun Block.summary(history:List<WorkoutWithSets>):String {
    val dates=plan.slots.associateBy{link(it)}
    val done=history.filter{it.workout.exchangeId in dates}.sortedBy{it.workout.startedAtEpochMs}
    val rows=done.flatMap{it.completedSets}.filter{it.reps>0 && it.originalExercise==null}
    val matches=rows.groupBy{Triple(it.exerciseName,it.tags and 95,it.reps)}.values.filter{it.first().workoutId!=it.last().workoutId}
    return buildString{
        append("${done.size}/${plan.slots.count{!rows(it).first().recovery}} sessions · ${rows.count{it.prMask and 2!=0}} rep PR sets")
        matches.distinctBy{it.first().exerciseName}.take(4).forEach{g->
            val a=g.first();val b=g.last()
            append("\n${a.exerciseName} × ${a.reps} · ${a.weightKg} → ${b.weightKg} kg")
            if(a.rpe!=null && b.rpe!=null)append(" · RPE ${a.rpe} → ${b.rpe}")
        }
    }
}
@Composable private fun Field(label:String,value:String,number:Boolean=false,change:(String)->Unit){
    OutlinedTextField(value,change,Modifier.fillMaxWidth(),singleLine=true,label={Text(label)},
        keyboardOptions=KeyboardOptions(keyboardType=if(number)KeyboardType.Decimal else KeyboardType.Text))
}
@Composable private fun Action(label:String,enabled:Boolean=true,click:()->Unit){
    TextButton(click,Modifier.fillMaxWidth(),enabled=enabled){Text(label)}
}
@Composable private fun Detail(text:String){Text(text,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun TrainingBlocks(panel:BlockPanel,history:List<WorkoutWithSets>,catalog:List<ExerciseCatalogEntity>,
    unit:WeightUnit,manual:List<ScheduledWorkoutEntity>,rotation:Rotation,saveRotation:(Rotation)->Unit,today:LocalDate){
    val context=LocalContext.current
    val app=context.applicationContext
    val db=LocalGym.current.db
    val stream=remember(db){db.workoutDao().blocks().map{list->list.map{it.decode()}}.flowOn(Dispatchers.Default)}
    val blocks by stream.collectAsState(emptyList())
    val active=blocks.find{it.status=="active" || it.status=="paused"}
    LaunchedEffect(active){panel.active=active}
    val e by remember{db.workoutDao().equipment()}.collectAsState(null)
    val equipment=e?:Equipment()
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
                val rows=b.prescribe(s,history,equipment,groups,awaitAcceptance=true)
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
    val done=remember(history){history.mapNotNull{it.workout.exchangeId}.toSet()}
    var original by remember{mutableStateOf(if(panel.templates)null else active)}
    var page by remember{mutableStateOf(if(panel.templates)"quick" else if(active!=null)"manage" else "choose")}
    var mode by remember{mutableStateOf(active?.source?.mode?:modes.first())}
    var program by remember{mutableStateOf<Program?>(null)}
    var start by remember{mutableStateOf(selected.toString())}
    var units by remember{mutableStateOf(unit)}
    var values by remember{mutableStateOf<Map<String,String>>(emptyMap())}
    var steps by remember{mutableStateOf<Map<String,String>>(emptyMap())}
    var sources by remember{mutableStateOf<Map<String,String>>(emptyMap())}
    var accepted by remember{mutableStateOf(setOf<String>())}
    var more by remember{mutableStateOf(false)}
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
    LaunchedEffect(page,change,replace){list.scrollToItem(0)}
    val singles=remember(history){lifts.mapValues{(_,key)->
        history.flatMap{w->w.completedSets.filter{it.exerciseName==key && it.tags and 24==0 && it.reps in 1..12 &&
            it.weightKg>0 && !it.missedTarget && it.durationSeconds==0 && !OutlierFilter.isExtremeFirstSetTypo(it)}.map{it to w.workout.startedAtEpochMs}}
    }}
    fun begin(p:Program,quickStart:Boolean=false,old:Block?=null,adjust:Boolean=false){
        original=old;mode=p.mode;standalone=quickStart;adjusting=adjust
        program=if(p.rows.any{it.key.isNotBlank()})p else p.mapped(files.names,catalog)
        val first=when{quickStart->today;adjust->maxOf(selected,today);mode=="powerlifting" && selected==today->today.with(TemporalAdjusters.next(DayOfWeek.MONDAY));else->selected}
        start=first.toString();expanded=start
        units=if(old!=null)WeightUnit.entries.firstOrNull{it.symbol==old.plan.maxes.values.firstOrNull()?.unit}?:unit else if(p.inputs.isNotEmpty())WeightUnit.KG else unit
        val inputs=mutableMapOf<String,String>();val labels=mutableMapOf<String,String>()
        steps=p.required.associateWith{base->
            val prior=old?.plan?.maxes?.get(base)
            val best=singles[base]?.filter{it.first.reps==1}?.maxByOrNull{it.first.weightKg}
            val v=when{
                prior!=null->units.fromKg(prior.value/prior.factor)
                base in p.inputs->p.inputs[base]
                else->best?.first?.weightKg?.let{units.fromKg(it)}
            }
            inputs[base]=v?.let{short(it)}.orEmpty()
            labels[base]=when{
                prior!=null->"Training max"
                base in p.inputs->"Workbook input"
                best!=null->"Single · ${best.first.exerciseName} · ${Instant.ofEpochMilli(best.second).atZone(ZoneId.systemDefault()).toLocalDate()}"
                else->"Training max"
            }
            short(prior?.let{units.fromKg(it.step/it.factor)}?:p.step?:units.fromKg(equipment.incrementKg))
        }
        values=inputs;sources=labels;accepted=emptySet();page="setup";change=null;error="";more=false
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
    val p=program
    val baseBlock=original
    val date=runCatching{LocalDate.parse(start)}.getOrNull()
    val maxes=p?.required.orEmpty().mapNotNull{key->
        val v=values[key]?.numeric()?:return@mapNotNull null
        val step=steps[key]?.numeric()?.takeIf{it in .01..500.0}?:return@mapNotNull null
        key to Max(v,step,units.symbol,sources[key].orEmpty())
    }.toMap()
    val preview=remember(p,date,maxes,equipment,adjusting,done){
        if(p==null || date==null || date.year !in 1900..2200)null
        else if(adjusting && baseBlock!=null)baseBlock.modify(baseBlock.plan.maxes+maxes,start,done,equipment)
        else Block.create(p,date,maxes,equipment).let{if(baseBlock?.status=="draft")it.copy(id=baseBlock.id) else it}
    }
    val b=change?:if(page=="setup")preview else baseBlock
    val occupied=manual.map{it.dateIso}.toSet()
    val conflicts=b?.plan?.slots.orEmpty().filter{it.date in occupied && it !in baseBlock?.plan?.slots.orEmpty()}
    val firstDate=b?.plan?.slots?.firstOrNull()?.let{LocalDate.parse(it.date)}
    val oldRule=firstDate?.let{rotation.rule(it)}
    val laterRule=page=="setup" && !standalone && !adjusting && firstDate!=null && rotation.rules.any{
        it.from>firstDate && it.from.toString()<=b.plan.slots.last().date && !it.paused && it.days.isNotEmpty()
    }
    val askPause=page=="setup" && !standalone && !adjusting && oldRule!=null && !oldRule.paused && oldRule.days.isNotEmpty()
    fun save(candidate:Block){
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
    val back={page=if(baseBlock!=null && baseBlock.status!="draft")"manage" else if(standalone)"quick" else "choose";program=null;change=null;error="";adjusting=false}
    ModalBottomSheet(onDismissRequest={panel.open=null},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
        LazyColumn(state=list,modifier=Modifier.fillMaxWidth().imePadding().heightIn(max=720.dp),contentPadding=PaddingValues(horizontal=20.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            item{
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                    Text(when{replace!=null->"Match exercise";change!=null->"Review changes";page=="quick"->"Program templates";page=="manage"->"Manage block";page=="setup"->titles[modes.indexOf(mode)];else->"Training blocks"},Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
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
                items(quick){(index,n,title)->Action(title){begin(files.programs.getValue(modes[index]).quick(n,title),true)}}
                return@LazyColumn
            }
            if(page=="choose"){
                items(3){i->
                    Action(titles[i]){begin(files.programs.getValue(modes[i]))}
                    Detail(samples[i]+" · includes deload")
                }
                items(blocks.filter{it.status=="archived" || it.status=="draft"}){saved->
                    Action("${saved.status} · ${saved.source.mode} · ${saved.plan.slots.first().date}"){
                        if(saved.status=="draft"){begin(saved.source,old=saved);start=saved.plan.slots.first().date}
                        else{original=saved;page="manage";mode=saved.source.mode}
                    }
                }
            }
            if(change==null && page!="quick"){
                item{
                    Action(if(more)"Less" else "More"){more=!more}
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
                item{
                    if(!standalone)Field(if(adjusting)"Adjust from YYYY-MM-DD" else "Start YYYY-MM-DD",start){start=it;expanded=it}
                    if(date==null || date<today)Detail("Choose today or a future date")
                    if(p.required.isNotEmpty())Action("Reference maxes · ${units.symbol} · switch units"){
                        val other=if(units==WeightUnit.KG)WeightUnit.LB else WeightUnit.KG
                        fun convert(v:String)=v.numeric()?.let{short(other.fromKg(units.toKg(it)))}.orEmpty()
                        values=values.mapValues{convert(it.value)};steps=steps.mapValues{convert(it.value)}
                        units=other;accepted=emptySet()
                    }
                }
                if(p.required.isNotEmpty())item{Detail("Confirm each reference. These are not PRs.")}
                items(p.required){key->
                    Field("$key · ${units.symbol}",values[key].orEmpty(),true){values=values+(key to it);sources=sources+(key to "Training max");accepted=accepted-key}
                    Detail(sources[key].orEmpty())
                    Field("Increment · ${units.symbol}",steps[key].orEmpty(),true){steps=steps+(key to it);accepted=accepted-key}
                    val best=remember(history,key){singles[key]?.maxByOrNull{LiftingMath.estimate(it.first,equipment.formula)}}
                    if(best!=null){
                        val estimate=LiftingMath.estimate(best.first,equipment.formula)
                        Action("Use estimated 1RM · "+units.format(estimate)){
                            values=values+(key to short(units.fromKg(estimate)));accepted=accepted-key
                            sources=sources+(key to "Estimate · ${best.first.exerciseName} × ${best.first.reps}")
                        }
                    }
                    Action(if(key in accepted)"✓ Confirmed $key" else "Confirm $key",key in maxes){accepted=accepted+key}
                    HorizontalDivider()
                }
                items(p.rows.filter{!it.recovery && it.key.isBlank()}.distinctBy{it.exercise}){r->
                    Action("Match · ${r.exercise}"){query="";replace=r}
                }
            }
            if(b==null)return@LazyColumn
            val slots=b.plan.slots
            val next=slots.firstOrNull{it.date>=today.toString() && b.link(it) !in done && !b.rows(it).first().recovery}
            item{
                Text("${slots.first().date} → ${slots.last().date}",style=MaterialTheme.typography.titleMedium)
                Detail("${b.source.mode} · ${slots.count{!b.rows(it).first().recovery}} sessions · ${b.status}")
                if(conflicts.isNotEmpty() && !standalone)Text("Manual dates · "+conflicts.joinToString{it.date}+". Move the block or clear these dates first.",color=MaterialTheme.colorScheme.error)
                if(laterRule)Text("Future rotation change overlaps. Pause it in Manage rotation or choose another start.",color=MaterialTheme.colorScheme.error)
                if(askPause){
                    Detail("An existing rotation overlaps. Pausing saves its position. Resume in Manage rotation.")
                    Action(if(pauseOld)"✓ Pause rotation" else "Pause rotation on start"){pauseOld=!pauseOld}
                }
                if(page=="manage" && change==null){
                    Detail(remember(history,b){b.summary(history)})
                    if(next!=null)Detail("Next · ${next.date} · ${b.labels(next)}")
                    if(b.status!="archived"){
                        Action("Today only · edit in logger",b.status=="active" && b.day(today)?.let{!b.rows(it).first().recovery && b.link(it) !in done && it.date !in occupied}==true){launch(b,b.day(today)!!,false)}
                        if(b.source.required.isNotEmpty()){
                            Action("Adjust future loads"){begin(b.source,old=b,adjust=true)}
                            b.source.required.forEach{key->
                                val hint=remember(b,key,history,equipment){BlockCoach.hint(b,key,history,equipment,today.toString())}
                                if(hint!=null){
                                    val m=b.plan.maxes.getValue(key)
                                    Action("$key · "+(if(hint<m.value)"hold or reduce to " else "consider ")+unit.format(hint/m.factor)){
                                        begin(b.source,old=b,adjust=true);values=values+(key to short(unit.fromKg(hint/m.factor)))
                                    }
                                }
                            }
                        }
                        val paused=b.paused
                        if(paused==null)Action("Pause"){proposal{b.copy(status="paused",paused=today.toString())}}
                        else Action("Resume and shift"){proposal{b.shift(paused,today.toEpochDay()-LocalDate.parse(paused).toEpochDay(),done).copy(status="active",paused=null)}}
                        if(b.previous.isNotEmpty())Action("Undo future changes · ${b.previous.size} revisions"){proposal{b.undo(today.toString(),done)}}
                        Action(if(next==null)"Archive" else "End early"){proposal{b.copy(status="archived")}}
                    }else Action("Repeat with new maxes"){begin(b.source)}
                }
                if(change!=null || page=="setup"){
                    val valid=!laterRule && conflicts.isEmpty() && (!askPause || pauseOld) && (page!="setup" ||
                        (date!=null && date>=today && b.source.required.all{it in accepted && it in maxes} && b.source.rows.none{!it.recovery && it.key.isBlank()}))
                    Button({if(standalone)launch(b,slots.first(),true) else save(b)},Modifier.fillMaxWidth(),enabled=!busy && (valid || standalone && b.source.required.all{it in accepted && it in maxes})){
                        Text(when{standalone->"Start workout";adjusting || change!=null->"Apply · ${b.status}";else->"Schedule entire block"})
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
            items(if(full || change!=null || page=="manage" && slots.indexOfFirst{it.date==expanded}>=28)slots else slots.take(28),key={it.token}){s->
                val rows=b.rows(s)
                val before=baseBlock?.plan?.slots?.find{it.token==s.token}
                val linked=b.link(s) in done
                val changed=before!=null && before!=s
                if(before!=null && before.locked!=s.locked)Detail(if(s.locked)"Lock "+s.date else "Unlock "+s.date)
                HorizontalDivider()
                Action((if(linked)"✓ " else if(s.locked)"Locked · " else "")+(if(changed && before?.date!=s.date)"${before?.date} → " else "")+s.date+" · "+b.labels(s)){expanded=if(expanded==s.date)"" else s.date}
                if(changed)for(r in rows)if(before.weights[r.order]!=s.weights[r.order])Detail("${r.exercise} · ${before.weights[r.order]?.let{unit.format(it)}} → ${s.weights[r.order]?.let{unit.format(it)}}")
                if(expanded==s.date){
                    for(r in rows){
                        Text(r.exercise,style=MaterialTheme.typography.titleSmall)
                        if(!r.recovery){
                            Detail(listOfNotNull(r.key.takeUnless{it==r.exercise},r.role,"${r.sets} × ${r.reps}",r.percent?.let{"$it%"},s.weights[r.order]?.let{unit.format(it)},
                                if(r.rir=="Pump")"Pump" else if(r.rir!="")"${r.rir} RIR" else null,r.rest,r.cue.ifBlank{cues[r.base].orEmpty()}).filter{it.isNotBlank()}.joinToString(" · "))
                            if((r.percent?:0.0)>=97.5)Detail("Optional single · lower or skip if warmups feel hard")
                            if(r.percent!=null && s.weights[r.order]==0.0)Detail("Unavailable with current plates · load unset")
                            if(!linked && r.percent==null && r.load==null && r.key.isNotBlank()){
                                val target=remember(r,history,equipment){BlockCoach.accessory(r,history.sortedByDescending{it.workout.startedAtEpochMs},equipment,b.source.mode=="bodybuilding" && !b.source.custom && r.stage==6)}
                                Detail(if(target.first==0.0)"Load unset · choose in logger" else "Suggested · "+unit.format(target.first)+" × "+target.second)
                            }
                            if(page=="setup" && !adjusting)Action("Swap · "+r.key){replace=r;query=""}
                        }
                    }
                    if(!rows.first().recovery && change==null && page=="manage"){
                        Action("Save as personal template",!busy){
                            runTask{
                                val drafts=withContext(Dispatchers.Default){b.prescribe(s,history,equipment,groups).drafts()}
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
                            if(!s.locked && s.day!=0 && !b.source.custom)Action("Bring deload forward"){proposal{b.stage(s.date,true,done)}}
                        }
                    }
                }
            }
        }
    }
}
private fun short(n:Double)=java.math.BigDecimal.valueOf(n).setScale(4,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
