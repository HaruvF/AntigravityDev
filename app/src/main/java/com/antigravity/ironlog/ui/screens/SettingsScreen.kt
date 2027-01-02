package com.antigravity.ironlog.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import com.antigravity.ironlog.ui.components.CyberButton
import com.antigravity.ironlog.ui.components.CyberButtonShape
import com.antigravity.ironlog.ui.components.CyberCard
import com.antigravity.ironlog.ui.components.CyberChipShape
import com.antigravity.ironlog.ui.components.CyberOutlinedButton
import com.antigravity.ironlog.ui.components.CyberTonalButton
import com.antigravity.ironlog.ui.components.LocalFullScreenEffectController
import com.antigravity.ironlog.ui.components.PrCelebrationEvent
import com.antigravity.ironlog.ui.components.hardOffsetShadow
import com.antigravity.ironlog.ui.theme.CyberColors
import com.antigravity.ironlog.ui.theme.JaggedMetalCardShape
import com.antigravity.ironlog.ui.theme.logoResForTheme
import com.antigravity.ironlog.util.SoundCue
import com.antigravity.ironlog.util.ThemeSoundEngine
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
    onCyberAccent: (String) -> Unit,
    onSetWeightUnit: (WeightUnit) -> Unit,
    onSetDefaultRestSeconds: (Int) -> Unit,
    onSetAutoStartRest: (Boolean) -> Unit,
    onSetPrTimeRange: (PrTimeRange) -> Unit,
    onSetCoachSuggestionsEnabled: (Boolean) -> Unit,
    onSetCoachSuggestionFrequency: (CoachSuggestionFrequency) -> Unit,
    onSetCompletionAnimationsEnabled: (Boolean) -> Unit,
    onSetCompletionAnimationMode: (CompletionAnimationMode) -> Unit,
    onToggleCompletionAnimation: (SetCompletionAnimationStyle) -> Unit,
    onSetRestSound: (String) -> Unit,
    onSetSoundEffectsEnabled: (Boolean) -> Unit,
    onSetWeeklySummaryDayOfWeek: (Int) -> Unit,
    onOpenWeeklySummaryNow: () -> Unit,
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
    val fullScreenFx = LocalFullScreenEffectController.current
    var selectedSamplePack by remember { mutableStateOf(SampleWorkoutPack.HYPERTROPHY) }
    var sampleDropdownExpanded by remember { mutableStateOf(false) }

    fun triggerPreview(style: SetCompletionAnimationStyle) {
        fullScreenFx.triggerSetCompleteAnimation(
            style = style,
            exerciseName = "Barbell Squat • 140 kg × 5"
        )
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

    var pendingJson by remember { mutableStateOf<String?>(null) }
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
                    pendingJson = raw
                }.onFailure { err ->
                    onNotify("Could not read backup file: ${err.message}")
                }
            }
        }
    }

    pendingJson?.let { json ->
        ConfirmRestore({ pendingJson = null }) { pendingJson = null; onImportJson(json) }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. APPEARANCE / THEME OVERHAUL + THEME SOUND EFFECTS
            item {
                CyberCard(accentColor = MaterialTheme.colorScheme.primary) {
                    Text(
                        text = "APPEARANCE // THEME",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Switches palette, app icon, profile avatar, sound effects & default animation",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            ThemePreviewCard(
                                mode = mode,
                                selected = preferences.themeMode == mode,
                                cyberAccent = preferences.cyberAccent,
                                onClick = { onSetThemeMode(mode) }
                            )
                            if (mode == ThemeMode.CYBERPUNK && preferences.themeMode == mode) {
                                Row(Modifier.horizontalScroll(rememberScrollState())) {
                                    com.antigravity.ironlog.ui.theme.cyberAccents.forEach { (name, color) ->
                                        FilterChip(selected = preferences.cyberAccent == name,
                                            onClick = { onCyberAccent(name) },
                                            leadingIcon = {
                                                Box(Modifier.size(12.dp).background(color, CircleShape)
                                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
                                            },
                                            label = { Text(if (name == "White") "White · Light" else name,
                                                color = MaterialTheme.colorScheme.onSurface) },
                                            modifier = Modifier.padding(end = 6.dp))
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "SOUND EFFECTS",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Custom ${preferences.themeMode.label} audio for sets, PRs & timers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = preferences.soundEffectsEnabled,
                            onCheckedChange = { onSetSoundEffectsEnabled(it) }
                        )
                    }

                    val (pulse,setPulse)=viewPreference("haptics","Standard")
                    Text("WORKOUT HAPTICS",style=MaterialTheme.typography.labelLarge)
                    Row {
                        listOf("Off","Light","Standard").forEach{option->
                            androidx.compose.material3.TextButton({setPulse(option)},modifier=Modifier.weight(1f)){
                                Text(if(option==pulse)"✓ $option" else option)
                            }
                        }
                    }
                    if (preferences.soundEffectsEnabled) {
                        Spacer(Modifier.height(12.dp))
                        Text("REST TIMER SOUND", style = MaterialTheme.typography.labelLarge)
                        var choosingTone by remember { mutableStateOf(false) }
                        val tone = ThemeSoundEngine.RestTone.entries.firstOrNull { it.key == preferences.restSound }
                            ?: ThemeSoundEngine.RestTone.BELL
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CyberOutlinedButton(onClick = { choosingTone = true }, modifier = Modifier.weight(1f)) {
                                Text(tone.label)
                            }
                            androidx.compose.material3.TextButton(onClick = {
                                scope.launch { ThemeSoundEngine.timerCue(context, tone.key) }
                            }) { Text("Preview") }
                        }
                        if (choosingTone) {
                            androidx.compose.material3.AlertDialog(
                                onDismissRequest = { choosingTone = false },
                                title = { Text("Rest timer sound") },
                                text = {
                                    Column(Modifier.verticalScroll(rememberScrollState())) {
                                        ThemeSoundEngine.RestTone.entries.forEach { option ->
                                            androidx.compose.material3.TextButton(onClick = {
                                                onSetRestSound(option.key)
                                                scope.launch { ThemeSoundEngine.timerCue(context, option.key) }
                                                choosingTone = false
                                            }) { Text(if (option == tone) "✓  " + option.label else option.label) }
                                        }
                                    }
                                },
                                confirmButton = {
                                    androidx.compose.material3.TextButton(onClick = { choosingTone = false }) { Text("Cancel") }
                                }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CyberOutlinedButton(
                                onClick = { ThemeSoundEngine.play(SoundCue.SET_CHECK, forcePlay = true) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("SET SFX", maxLines = 1)
                            }
                            CyberOutlinedButton(
                                onClick = { ThemeSoundEngine.play(SoundCue.EXERCISE_COMPLETE, forcePlay = true) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("FINISH SFX", maxLines = 1)
                            }
                            CyberOutlinedButton(
                                onClick = { ThemeSoundEngine.play(SoundCue.PR_BLAST, forcePlay = true) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("PR SFX", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 2. SET COMPLETION ANIMATIONS (CLEAN MULTI-SELECT POOL + FULL-SCREEN PREVIEWS)
            item {
                CyberCard(accentColor = MaterialTheme.colorScheme.secondary) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "SET COMPLETION ANIMATIONS",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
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

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CompletionAnimationMode.entries.forEach { mode ->
                                val chipLabel = if (mode == CompletionAnimationMode.CUSTOM_POOL) {
                                    "Selected (${preferences.selectedCompletionAnimations.size})"
                                } else {
                                    mode.label
                                }
                                FilterChip(
                                    selected = preferences.completionAnimationMode == mode,
                                    onClick = { onSetCompletionAnimationMode(mode) },
                                    label = {
                                        Text(
                                            text = chipLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SetCompletionAnimationStyle.entries.forEach { style ->
                                val isInSelectedPool = style in preferences.selectedCompletionAnimations
                                val isChecked = preferences.completionAnimationMode == CompletionAnimationMode.CUSTOM_POOL &&
                                    isInSelectedPool
                                val isThemeDefault = preferences.completionAnimationMode == CompletionAnimationMode.THEME_DEFAULT &&
                                    preferences.themeMode.defaultAnimation == style
                                val highlighted = isChecked || isThemeDefault

                                val isAbyssal = preferences.themeMode == ThemeMode.ABYSSAL_METAL
                                Surface(
                                    shape = CyberChipShape,
                                    color = when {
                                        isAbyssal && highlighted -> Color(0xFF1E110D)
                                        isAbyssal -> CyberColors.ScorchedRecessed
                                        highlighted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = BorderStroke(
                                        width = if (highlighted) 1.5.dp else 1.dp,
                                        color = when {
                                            isAbyssal && highlighted -> CyberColors.MoltenOrange.copy(alpha = 0.85f)
                                            isAbyssal -> Color(0xFF2E1B16)
                                            highlighted -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onToggleCompletionAnimation(style)
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isChecked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                            contentDescription = null,
                                            tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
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
                                                        text = "DEFAULT",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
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

                        Spacer(Modifier.height(10.dp))
                        CyberTonalButton(
                            onClick = {
                                fullScreenFx.triggerPrBlast(
                                    PrCelebrationEvent(
                                        exerciseName = "Barbell Squat",
                                        setLabel = "180 kg × 3",
                                        est1RmLabel = "194 kg"
                                    )
                                )
                            },
                            accentColor = CyberColors.GoldTrophy,
                            breatheEmber = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("TEST FULL-SCREEN PR BLAST", maxLines = 1)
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
                        BlockGoal()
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
                        text = "History comparison period. Profile records and PR badges are always all-time.",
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

            // 4B. Weekly Summary Popup Day
            item {
                CyberCard(accentColor = MaterialTheme.colorScheme.tertiary) {
                    Text(
                        text = "WEEKLY SUMMARY POPUP",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Pick which day of the week calculates & pops up your weekly summary (workouts, workout + steps calories, volume lifted, PRs hit, and hype motivation).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    val days = listOf(
                        1 to "Mon",
                        2 to "Tue",
                        3 to "Wed",
                        4 to "Thu",
                        5 to "Fri",
                        6 to "Sat",
                        7 to "Sun"
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        days.forEach { (iso, label) ->
                            FilterChip(
                                selected = preferences.weeklySummaryDayOfWeek == iso,
                                onClick = { onSetWeeklySummaryDayOfWeek(iso) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    CyberTonalButton(
                        onClick = onOpenWeeklySummaryNow,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("VIEW THIS WEEK'S SUMMARY NOW", maxLines = 1)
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

            item { EquipmentSettings(preferences.weightUnit, onNotify) }
            // 6. CSV Import, Backup & Sample Workout Pack Dropdown
            item {
                CyberCard(accentColor = MaterialTheme.colorScheme.primary) {
                    Text(
                        text = "DATA & BACKUP",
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
                        Text("EXPORT LIMITED CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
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

                    DatabaseTools(onNotify, onBuildJsonExport, onBuildCsvExport)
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
                            onDismissRequest = { sampleDropdownExpanded = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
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
}

/**
 * Interactive theme preview card showing each theme's real logo, authentic palette, mini swatches,
 * typography feel, corner/jagged shape, border style, hard shadow, and paired default animation.
 */
@Composable
private fun ThemePreviewCard(
    cyberAccent: String,
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    val cyber = com.antigravity.ironlog.ui.theme.cyberScheme(cyberAccent)
    val (bg, cardBg, textCol, mutedCol, borderCol, swatches, shape, fontFam, hardShadow) = when (mode) {
        ThemeMode.CYBERPUNK -> ThemePreviewSpec(
            bg = cyber.background,
            cardBg = cyber.surfaceContainer,
            text = cyber.primary,
            muted = cyber.onSurfaceVariant,
            border = if (selected) cyber.primary else cyber.outline,
            swatches = listOf(cyber.primary, cyber.secondary, cyber.outline, cyber.surfaceContainerHigh),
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
            hardShadowDp = 2.5.dp
        )
        ThemeMode.FORGE -> ThemePreviewSpec(
            bg = Color(0xFF0D1115), cardBg = Color(0xFF202830),
            text = Color(0xFFFFB45C), muted = Color(0xFFB4C0CA),
            border = if (selected) Color(0xFFFFB45C) else Color(0xFFA56D46),
            swatches = listOf(Color(0xFF303A43), Color(0xFFA56D46), Color(0xFFFF8956), Color(0xFFFFB45C)),
            shape = CutCornerShape(8.dp), fontFamily = FontFamily.Monospace, hardShadowDp = 0.dp
        )
        ThemeMode.ABYSSAL_METAL -> ThemePreviewSpec(
            bg = Color(0xFF0A0606),
            cardBg = Color(0xFF1C1311),
            text = Color(0xFFFF5500),
            muted = Color(0xFFB4A49C),
            border = if (selected) Color(0xFFFF5500) else Color(0xFF563429),
            swatches = listOf(Color(0xFF0E0908), Color(0xFFB41400), Color(0xFFFF5500), Color(0xFFFFB703)),
            shape = JaggedMetalCardShape,
            fontFamily = FontFamily.Serif,
            hardShadowDp = 0.dp
        )
    }

    val borderWidth = if (mode == ThemeMode.PASTEL_POP || selected) 2.dp else 1.5.dp
    val shadowMod = if (hardShadow > 0.dp) {
        Modifier
            .padding(end = hardShadow, bottom = hardShadow)
            .hardOffsetShadow(
                shape = shape,
                offset = hardShadow,
                color = if (mode == ThemeMode.PASTEL_POP) Color(0xFF4A1936) else Color(0xFF470800)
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(cardBg)
                .border(1.dp, borderCol.copy(alpha = if (mode == ThemeMode.PASTEL_POP) 1f else 0.6f), shape)
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Image(
                painter = painterResource(id = logoResForTheme(mode)),
                contentDescription = "${mode.label} logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(shape)
                    .border(1.5.dp, borderCol, shape)
            )
            Column(modifier = Modifier.weight(1f)) {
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
                                ThemeMode.FORGE, ThemeMode.ABYSSAL_METAL -> mode.label.uppercase()
                                ThemeMode.CYBERPUNK -> "${mode.label.uppercase()} //"
                            },
                            fontFamily = fontFam,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            letterSpacing = if (mode == ThemeMode.PASTEL_POP) 0.2.sp else 1.1.sp,
                            color = textCol,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selected) {
                            Spacer(Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Active theme",
                                tint = textCol,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        swatches.forEach { sw ->
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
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
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (mode == ThemeMode.CYBERPUNK && cyberAccent == "White") "White • Light mode" else mode.tagline,
                    fontFamily = fontFam,
                    fontSize = 11.sp,
                    color = mutedCol,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Default: ${mode.defaultAnimation.label}",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = textCol.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
