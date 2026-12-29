package com.antigravity.ironlog.ui.components

import androidx.compose.animation.AnimatedVisibility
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
fun WorkoutCalendarCard(
    modifier: Modifier = Modifier,
    blockDates:Map<String,String> = emptyMap(),blockLabel:String="+ Block",onBlock:(LocalDate)->Unit={},
    restoreRotation:(String)->Unit={},
    rotation:com.antigravity.ironlog.util.Rotation=com.antigravity.ironlog.util.Rotation(),
    scheduledWorkouts: List<ScheduledWorkoutEntity>,
    templates: List<WorkoutTemplateWithExercises>,
    onAssignTemplate: (dateIso: String, templateId: Long) -> Unit,
    onScheduleRepeat: (startDateIso: String, templateId: Long, intervalDays: Int, repeatForWholeMonth: Boolean) -> Unit,
    onCopyCurrentWeekToNextWeek: () -> Unit,
    onCopyPreviousMonthInto: (YearMonth) -> Unit,
    onClearDate: (dateIso: String) -> Unit,
) {
    var expanded by remember { mutableStateOf(true) }
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDateForPicker by remember { mutableStateOf<LocalDate?>(null) }
    var pendingRepeat by remember { mutableStateOf<PendingCalendarRepeat?>(null) }

    val today = remember { LocalDate.now() }
    val scheduledByDate = remember(scheduledWorkouts) {
        scheduledWorkouts.associateBy { it.dateIso }
    }
    val templateById = remember(templates) {
        templates.associateBy { it.template.id }
    }
    val monthFmt = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US) }

    CyberCard(accentColor = MaterialTheme.colorScheme.primary, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "WORKOUT CALENDAR",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val scheduledCount = (1..visibleMonth.lengthOfMonth()).count { n ->
                        val date=visibleMonth.atDay(n)
                        blockDates[date.toString()]?.let{it!="Recovery"} ?: ((scheduledByDate[date.toString()]?.templateId ?: rotation.at(date)) in templateById)
                    }
                    Text(
                        text = if (scheduledCount == 0) "Tap to assign templates to dates"
                        else "$scheduledCount day${if (scheduledCount == 1) "" else "s"} scheduled • tap to plan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse calendar" else "Expand calendar",
                tint = MaterialTheme.colorScheme.primary
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 10.dp)) {
                TextButton({onBlock(today)}){Text(blockLabel)}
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
                            val cellIndex = rowIdx * 7 + colIdx
                            val dayNum = cellIndex - leadingBlanks + 1
                            if (dayNum !in 1..totalDays) {
                                Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                            } else {
                                val date = visibleMonth.atDay(dayNum)
                                val iso = date.toString()
                                val assigned = templateById[scheduledByDate[iso]?.templateId ?: rotation.at(LocalDate.parse(iso))]
                                val recovery=blockDates[iso]=="Recovery" && assigned==null
                                val planned=assigned!=null || (iso in blockDates && !recovery)
                                val isToday = date == today

                                val cellBg = when {
                                    isToday && planned -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
                                    isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    planned -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.20f)
                                    else -> Color.Transparent
                                }
                                val borderCol = when {
                                    isToday -> MaterialTheme.colorScheme.secondary
                                    planned -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                }

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(cellBg)
                                        .border(if (isToday) 2.dp else 1.dp, borderCol, RoundedCornerShape(8.dp))
                                        .clickable { selectedDateForPicker = date }
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "$dayNum",
                                            fontSize = 12.sp,
                                            fontWeight = if (isToday || assigned != null) FontWeight.Black else FontWeight.Medium,
                                            color = if (isToday) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                                        )
                                        if(recovery) Text("Rest",fontSize=8.sp,lineHeight=9.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (planned) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isToday) MaterialTheme.colorScheme.secondary
                                                        else MaterialTheme.colorScheme.primary
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Quick calendar automation row: Copy This Week -> Next Week & Copy Prev Month
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CyberTonalButton(
                        onClick = onCopyCurrentWeekToNextWeek,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("COPY WEEK → NEXT", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    CyberOutlinedButton(
                        onClick = { onCopyPreviousMonthInto(visibleMonth) },
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("COPY PREV MONTH", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                    blockDates[iso]?.let{Text("Block · "+it)}
                    TextButton({selectedDateForPicker=null;onBlock(pickedDate)}){Text(blockLabel)}
                    if(iso in blockDates)Text("A manual assignment takes priority.",style=MaterialTheme.typography.bodySmall)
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
