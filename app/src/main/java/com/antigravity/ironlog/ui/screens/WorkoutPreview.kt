package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.room.withTransaction
import com.antigravity.ironlog.blocks.*
import com.antigravity.ironlog.data.*
import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.util.*
import com.antigravity.ironlog.ui.components.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.*
import java.time.format.DateTimeFormatter

@Composable internal fun WorkoutPreview(title:String,sets:List<ExerciseSetEntity>,unit:WeightUnit,
    history:List<WorkoutWithSets>,template:WorkoutTemplateWithExercises?=null,swap:((String)->Unit)?=null,replaceable:Set<String> = emptySet()){
    val groups=remember(sets){sets.groupBy{it.exerciseOrder to it.exerciseName}}
    val count=sets.count{!it.isWarmup}
    val duration=remember(sets,history,template){if(template!=null)durationEstimate(template,history)
        else durationEstimate(groups.keys.map{it.second}.sorted(),count,sets.size-count,history.filter{it.workout.name==title})}
    Text(title,style=MaterialTheme.typography.headlineSmall)
    Text(groups.size.toString()+" exercises · "+count+" working sets"+duration?.let{" · $it"}.orEmpty(),style=MaterialTheme.typography.bodySmall)
    groups.forEach{(key,rows)->
        var expanded by remember(key,sets){mutableStateOf(false)}
        HorizontalDivider(Modifier.padding(vertical=6.dp))
        Column(Modifier.fillMaxWidth().clickable{expanded=!expanded}.heightIn(min=48.dp)){
            Row{
                Text(key.second,Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                Text(if(expanded)"−" else "＋",color=MaterialTheme.colorScheme.primary)
            }
            rows.fold(mutableListOf<MutableList<ExerciseSetEntity>>()){list,row->
                val last=list.lastOrNull()?.last()
                if(last==null || last.blockTarget!=row.blockTarget || last.tags!=row.tags || last.weightKg!=row.weightKg || last.reps!=row.reps)
                    list.add(mutableListOf())
                list.last().add(row)
                list
            }.forEach{group->
                val s=group.first()
                val t=s.targetInfo()
                val label=when{ s.isWarmup->"Warmup";t?.test==true->t.text.substringBefore(" · ");s.tags and 4!=0->"Backoff";s.tags and 2!=0->"Top set";s.tags and 64!=0->"Drop";else->t?.text?.substringBefore(" · ")?.substringBefore(" (")?.replaceFirstChar{it.uppercase()}}
                val reps=t?.text?.split(" · ")?.find{it.endsWith(" reps")}?.removeSuffix(" reps")?:s.reps.toString()
                Text(listOfNotNull(label,group.size.toString()+" × "+reps+(if(s.weightKg>0)" @ "+unit.format(s.weightKg) else ""),
                    t?.targetRir?.takeIf{it.isNotBlank()}?.let{if(it=="Pump")it else "$it RIR"}).joinToString(" · "),style=MaterialTheme.typography.bodyMedium)
                if(expanded)listOfNotNull(t?.text,t?.detail?.takeIf{it.isNotBlank()},t?.suggestion?.let{"Optional · "+unit.format(it)}).forEach{Text(it,style=MaterialTheme.typography.bodySmall)}
            }
            if(expanded && swap!=null && key.second in replaceable)TextButton({swap(key.second)}){Text("Replace exercise ›")}
            if(expanded)rows.map{it.notes}.distinct().filter{it.isNotBlank()}.forEach{Text(it,style=MaterialTheme.typography.bodySmall)}
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun PreviewSheet(close:()->Unit,content:@Composable ColumnScope.()->Unit){
    ModalBottomSheet(onDismissRequest=close,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal=18.dp,vertical=8.dp),
            verticalArrangement=Arrangement.spacedBy(5.dp),content=content)
    }
}

@Composable internal fun SavePreview(title:String,subtitle:String,sets:List<ExerciseSetEntity>,folders:List<String>,
    today:LocalDate,rotation:Rotation,allowSchedule:Boolean,close:()->Unit){
    val app=LocalContext.current.applicationContext
    val db=LocalGym.current.db
    val scope=rememberCoroutineScope()
    var show by remember{mutableStateOf(false)}
    var date by remember{mutableStateOf(today.toString())}
    var schedule by remember{mutableStateOf(false)}
    var folder by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    Row{
        TextButton({show=true;schedule=false}){Text("Save to folder")}
        if(allowSchedule)TextButton({show=true;schedule=true}){Text("Schedule workout")}
    }
    if(!show)return
    if(schedule)OutlinedTextField(date,{date=it},label={Text("Save and schedule · YYYY-MM-DD")})
    Row(Modifier.horizontalScroll(rememberScrollState())){
        (listOf("")+folders).distinct().forEach{name->FilterChip(folder==name,{folder=name},{Text(name.ifBlank{"Unfiled"})})}
    }
    if(error.isNotEmpty())Text(error,color=MaterialTheme.colorScheme.error)
    Button(enabled=!busy,onClick={
        busy=true
        scope.launch{
            try{
                db.withTransaction{
                    val dao=db.workoutDao()
                    if(schedule){
                        val day=LocalDate.parse(date)
                        require(day>=today && date !in dao.manualDates() && rotation.at(day)==null &&
                            dao.runningBlock()?.let{dao.block(it)?.decode()?.day(day)}==null){"Choose a free date"}
                    }
                    val id=WorkoutRepository(app,dao).createCustomTemplate(title,subtitle,sets.drafts(),folder)
                    if(schedule)dao.upsertScheduledWorkout(ScheduledWorkoutEntity(date,id))
                }
                close()
            }catch(ex:Exception){error=ex.message?:"Check the date"}finally{busy=false}
        }
    }){Text(if(schedule)"Save and schedule" else "Save routine")}
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CalendarPreview(agenda:Agenda,date:LocalDate,today:LocalDate,unit:WeightUnit,
    catalog:List<ExerciseCatalogEntity>,folders:List<String>,panel:BlockPanel,
    saveRotation:(Rotation)->Unit,resume:()->Unit,manageRotation:()->Unit,replace:()->Unit,close:()->Unit){
    val gym=LocalGym.current
    val db=gym.db
    val equipment by gym.equipment.collectAsState()
    val scope=rememberCoroutineScope()
    var underlying by remember(date){mutableStateOf(false)}
    val day=agenda.day(date,underlying)
    val b=agenda.block
    val s=day.slot
    val plan=day.template
    val rotation=agenda.rotation
    val title=day.title.orEmpty()
    val iso=date.toString()
    val assigned=day.pending || day.rest
    var choice by remember(date,underlying){mutableStateOf<Long?>(null)}
    val count=day.sessions.size+if(assigned)1 else 0
    val selected=if(count==1)day.sessions.firstOrNull() else day.sessions.find{it.workout.id==choice}
    var moving by remember{mutableStateOf(false)}
    var destination by remember{mutableStateOf(maxOf(today,date.plusDays(1)).toString())}
    var error by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    fun perform(action:suspend ()->Unit){
        if(busy)return
        busy=true
        scope.launch{
            try{action();close()}catch(ex:Exception){error=ex.message?:"Unable to change calendar"}finally{busy=false}
        }
    }
    val fmt=DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy")
    PreviewSheet(close){
        Text(date.format(fmt).uppercase(),color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelLarge)
        if(agenda.activeOn(date)){
            CyberButton(resume,Modifier.fillMaxWidth()){Text("Resume workout · "+agenda.live?.workout?.name)}
        }
        if(count==0 && agenda.live!=null)Text("No scheduled workout")
        if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        if(count>1 && choice==null){
            day.sessions.forEach{w->TextButton({choice=w.workout.id}){Text("✓ "+w.workout.name+" · "+Instant.ofEpochMilli(w.workout.startedAtEpochMs).atZone(agenda.zone).toLocalTime().withSecond(0).withNano(0))}}
            if(assigned)TextButton({choice=-1L}){Text("Planned · $title ›") }
            return@PreviewSheet
        }
        if(count>1)TextButton({choice=null}){Text("‹ All sessions")}
        if(selected!=null){
            HistorySessionCard(true,selected,emptySet(),unit,DateTimeFormatter.ofPattern("EEE, MMM d yyyy · HH:mm"),null,{},{},{})
            if(agenda.live==null && day.manual && (s!=null || rotation.at(date)!=null)){
                TextButton({underlying=true}){Text("Inspect original plan ›")}
                TextButton({perform{db.workoutDao().deleteScheduledWorkout(iso)}}){Text("Remove override · keep history")}
            }
            if(!assigned && agenda.live==null && !day.manual && day.slot==null)TextButton(replace){Text("Schedule another workout")}
            return@PreviewSheet
        }
        if(agenda.live==null && day.manual && (s!=null || rotation.at(date)!=null)){
            Text("Manual override",style=MaterialTheme.typography.labelLarge)
            TextButton({underlying=true}){Text("Inspect original · "+agenda.day(date,true).title.orEmpty()+" ›")}
            TextButton({perform{db.workoutDao().deleteScheduledWorkout(iso)}}){Text("Remove override")}
        }
        if(underlying)TextButton({underlying=false}){Text("‹ Manual assignment")}
        if(day.missed(today))Text("Missed · $iso")
        if(plan==null && b!=null && s!=null)Text(b.source.mode.replaceFirstChar{it.uppercase()}+" · "+b.phase(s)+"\n"+b.position(s).replace(" · "+b.phase(s),""))
        else if(plan!=null)Text(if(day.manual)plan.template.folderName.ifBlank{"Personal routine"} else "Rotation · "+plan.template.title)
        if(day.rest){
            Text("Rest day",style=MaterialTheme.typography.headlineSmall)
            if(s!=null && b!=null)b.rows(s).first().let{Text(listOf(it.exercise,it.cue).filter{it.isNotBlank()}.joinToString(" · "))}
            val next=remember(agenda,date){(1L..730L).asSequence().map{agenda.day(date.plusDays(it))}.firstOrNull{it.pending}}
            next?.let{Text("Next · "+it.title+" · "+it.date)}
        }else if(day.pending){
            val warmups=blockWarmups()
            val sets=remember(agenda,date,underlying,equipment,catalog,warmups){
                plan?.resolveSets()?:b!!.prescribe(s!!,agenda.history,equipment,catalog.associate{it.name to it.muscleGroup},true,warmups)
            }
            var swapKey by remember(date){mutableStateOf<String?>(null)}
            val protected=agenda.linked.keys+b?.protectedLinks(agenda.manual.keys).orEmpty()
            val options=if(plan==null && b!=null && s!=null && !underlying && agenda.live==null && !s.locked && b.status=="active")
                b.rows(s).filter{it.base !in b.lockedLifts && !it.order.startsWith("test")}.map{it.key}.toSet() else emptySet()
            WorkoutPreview(title,sets,unit,agenda.history,plan,{swapKey=it},options)
            swapKey?.let{key->
                if(b!=null && s!=null)BlockSwapDialog(b,s,key,catalog,agenda.history,protected,equipment,unit,{swapKey=null}){updated->
                    swapKey=null
                    perform{db.savePlan(b,updated)}
                }
            }
            if(!underlying && agenda.live==null){
                CyberButton({
                    perform{
                        if(plan!=null)db.withTransaction{
                            val dao=db.workoutDao()
                            require(dao.activeId()==null && sets.isNotEmpty())
                            val link=calendarId(date,plan.template.id)
                            require(!dao.hasLink(link)){"Already started"}
                            dao.startOnce(WorkoutEntity(name=title,startedAtEpochMs=System.currentTimeMillis(),sourceTemplateId=plan.template.id,exchangeId=link),sets)
                        }else db.launchDay(b!!,s!!,sets,false)
                    }
                },modifier=Modifier.fillMaxWidth(),enabled=!busy){Text(if(date>today)"Start workout early" else "Start workout")}
                if(plan==null)SavePreview(title,b!!.source.mode,sets,folders,today,rotation,false,close)
                else if(!plan.template.isCustom)SavePreview(title,plan.template.subtitle,sets,folders,today,rotation,false,close)
            }
        }
        if(!underlying && agenda.live==null){
            FlowRow(Modifier.fillMaxWidth()){
                if(day.pending && (s?.locked!=true || day.manual))TextButton({moving=!moving}){Text("Reschedule")}
                if(s?.locked!=true || day.manual)TextButton(replace){Text(if(day.rest)"Schedule workout" else "Replace workout")}
                if(day.manual && s==null && rotation.at(date)==null)TextButton({perform{db.workoutDao().deleteScheduledWorkout(iso)}}){Text("Clear date")}
                if(!day.manual && s==null && rotation.at(date)!=null){
                    TextButton({saveRotation(rotation.copy(skip=rotation.skip+date));close()}){Text("Skip")}
                    TextButton({close();manageRotation()}){Text("Manage rotation")}
                }
            }
            if(moving){
                OutlinedTextField(destination,{destination=it},singleLine=true,label={Text("New date · YYYY-MM-DD")})
                val target=runCatching{LocalDate.parse(destination)}.getOrNull()
                val rest=target?.let{agenda.day(it).rest}==true
                if(rest)Text(if(plan==null)"Swap with recovery · other dates stay fixed" else "Use rotation rest day · other dates stay fixed",style=MaterialTheme.typography.bodySmall)
                TextButton({perform{
                    val to=LocalDate.parse(destination)
                    require(to>=today && to!=date && to.toString() !in agenda.manual &&
                        (rotation.at(to)==null || plan!=null && rotation.at(to)==0L) &&
                        (plan==null || panel.active?.day(to)==null)){"Choose a free date or available rest day"}
                    if(plan==null)db.savePlan(b!!,b.moveOne(s!!,to,agenda.linked.keys))
                    else{
                        db.withTransaction{
                            val dao=db.workoutDao()
                            require(to.toString() !in dao.manualDates()){"Date already assigned"}
                            dao.upsertScheduledWorkout(ScheduledWorkoutEntity(to.toString(),plan.template.id))
                            if(day.manual)dao.deleteScheduledWorkout(iso)
                        }
                        if(!day.manual)saveRotation(rotation.copy(skip=rotation.skip+date))
                    }
                }}){Text(if(rest)"Move onto rest day" else "Move this session only")}
                if(s!=null && !day.manual)TextButton({close();panel.show(date,tool="shift")}){Text("Shift remaining dates in block ›")}
            }
        }
        if(s!=null && agenda.live==null)TextButton({close();panel.show(date)}){Text("Block details ›")}
    }
}

@Composable internal fun BlockSwapDialog(b:Block,slot:Slot,key:String,catalog:List<ExerciseCatalogEntity>,
    history:List<WorkoutWithSets>,protected:Set<String>,e:Equipment,unit:WeightUnit,
    close:()->Unit,apply:(Block)->Unit){
    var search by remember{mutableStateOf("")}
    var selected by remember{mutableStateOf<ExerciseCatalogEntity?>(null)}
    val source=catalog.find{it.name==key}
    val scope=rememberCoroutineScope()
    var saving by remember{mutableStateOf(false)}
    var options by remember(key,catalog,history){mutableStateOf<List<ExerciseCatalogEntity>?>(null)}
    LaunchedEffect(key,catalog,history){
        options=withContext(Dispatchers.Default){
            val present=b.rows(slot).map{it.key}.toSet()
            val pool=catalog.filter{it.name !in present}
            val same=pool.filter{it.muscleGroup==source?.muscleGroup}
            val ranked=source?.let{ExerciseTaxonomy.rank(it,pool,history.asSequence().flatMap{w->w.sets.asSequence()}.map{it.exerciseName}.toSet())}.orEmpty()
            (ranked+same+pool).distinctBy{it.name}
        }
    }
    val matches=remember(search,options){options.orEmpty().filter{search.isBlank() || ExerciseSearchEngine.matchesAllTokens(search,it.name,it.muscleGroup,it.primaryMuscle,it.equipment)}}
    val choice=selected
    var reference by remember(choice,history,e){mutableStateOf<Swap?>(null)}
    LaunchedEffect(choice,history,e){
        if(choice!=null)reference=withContext(Dispatchers.Default){replacementReference(choice,history,catalog,e)}
    }
    val ref=reference
    val days=remember(b,key,protected){b.swapDays(slot,key,protected)}
    var tokens by remember{mutableStateOf(setOf(slot.token))}
    var error by remember{mutableStateOf("")}
    AlertDialog(onDismissRequest=close,title={Text(if(choice==null)"Replace $key" else choice.name)},text={
        if(options==null || choice!=null && ref==null || saving)LinearProgressIndicator()
        else if(choice==null){
            Column{
                OutlinedTextField(search,{search=it},singleLine=true,label={Text("Search all exercises")})
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max=350.dp)){
                    items(matches.size){i->
                        val x=matches[i]
                        TextButton({selected=x},Modifier.fillMaxWidth()){Text(x.name,Modifier.fillMaxWidth())}
                    }
                }
            }
        }else if(ref!=null){
            Column(Modifier.verticalScroll(rememberScrollState())){
                Text(if(ref.estimated)"Estimated start · adjust in the logger" else "Highest recorded · "+unit.format(ref.kg)+" × "+ref.reps)
                b.rows(slot).filter{it.key==key}.forEach{r->
                    val load=if(r.easy && !LiftingMath.assisted(ref.name))kotlin.math.round(ref.weight(r,e)*.5/e.incrementKg)*e.incrementKg else ref.weight(r,e)
                    Text(r.sets.toString()+" × "+r.reps+" · "+if(load>0)unit.format(load) else "Bodyweight / load unset")
                }
                Text("This workout · "+slot.date,style=MaterialTheme.typography.titleSmall)
                if(days.size>1)Text("Also replace on",style=MaterialTheme.typography.labelLarge)
                SwapScopes(b,days.filter{it.token!=slot.token},tokens){tokens=it}
                Text("Each day keeps its own sets, reps and intensity.",style=MaterialTheme.typography.bodySmall)
                if(error.isNotEmpty())Text(error,color=MaterialTheme.colorScheme.error)
            }
        }
    },confirmButton={
        if(ref!=null && !saving)TextButton({
            saving=true
            val selectedTokens=tokens
            scope.launch{
                val result=withContext(Dispatchers.Default){
                    runCatching{b.replaceExercise(slot,key,ref,selectedTokens,protected,e)}
                }
                saving=false
                result.onSuccess{apply(it)}.onFailure{error=it.message.orEmpty()}
            }
        }){Text("Replace · "+tokens.size)}
    },dismissButton={if(!saving)TextButton({if(choice==null)close() else {selected=null;error="";tokens=setOf(slot.token)}}){Text(if(choice==null)"Cancel" else "Back")}})
}

@Composable private fun SwapScopes(b:Block,days:List<Slot>,tokens:Set<String>,select:(Set<String>)->Unit){
    days.groupBy{(it.day-1)%b.source.rotationDays}.values.forEach{group->
        val ids=group.map{it.token}.toSet()
        val checked=tokens.containsAll(ids)
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable{select(if(checked)tokens-ids else tokens+ids)},
            verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
            Checkbox(checked,null,Modifier.padding(12.dp))
            Text(b.rows(group.first()).first().session+" · "+ids.size+" more")
        }
    }
}

@Composable internal fun FutureSwapDialog(request:FutureSwap,respond:(Set<String>)->Unit){
    var tokens by remember(request){mutableStateOf(request.days.map{it.token}.toSet())}
    AlertDialog(onDismissRequest={respond(emptySet())},title={Text("Replace in future workouts?")},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            Text(request.key+" → "+request.replacement.name)
            SwapScopes(request.block,request.days,tokens){tokens=it}
            Text("Each day keeps its own sets, reps and intensity.",style=MaterialTheme.typography.bodySmall)
        }
    },confirmButton={TextButton({respond(tokens)},enabled=tokens.isNotEmpty()){Text("Replace · "+tokens.size)}},
        dismissButton={TextButton({respond(emptySet())}){Text("This workout only")}})
}
