package com.antigravity.ironlog.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.*
import androidx.compose.ui.semantics.*
import com.antigravity.ironlog.blocks.*
import com.antigravity.ironlog.ui.screens.*
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.model.WeightUnit
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.ironlog.data.local.ScheduledWorkoutEntity
import com.antigravity.ironlog.data.local.WorkoutTemplateWithExercises
import com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens
import com.antigravity.ironlog.util.WorkoutCalendarHelper
import com.antigravity.ironlog.viewmodel.NewMonthCalendarPromptData
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class PendingCalendarRepeat(
    val startDate: LocalDate,
    val template: WorkoutTemplateWithExercises
)

/**
 * Highlighted hero card shown FIRST at the top of the Workout screen whenever
 * a template is scheduled for today's date on the Workout Calendar.
 */
@Composable
fun TodayScheduledWorkoutCard(
    template: WorkoutTemplateWithExercises,
    onStart: () -> Unit,
    onClearToday: () -> Unit
) {
    val tokens = LocalRpeThemeTokens.current
    val todayLabel = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)).uppercase(Locale.US)
    }
    CyberCard(accentColor = MaterialTheme.colorScheme.secondary) {
        if (tokens.showForgedMetalRidge) ForgedPlanCrest()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Rounded.Today,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "TODAY'S WORKOUT • $todayLabel",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onClearToday,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Clear,
                    contentDescription = "Remove from today",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = template.template.title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            fontFamily = tokens.headerFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val preview = template.exercises.sortedBy { it.orderIndex }.take(4).joinToString(" • ") { it.exerciseName }
        if (preview.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(10.dp))
        CyberButton(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("START TODAY'S WORKOUT", maxLines = 1)
        }
    }
}

/**
 * Interactive monthly Workout Calendar:
 * - Tap any date to assign a template, then optionally repeat in +X days (once or rest of month)
 * - Copy current week to next week (+7 days) in one tap
 * - Copy previous month's weekday routine into the visible month anytime
 */
