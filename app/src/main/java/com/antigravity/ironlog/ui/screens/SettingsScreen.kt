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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.data.model.CoachSuggestionFrequency
import com.antigravity.ironlog.data.model.PrTimeRange
import com.antigravity.ironlog.data.model.SampleWorkoutPack
import com.antigravity.ironlog.data.model.ThemeMode
import com.antigravity.ironlog.data.model.UserPreferences
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.ui.components.CyberButton
import com.antigravity.ironlog.ui.components.CyberButtonShape
import com.antigravity.ironlog.ui.components.CyberCard
import com.antigravity.ironlog.ui.components.CyberOutlinedButton
import com.antigravity.ironlog.ui.components.CyberTonalButton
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

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. UI Colorways Picker
        item {
            CyberCard(accentColor = MaterialTheme.colorScheme.primary) {
                Text(
                    text = "UI COLORWAY",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Hellfire Demon, Rose Aesthetic, Crimson, Cyan, Green, Purple, Gold & Light",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val swatch = Color(mode.swatchHex)
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(0.8.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), CircleShape)
                                )
                            },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        // 2. Overload Coach Settings (ON/OFF + Frequency)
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

        // 3. Training Protocols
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

        // 4. Online Exercise Database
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

        // 5. CSV Import, Backup & Sample Workout Pack Dropdown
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
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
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
}
