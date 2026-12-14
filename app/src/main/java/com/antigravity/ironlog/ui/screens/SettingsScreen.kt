package com.antigravity.ironlog.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.ironlog.data.model.CoachSuggestionFrequency
import com.antigravity.ironlog.data.model.CompletionAnimationMode
import com.antigravity.ironlog.data.model.PrTimeRange
import com.antigravity.ironlog.data.model.SampleWorkoutPack
import com.antigravity.ironlog.data.model.SetCompletionAnimationStyle
import com.antigravity.ironlog.data.model.ThemeMode
import com.antigravity.ironlog.data.model.UserPreferences
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.ui.components.AnimatedCompletionStatusBadge
import com.antigravity.ironlog.ui.components.ConfettiBurstCanvasOverlay
import com.antigravity.ironlog.ui.components.CyberButton
import com.antigravity.ironlog.ui.components.CyberButtonShape
import com.antigravity.ironlog.ui.components.CyberCard
import com.antigravity.ironlog.ui.components.CyberChipShape
import com.antigravity.ironlog.ui.components.CyberOutlinedButton
import com.antigravity.ironlog.ui.components.CyberTonalButton
import com.antigravity.ironlog.ui.components.ExerciseFinishAnimatedContainer
import com.antigravity.ironlog.ui.components.GamifiedSetCompleteToast
import com.antigravity.ironlog.ui.components.SetCompleteAnimationEvent
import com.antigravity.ironlog.ui.components.hardOffsetShadow
import com.antigravity.ironlog.ui.theme.CyberColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    exerciseCatalogCount: Int,
    isSyncingDb: Boolean,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetWeightUnit: (WeightUnit) -> Unit,
    onSetDefaultRestSeconds: (Int) -> Unit,
    onSetAutoStartRest: (Boolean) -> Unit,
    onSetPrTimeRange: (PrTimeRange) -> Unit,
    onSetCoachSuggestionsEnabled: (Boolean) -> Unit,
    onSetCoachSuggestionFrequency: (CoachSuggestionFrequency) -> Unit,
    onSetCompletionAnimationsEnabled: (Boolean) -> Unit,
    onSetCompletionAnimationMode: (CompletionAnimationMode) -> Unit,
    onSetSelectedCompletionAnimation: (SetCompletionAnimationStyle) -> Unit,
    onSyncOnlineExercises: () -> Unit,
    onImportCsv: (String) -> Unit,
    onBuildJsonExport: suspend () -> String,
    onBuildCsvExport: suspend () -> String,
    onImportJson: (String) -> Unit,
    onSeedSampleWorkouts: (SampleWorkoutPack) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedSamplePack by remember { mutableStateOf(SampleWorkoutPack.HYPERTROPHY) }
    var sampleDropdownExpanded by remember { mutableStateOf(false) }

    // Live animation preview states right inside Settings
    var previewCardEvent by remember { mutableStateOf<SetCompleteAnimationEvent?>(null) }
    var previewToastEvent by remember { mutableStateOf<SetCompleteAnimationEvent?>(null) }
    var previewConfettiEvent by remember { mutableStateOf<SetCompleteAnimationEvent?>(null) }

    fun triggerPreview(style: SetCompletionAnimationStyle) {
        val ev = SetCompleteAnimationEvent(
            exerciseName = "Barbell Squat • 140 kg × 5",
            style = style
        )
        previewCardEvent = ev
        if (style == SetCompletionAnimationStyle.GAMIFIED_TOAST) {
            previewToastEvent = ev
        }
        if (style == SetCompletionAnimationStyle.CONFETTI) {
            previewConfettiEvent = ev
        }
    }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("Unable to open CSV file")
                    }
                }.onSuccess { rawCsv ->
                    onImportCsv(rawCsv)
                }.onFailure { err ->
                    onNotify("Could not read CSV: ${err.message}")
                }
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = onBuildJsonExport()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open output stream")
                    }
                }.onSuccess {
                    onNotify("JSON backup saved successfully")
                }.onFailure { err ->
                    onNotify("JSON export failed: ${err.message}")
                }
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val csv = onBuildCsvExport()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(csv.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open output stream")
                    }
                }.onSuccess {
                    onNotify("CSV workout log exported successfully")
                }.onFailure { err ->
                    onNotify("CSV export failed: ${err.message}")
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("Unable to read file")
                    }
                }.onSuccess { raw ->
                    onImportJson(raw)
                }.onFailure { err ->
                    onNotify("Could not read backup file: ${err.message}")
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. APPEARANCE / THEME OVERHAUL PREVIEW CARDS
            item {
                CyberCard(accentColor = MaterialTheme.colorScheme.primary) {
                    Text(
                        text = "APPEARANCE // THEME",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Instantly switches palette, typography, borders, shadows & default animation",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            ThemePreviewCard(
                                mode = mode,
                                selected = preferences.themeMode == mode,
                                onClick = { onSetThemeMode(mode) }
                            )
                        }
                    }
                }
            }

            // 2. SET COMPLETION ANIMATIONS SETTINGS + LIVE PREVIEW
            item {
                CyberCard(accentColor = MaterialTheme.colorScheme.secondary) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SET COMPLETION ANIMATIONS",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "Play celebratory effects when the last set of an exercise is completed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = preferences.completionAnimationsEnabled,
                            onCheckedChange = onSetCompletionAnimationsEnabled
                        )
                    }

                    if (preferences.completionAnimationsEnabled) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )

                        Text(
                            text = "ANIMATION MODE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CompletionAnimationMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = preferences.completionAnimationMode == mode,
                                    onClick = { onSetCompletionAnimationMode(mode) },
                                    label = {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        val modeHint = when (preferences.completionAnimationMode) {
                            CompletionAnimationMode.THEME_DEFAULT ->
                                "Matched to ${preferences.themeMode.label}: ${preferences.themeMode.defaultAnimation.label}"
                            CompletionAnimationMode.RANDOM ->
                                "Plays a random animation from the list every time you finish an exercise."
                            CompletionAnimationMode.SINGLE ->
                                "Always plays: ${preferences.selectedCompletionAnimation.label}"
                        }
                        Text(
                            text = modeHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )

                        // Live interactive animation preview stage
                        previewCardEvent?.let { ev ->
                            Spacer(Modifier.height(10.dp))
                            ExerciseFinishAnimatedContainer(
                                isAllCompleted = true,
                                activeEvent = ev
                            ) {
                                Surface(
                                    shape = CyberButtonShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "PREVIEW // ${ev.style.label.uppercase()}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Barbell Squat • 3/3 sets checked",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        AnimatedCompletionStatusBadge(
                                            isAllCompleted = true,
                                            style = ev.style,
                                            triggerId = ev.id,
                                            onClick = { triggerPreview(ev.style) }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "AVAILABLE ANIMATIONS (TAP TO SELECT SINGLE • ▶ TO PREVIEW)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SetCompletionAnimationStyle.entries.forEach { style ->
                                val isSelected = preferences.completionAnimationMode == CompletionAnimationMode.SINGLE &&
                                    preferences.selectedCompletionAnimation == style
                                val isThemeDefault = preferences.completionAnimationMode == CompletionAnimationMode.THEME_DEFAULT &&
                                    preferences.themeMode.defaultAnimation == style
                                val highlighted = isSelected || isThemeDefault

                                Surface(
                                    shape = CyberChipShape,
                                    color = if (highlighted) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = BorderStroke(
                                        width = if (highlighted) 1.5.dp else 1.dp,
                                        color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSetSelectedCompletionAnimation(style)
                                            triggerPreview(style)
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = style.label,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (isThemeDefault) {
                                                    Spacer(Modifier.width(6.dp))
                                                    Surface(
                                                        shape = CyberChipShape,
                                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                                    ) {
                                                        Text(
                                                            text = "THEME DEFAULT",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = style.description,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = { triggerPreview(style) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Preview ${style.label}",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Overload Coach Settings (ON/OFF + Frequency)
            item {
                CyberCard(accentColor = MaterialTheme.colorScheme.tertiary) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "COACH SUGGESTIONS",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                text = "Smart in-workout progressive overload targets based on your recent sessions",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = preferences.coachSuggestionsEnabled,
                            onCheckedChange = onSetCoachSuggestionsEnabled
                        )
                    }

                    if (preferences.coachSuggestionsEnabled) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                        Text(
                            text = "SUGGESTION FREQUENCY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CoachSuggestionFrequency.entries.forEach { freq ->
                                FilterChip(
                                    selected = preferences.coachSuggestionFrequency == freq,
                                    onClick = { onSetCoachSuggestionFrequency(freq) },
                                    label = {
                                        Text(
                                            text = freq.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = when (preferences.coachSuggestionFrequency) {
                                CoachSuggestionFrequency.LOW -> "Low: shows 1 high-priority coach suggestion per workout."
                                CoachSuggestionFrequency.MEDIUM -> "Medium: shows 2–3 key coach suggestions per workout."
                                CoachSuggestionFrequency.HIGH -> "High: shows a tailored suggestion on every performed exercise."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }

            // 4. Training Protocols
            item {
                CyberCard(accentColor = MaterialTheme.colorScheme.secondary) {
                    Text(
                        text = "TRAINING PROTOCOLS",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WeightUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = preferences.weightUnit == unit,
                                onClick = { onSetWeightUnit(unit) },
                                label = { Text(if (unit == WeightUnit.KG) "Kilograms (kg)" else "Pounds (lb)") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )

                    Text(
                        text = "DEFAULT REST TIMER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        listOf(30 to "30s", 60 to "1m", 90 to "90s", 120 to "2m", 180 to "3m").forEach { (sec, label) ->
                            FilterChip(
                                selected = preferences.defaultRestSeconds == sec,
                                onClick = { onSetDefaultRestSeconds(sec) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-start rest timer",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Trigger countdown automatically when a set is checked",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.autoStartRestTimer,
                            onCheckedChange = onSetAutoStartRest
                        )
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )

                    Text(
                        text = "PR / STRENGTH RECORDS WINDOW",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Choose how far back Profile & History pull your best lift records",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PrTimeRange.entries.forEach { range ->
                            FilterChip(
                                selected = preferences.prTimeRange == range,
                                onClick = { onSetPrTimeRange(range) },
                                label = { Text(range.label, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 5. Online Exercise Database
            item {
                CyberCard(accentColor = MaterialTheme.colorScheme.tertiary) {
                    Text(
                        text = "ONLINE EXERCISE DATABASE",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "$exerciseCatalogCount deduplicated exercises installed with form cues, muscles, and MET values.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    CyberTonalButton(
                        enabled = !isSyncingDb,
                        onClick = onSyncOnlineExercises,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isSyncingDb) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("SYNCING...")
                        } else {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("SYNC ONLINE EXERCISES", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // 6. CSV Import, Backup & Sample Workout Pack Dropdown
            item {
                CyberCard(accentColor = MaterialTheme.colorScheme.primary) {
                    Text(
                        text = "CSV IMPORT & DATA BACKUP",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(10.dp))

                    CyberButton(
                        onClick = {
                            csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("CSV IMPORT")
                    }

                    Spacer(Modifier.height(8.dp))

                    CyberTonalButton(
                        onClick = {
                            exportCsvLauncher.launch("rpe11_workouts_${LocalDate.now()}.csv")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("EXPORT WORKOUT LOG (CSV)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Spacer(Modifier.height(8.dp))

                    CyberTonalButton(
                        onClick = {
                            exportJsonLauncher.launch("rpe11_backup_${LocalDate.now()}.json")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("SAVE FULL BACKUP (JSON)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Spacer(Modifier.height(8.dp))

                    CyberOutlinedButton(
                        onClick = {
                            importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("RESTORE JSON BACKUP", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    Text(
                        text = "LOAD SAMPLE WORKOUTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            shape = CyberButtonShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { sampleDropdownExpanded = true }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedSamplePack.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = selectedSamplePack.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropDown,
                                    contentDescription = "Choose sample workout pack",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = sampleDropdownExpanded,
                            onDismissRequest = { sampleDropdownExpanded = false }
                        ) {
                            SampleWorkoutPack.entries.forEach { pack ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = pack.label,
                                                fontWeight = if (pack == selectedSamplePack) FontWeight.Bold else FontWeight.Normal,
                                                color = if (pack == selectedSamplePack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = pack.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    onClick = {
                                        selectedSamplePack = pack
                                        sampleDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    CyberOutlinedButton(
                        onClick = { onSeedSampleWorkouts(selectedSamplePack) },
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("LOAD ${selectedSamplePack.label.uppercase()}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Live preview overlays inside Settings (non-blocking)
        GamifiedSetCompleteToast(
            event = previewToastEvent,
            onFinished = { previewToastEvent = null },
            modifier = Modifier.align(Alignment.TopCenter)
        )
        ConfettiBurstCanvasOverlay(
            event = previewConfettiEvent,
            onFinished = { previewConfettiEvent = null }
        )
    }
}

/**
 * Interactive theme preview card showing each theme's authentic palette, mini swatches,
 * typography feel, corner shape, border style, hard shadow, and paired default animation.
 */
@Composable
private fun ThemePreviewCard(
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    val (bg, cardBg, textCol, mutedCol, borderCol, swatches, shape, fontFam, hardShadow) = when (mode) {
        ThemeMode.CYBERPUNK -> ThemePreviewSpec(
            bg = Color(0xFF06080F),
            cardBg = Color(0xFF12192D),
            text = Color(0xFF00F0FF),
            muted = Color(0xFF96A7C4),
            border = if (selected) Color(0xFF00F0FF) else Color(0xFF2B3A5E),
            swatches = listOf(Color(0xFF00F0FF), Color(0xFFFF2A85), Color(0xFFFCEE0A), Color(0xFF12192D)),
            shape = CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp, topStart = 4.dp, bottomEnd = 4.dp),
            fontFamily = FontFamily.Monospace,
            hardShadowDp = 0.dp
        )
        ThemeMode.PASTEL_POP -> ThemePreviewSpec(
            bg = Color(0xFFFFD6EB),
            cardBg = Color(0xFFFFF9F2),
            text = Color(0xFF4A1936),
            muted = Color(0xFF7A4463),
            border = Color(0xFF4A1936),
            swatches = listOf(Color(0xFFFFD6EB), Color(0xFFB8A4F7), Color(0xFFFFF0A6), Color(0xFF4A1936)),
            shape = RoundedCornerShape(16.dp),
            fontFamily = FontFamily.SansSerif,
            hardShadowDp = 4.dp
        )
        ThemeMode.ABYSSAL_METAL -> ThemePreviewSpec(
            bg = Color(0xFF08080A),
            cardBg = Color(0xFF1E1E24),
            text = Color(0xFFFF1E27),
            muted = Color(0xFFA0A0AE),
            border = if (selected) Color(0xFFFF1E27) else Color(0xFF3A3A44),
            swatches = listOf(Color(0xFF08080A), Color(0xFF1E1E24), Color(0xFFD90429), Color(0xFFE2E2E6)),
            shape = CutCornerShape(topStart = 12.dp, topEnd = 3.dp, bottomEnd = 12.dp, bottomStart = 3.dp),
            fontFamily = FontFamily.Serif,
            hardShadowDp = 2.dp
        )
    }

    val borderWidth = if (mode == ThemeMode.PASTEL_POP || selected) 2.dp else 1.dp
    val shadowMod = if (hardShadow > 0.dp) {
        Modifier
            .padding(end = hardShadow, bottom = hardShadow)
            .hardOffsetShadow(
                shape = shape,
                offset = hardShadow,
                color = if (mode == ThemeMode.PASTEL_POP) Color(0xFF4A1936) else Color(0xFF020203)
            )
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(shadowMod)
            .clip(shape)
            .background(bg)
            .border(borderWidth, borderCol, shape)
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(cardBg)
                .border(1.dp, borderCol.copy(alpha = if (mode == ThemeMode.PASTEL_POP) 1f else 0.55f), shape)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = when (mode) {
                            ThemeMode.PASTEL_POP -> "${mode.label} ✦"
                            ThemeMode.ABYSSAL_METAL -> mode.label.uppercase()
                            ThemeMode.CYBERPUNK -> "${mode.label.uppercase()} //"
                        },
                        fontFamily = fontFam,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        letterSpacing = if (mode == ThemeMode.PASTEL_POP) 0.2.sp else 1.2.sp,
                        color = textCol
                    )
                    if (selected) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Active theme",
                            tint = textCol,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    swatches.forEach { sw ->
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .clip(if (mode == ThemeMode.PASTEL_POP) CircleShape else CutCornerShape(2.dp))
                                .background(sw)
                                .border(
                                    1.dp,
                                    if (mode == ThemeMode.PASTEL_POP) Color(0xFF4A1936) else Color.White.copy(alpha = 0.4f),
                                    if (mode == ThemeMode.PASTEL_POP) CircleShape else CutCornerShape(2.dp)
                                )
                        )
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = mode.tagline,
                fontFamily = fontFam,
                fontSize = 11.sp,
                color = mutedCol
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "Paired animation: ${mode.defaultAnimation.label}",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = textCol.copy(alpha = 0.9f)
            )
        }
    }
}

private data class ThemePreviewSpec(
    val bg: Color,
    val cardBg: Color,
    val text: Color,
    val muted: Color,
    val border: Color,
    val swatches: List<Color>,
    val shape: androidx.compose.ui.graphics.Shape,
    val fontFamily: FontFamily,
    val hardShadowDp: androidx.compose.ui.unit.Dp
)