@Composable
internal fun WorkoutCalendarCard(
    modifier: Modifier = Modifier,
    today:LocalDate,agenda:Agenda,panel:BlockPanel,folders:List<String>,catalog:List<ExerciseCatalogEntity>,unit:WeightUnit,
    saveRotation:(com.antigravity.ironlog.util.Rotation)->Unit,onStart:(WorkoutTemplateWithExercises)->Unit,
    restoreRotation:(String)->Unit={},resume:()->Unit={},
    rotation:com.antigravity.ironlog.util.Rotation=com.antigravity.ironlog.util.Rotation(),
    scheduledWorkouts: List<ScheduledWorkoutEntity>,
    templates: List<WorkoutTemplateWithExercises>,
    onAssignTemplate: (dateIso: String, templateId: Long) -> Unit,
    onScheduleRepeat: (startDateIso: String, templateId: Long, intervalDays: Int, repeatForWholeMonth: Boolean) -> Unit,
    onCopyCurrentWeekToNextWeek: () -> Unit,
    onCopyPreviousMonthInto: (YearMonth) -> Unit,
    onClearDate: (dateIso: String) -> Unit,
) {
    val block=panel.active
    var selected by remember(today){mutableStateOf(today)}
    var visibleMonth by remember(today){mutableStateOf(YearMonth.from(today))}
    var selectedDateForPicker by remember { mutableStateOf<LocalDate?>(null) }
    var pendingRepeat by remember { mutableStateOf<PendingCalendarRepeat?>(null) }
    var menu by remember{mutableStateOf(false)}
    var editRotation by remember{mutableStateOf(false)}
    val rule=rotation.rule(today)?.takeIf{it.index(today)!=null}?:rotation.rules.firstOrNull{it.from>today && it.days.isNotEmpty()}
    if(editRotation)RotationEditor(rotation,saveRotation,today,templates,scheduledWorkouts,agenda.history,onStart,block){editRotation=false}
    panel.inspect?.let{date->
        CalendarPreview(agenda,date,today,unit,catalog,folders,panel,saveRotation,resume,{editRotation=true},
            {panel.inspect=null;selectedDateForPicker=date},{panel.inspect=null})
    }
    val scheduledByDate = remember(scheduledWorkouts) {
        scheduledWorkouts.associateBy { it.dateIso }
    }
    val templateById = remember(templates) {
        templates.associateBy { it.template.id }
    }
    val monthFmt = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US) }

    CyberCard(accentColor = MaterialTheme.colorScheme.primary, modifier = modifier) {
        Row(verticalAlignment=Alignment.CenterVertically){
            Text("WORKOUT CALENDAR",Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
            TextButton({selected=today;visibleMonth=YearMonth.from(today)}){Text("Today")}
            if(agenda.live==null)Box{
                IconButton({menu=true}){Icon(Icons.Rounded.MoreVert,"Calendar options")}
                DropdownMenu(menu,{menu=false}){
                    fun perform(action:()->Unit){menu=false;action()}
                    DropdownMenuItem({Text("Copy week to next")},{perform(onCopyCurrentWeekToNextWeek)})
                    DropdownMenuItem({Text("Copy previous month")},{perform{onCopyPreviousMonthInto(visibleMonth)}})
                    DropdownMenuItem({Text("Import training block")},{perform{panel.show(selected,tool="import")}})
                    DropdownMenuItem({Text("Export training block")},{perform{panel.show(selected,tool="export")}})
                    if(block==null && rule!=null)DropdownMenuItem({Text("Create block")},{perform{panel.show(selected)}})
                    if(block!=null && rule==null)DropdownMenuItem({Text("Create rotation")},{perform{editRotation=true}})
                }
            }
        }
        if(agenda.live==null && block==null && rule==null){
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                CyberOutlinedButton({panel.show(selected)},Modifier.weight(1f),contentPadding=androidx.compose.foundation.layout.PaddingValues(5.dp)){
                    Icon(Icons.Rounded.CalendarMonth,null,Modifier.size(17.dp));Text(" Create Block",style=MaterialTheme.typography.labelMedium)
                }
                CyberOutlinedButton({editRotation=true},Modifier.weight(1f),contentPadding=androidx.compose.foundation.layout.PaddingValues(5.dp)){
                    Icon(Icons.Rounded.Repeat,null,Modifier.size(17.dp));Text(" Create Rotation",style=MaterialTheme.typography.labelMedium)
                }
            }
        }
        if(block!=null)BlockOverview(block,today,agenda.linked.keys){if(agenda.live==null)panel.show(today) else resume()}
        if(rule!=null && agenda.live==null){
            val position=rule.index(maxOf(today,rule.from))?:0
            Column(Modifier.fillMaxWidth().clickable{editRotation=true}.padding(vertical=6.dp)){
                Text("ROTATION  ›",style=MaterialTheme.typography.titleSmall)
                Text(when{rule.paused->"Paused";rule.from>today->"Starts "+rule.from;else->"Day "+(position+1)+" of "+rule.days.size}+
                    " · "+(templateById[rule.days[position]]?.template?.title?:if(rule.days[position]==0L)"Rest" else "Removed template"),style=MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(progress={ (position+1f)/rule.days.size },modifier=Modifier.fillMaxWidth().height(3.dp))
            }
        }
                // Month selector header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(onClick = { visibleMonth = visibleMonth.minusMonths(1) }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                    }
                    Text(
                        text = visibleMonth.format(monthFmt).uppercase(Locale.US),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { visibleMonth = visibleMonth.plusMonths(1) }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                    }
                }

                // Weekday headers (Mon..Sun)
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach { day ->
                        Text(
                            text = day,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))

                val firstOfMonth = visibleMonth.atDay(1)
                val leadingBlanks = (firstOfMonth.dayOfWeek.value - 1).coerceIn(0, 6)
                val totalDays = visibleMonth.lengthOfMonth()
                val totalCells = ((leadingBlanks + totalDays + 6) / 7) * 7

                for (rowIdx in 0 until (totalCells / 7)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        for (colIdx in 0 until 7) {
                            val n=rowIdx*7+colIdx-leadingBlanks+1
                            if(n !in 1..totalDays){Spacer(Modifier.weight(1f));continue}
                            val date=visibleMonth.atDay(n)
                            val day=agenda.day(date)
                            val shape=MaterialTheme.shapes.small
                            val ink=MaterialTheme.colorScheme.primary
                            val description=(if(agenda.activeOn(date))"Active · " else "")+date.toString()+" · "+day.status(today)+(if(date==today)" · Today" else "")
                            Column(Modifier.weight(1f).heightIn(min=48.dp).clip(shape)
                                .background(if(date==selected)ink.copy(alpha=.18f) else Color.Transparent)
                                .then(if(date==today)Modifier.border(1.dp,ink,shape) else Modifier)
                                .clickable{
                                    selected=date
                                    if(agenda.live!=null || day.title!=null || day.rest || day.sessions.isNotEmpty())panel.inspect=date
                                    else selectedDateForPicker=date
                                }.semantics{contentDescription=description;this.selected=date==selected},
                                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                                Text(n.toString(),style=MaterialTheme.typography.bodyMedium)
                                val mark=listOfNotNull(if(day.sessions.isNotEmpty())"✓" else null,
                                    when{agenda.activeOn(date)->"▶";day.rest->"Rest";day.missed(today)->"○";day.pending->"●";else->null},
                                    if(day.deload && !day.rest)"D" else null).joinToString("")
                                Text(mark,fontSize=11.sp,color=ink)
                            }
                        }
                    }
                }
    }

    // 1. Date -> Template Picker Dialog
    selectedDateForPicker?.let { pickedDate ->
        val iso = pickedDate.toString()
        val currentAssigned = templateById[scheduledByDate[iso]?.templateId ?: rotation.at(LocalDate.parse(iso))]
        val prettyDate = pickedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US))

        AlertDialog(
            onDismissRequest = { selectedDateForPicker = null },
            title = { Text("SCHEDULE WORKOUT") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = prettyDate,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    if(agenda.block?.day(pickedDate)!=null)Text("A manual assignment takes priority.",style=MaterialTheme.typography.bodySmall)
                    val generated=rotation.rule(pickedDate)?.at(pickedDate)
                    if(generated!=null){
                        Text("Rotation · "+(templateById[generated]?.template?.title ?: if(generated==0L)"Rest" else "Removed template"))
                        if(pickedDate>=today && (pickedDate in rotation.skip || iso in scheduledByDate))
                            TextButton({restoreRotation(iso);selectedDateForPicker=null}){Text("Use rotation")}
                    }
                    if (currentAssigned != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Assigned: ${currentAssigned.template.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                TextButton(onClick = {
                                    onClearDate(iso)
                                    selectedDateForPicker = null
                                }) {
                                    Text("CLEAR", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    Text(
                        text = "Pick a template for this date:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.height(260.dp)
                    ) {
                        items(templates, key = { it.template.id }) { tpl ->
                            val isSelected = currentAssigned?.template?.id == tpl.template.id
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAssignTemplate(iso, tpl.template.id)
                                        selectedDateForPicker = null
                                        pendingRepeat = PendingCalendarRepeat(pickedDate, tpl)
                                    }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        text = tpl.template.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${tpl.exercises.size} exercises" +
                                            if (tpl.template.folderName.isNotBlank()) " • ${tpl.template.folderName}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedDateForPicker = null }) {
                    Text("DONE")
                }
            }
        )
    }

    // 2. Follow-up Repeat Popup: Repeat in +X days (same day next week or custom) & optionally whole month
    pendingRepeat?.let { req ->
        var daysInput by remember(req.startDate, req.template.template.id) { mutableStateOf("7") }
        var repeatWholeMonth by remember(req.startDate, req.template.template.id) { mutableStateOf(false) }
        val interval = (daysInput.toIntOrNull() ?: 7).coerceIn(1, 31)
        val previewDates = remember(req.startDate, interval, repeatWholeMonth) {
            WorkoutCalendarHelper.buildRepeatDates(req.startDate, interval, repeatWholeMonth)
        }
        val dayName = req.startDate.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
        val shortDateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.US) }

        AlertDialog(
            onDismissRequest = { pendingRepeat = null },
            icon = { Icon(Icons.Rounded.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("REPEAT WORKOUT?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Add \"${req.template.template.title}\" again after $dayName (${req.startDate.format(shortDateFmt)})?",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Quick interval presets (default +7 days = same day next week)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        listOf(7 to "Next Week (7d)", 3 to "+3d", 4 to "+4d", 5 to "+5d", 14 to "+14d").forEach { (d, lbl) ->
                            FilterChip(
                                selected = interval == d,
                                onClick = { daysInput = d.toString() },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = daysInput,
                        onValueChange = { raw -> daysInput = raw.filter { it.isDigit() }.take(2) },
                        label = { Text("Days forward (1–31)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Repeat for whole month",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (repeatWholeMonth) {
                                    "Adds ${previewDates.size} date${if (previewDates.size == 1) "" else "s"}: " +
                                        previewDates.joinToString(", ") { it.format(shortDateFmt) }
                                } else {
                                    "Adds once on ${previewDates.firstOrNull()?.format(shortDateFmt).orEmpty()}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Switch(
                            checked = repeatWholeMonth,
                            onCheckedChange = { repeatWholeMonth = it }
                        )
                    }
                }
            },
            confirmButton = {
                CyberButton(
                    enabled = previewDates.isNotEmpty(),
                    onClick = {
                        onScheduleRepeat(
                            req.startDate.toString(),
                            req.template.template.id,
                            interval,
                            repeatWholeMonth
                        )
                        pendingRepeat = null
                    }
                ) {
                    Text(
                        if (repeatWholeMonth) "REPEAT MONTH (${previewDates.size})"
                        else "ADD (+${interval}d)",
                        maxLines = 1
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRepeat = null }) {
                    Text("ONLY THIS DAY")
                }
            }
        )
    }
}

/**
 * Automatic prompt shown when a new month starts and the previous month had a scheduled routine calendar.
 */
@Composable
fun NewMonthCalendarCopyDialog(
    prompt: NewMonthCalendarPromptData,
    onCopyRoutine: () -> Unit,
    onDismiss: () -> Unit
) {
    val monthFmt = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US) }
    val prevName = prompt.sourceMonth.format(monthFmt)
    val currName = prompt.targetMonth.format(monthFmt)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("NEW MONTH CALENDAR") },
        text = {
            Text(
                text = "Welcome to $currName! Copy your $prevName routine calendar (${prompt.sourceWorkoutCount} scheduled workouts) into $currName with your weekly training days aligned?",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            CyberButton(onClick = onCopyRoutine) {
                Text("COPY ROUTINE")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("START FRESH")
            }
        }
    )
}
