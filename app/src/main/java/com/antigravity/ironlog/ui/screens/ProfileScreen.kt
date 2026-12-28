package com.antigravity.ironlog.ui.screens

import androidx.compose.runtime.collectAsState
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.antigravity.ironlog.util.StrengthAnalytics
import com.antigravity.ironlog.util.LiftingMath
import com.antigravity.ironlog.data.local.WorkoutWithSets
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.antigravity.ironlog.data.local.BodyMeasurementEntity
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.local.WeightLogEntity
import com.antigravity.ironlog.data.model.CalorieGoalMode
import com.antigravity.ironlog.data.model.ThemeMode
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.ui.components.CyberCard
import com.antigravity.ironlog.ui.components.CyberChipShape
import com.antigravity.ironlog.ui.theme.accentInk
import com.antigravity.ironlog.ui.theme.CyberColors
import com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens
import com.antigravity.ironlog.util.AchievementItem
import com.antigravity.ironlog.util.AchievementsOverview
import com.antigravity.ironlog.util.StatsCalculator
import com.antigravity.ironlog.data.local.ExerciseSetEntity
import kotlin.math.roundToInt

internal fun weightSnapshot(entries: List<Pair<Long, Double>>, now: Long): Pair<Double?,Double?> {
    val valid = entries.filter { it.first in 1..now && it.second.isFinite() && it.second > 0 }
    val last = valid.maxByOrNull { it.first } ?: return null to null
    val day = 86400000L
    val then = last.first - 30 * day
    val base = valid.minByOrNull { kotlin.math.abs(it.first - then) }
        ?.takeIf { kotlin.math.abs(it.first - then) <= 2 * day && now - last.first <= 2 * day }
    return last.second to base?.let { last.second - it.second }
}

internal fun combined(names: List<String>, kg: List<Double?>): Double? =
    if (names.size == 3 && names.map { StrengthAnalytics.competitionLift(StatsCalculator.profileKey(it)) }.filterNotNull().distinct().size == 3 &&
        kg.size == 3 && kg.all { it != null && it.isFinite() && it > 0 }) kg.filterNotNull().sum() else null

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    history: List<WorkoutWithSets>, onBody: () -> Unit, onHistory: () -> Unit,
    athleteName: String,
    measurements: List<BodyMeasurementEntity>,
    weightLogs: List<WeightLogEntity>,
    heaviestSets: Map<String, ExerciseSetEntity>,
    exerciseCatalog: List<ExerciseCatalogEntity>,
    achievements: AchievementsOverview,
    pinnedLiftNames: List<String>,
    pinnedAchievementIds: List<String>,
    weightUnit: WeightUnit,
    calorieGoalMode: CalorieGoalMode,
    totalWorkouts: Int,
    onUpdateAthleteName: (String) -> Unit,
    onUpdateManualBodyFat: (Double) -> Unit,
    onUpdatePinnedLifts: (List<String>) -> Unit,
    onUpdatePinnedAchievements: (List<String>) -> Unit,
) {
    val tokens = LocalRpeThemeTokens.current
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showEditBfDialog by remember { mutableStateOf(false) }
    var editLiftIndex by remember { mutableStateOf<Int?>(null) }
    var showEditTrophiesDialog by remember { mutableStateOf(false) }

    val latestBio = measurements.firstOrNull()
    val (currentWeightKg, change) = remember(weightLogs, measurements) {
        weightSnapshot(weightLogs.map { it.recordedAtEpochMs to it.weightKg } +
            measurements.map { it.recordedAtEpochMs to it.weightKg }, System.currentTimeMillis())
    }
    val currentBfPct = latestBio?.estimatedBodyFatPct?.takeIf { it.isFinite() && it > 0 }
    val equipment by LocalGym.current.equipment.collectAsState()
    val formula = equipment.formula
    val maxes by rememberResult<Map<String,Double>>(emptyMap(), history, formula) { StrengthAnalytics.currentMaxes(history, formula) }
    val dots = currentWeightKg?.takeIf { maxes.size == 3 }?.let { StrengthAnalytics.dots(maxes.values.sum(), it, equipment.female).roundToInt() }
    var account by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<Int?>(null) }
    var manage by remember { mutableStateOf(false) }

    val showcasedLifts = remember(pinnedLiftNames, heaviestSets) {
        pinnedLiftNames.take(3).map { label -> label to heaviestSets[StatsCalculator.profileKey(label)] }
    }

    // Resolve 3 featured achievements (user-chosen or auto top 3 unlocked by trophy rank)
    val showcasedTrophies = remember(pinnedAchievementIds, achievements.items) {
        val byId = achievements.items.associateBy { it.id }
        val chosen = pinnedAchievementIds.mapNotNull { byId[it] }.take(3)
        if (chosen.isNotEmpty()) {
            chosen
        } else {
            achievements.items
                .sortedWith(
                    compareByDescending<AchievementItem> { it.isUnlocked }
                        .thenByDescending { it.tier.rank }
                        .thenByDescending { it.progress }
                )
                .take(3)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 2. Current Weight / Height / BF Estimate (tap BF tile or pencil to manually edit BF%)
        item {
            CyberCard(accentColor = MaterialTheme.colorScheme.secondary) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "CURRENT BIO-STATS",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        onClick = { account = true },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit profile",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BioStatTile(
                        label = "WEIGHT", value = currentWeightKg?.let(weightUnit::format) ?: "—",
                        note = change?.let { (if (it > 0) "+" else "") + weightUnit.format(it) + " · 30d" },
                        accent = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1.12f), onClick = onBody)
                    BioStatTile("EST. FAT", currentBfPct?.let { "${(it*10).roundToInt()/10.0}%" } ?: "—",
                        MaterialTheme.colorScheme.primary, Modifier.weight(1f), onClick = { showEditBfDialog = true })
                    BioStatTile("EST. DOTS", dots?.toString() ?: "—", MaterialTheme.colorScheme.primary,
                        Modifier.weight(1f), onClick = onHistory)
                }
            }
        }

        // 3. Top 3 Lifts Showcase (default Bench / Squat / Deadlift — customizable!)
        item {
            CyberCard(accentColor = MaterialTheme.colorScheme.primary) {
                LiftGoals(pinnedLiftNames, heaviestSets, exerciseCatalog, weightUnit) { goals, period, editGoals ->
                    val accent = MaterialTheme.colorScheme.primary
                    val targets = showcasedLifts.map { (n, _) -> goals.firstOrNull { StatsCalculator.profileKey(it.name) == StatsCalculator.profileKey(n) } }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FitnessCenter, null, tint = accent)
                        Text("STRENGTH RECORDS", Modifier.weight(1f).padding(start = 8.dp), fontWeight = FontWeight.Bold)
                        IconButton({ manage = true }) { Icon(Icons.Rounded.Edit, "Edit lifts and goals", tint = accent) }
                    }
                    combined(pinnedLiftNames, showcasedLifts.map { it.second?.weightKg })?.let { total ->
                        Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(weightUnit.format(total), fontSize = 31.sp, fontWeight = FontWeight.Black, color = accent, fontFamily = FontFamily.Monospace)
                            Text("Combined best lifts")
                            combined(pinnedLiftNames, targets.map { it?.kg })?.let {
                                Text("of " + weightUnit.format(it) + " · " + weightUnit.format((it-total).coerceAtLeast(0.0)) + " left", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    showcasedLifts.forEachIndexed { idx, (label, pr) ->
                        val goal = targets[idx]
                        val best = pr?.let { weightUnit.format(it.weightKg) + " × " + it.reps } ?: "—"
                        val short = when (StatsCalculator.profileKey(label)) {
                            "bench press" -> "Bench Press"
                            "squat" -> "Squat"
                            "deadlift" -> "Deadlift"
                            else -> label
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(Modifier.fillMaxWidth().clickable { detail = idx }.padding(vertical = 9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(short, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                                goal?.let { Text("Goal: " + weightUnit.format(it.kg), color = accent, style = MaterialTheme.typography.bodyMedium) }
                            }
                            Text("Best: $best", style = MaterialTheme.typography.bodySmall)
                            if (goal != null && pr != null) ProgressLine(goal.progress(pr.weightKg))
                        }
                        if (detail == idx) ModalBottomSheet(onDismissRequest = { detail = null }) {
                            Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp)) {
                                Text(pr?.exerciseName ?: label, style = MaterialTheme.typography.titleLarge)
                                Text("Best: $best")
                                pr?.let { row ->
                                    row.completedAtEpochMs?.let { Text(java.text.DateFormat.getDateInstance().format(java.util.Date(it))) }
                                    LiftingMath.estimate(row, formula).takeIf { it > 0 }?.let { Text("Est. 1RM: " + weightUnit.format(it)) }
                                }
                                goal?.let { Text("Demonstrated weight · $period\n" + weightUnit.format(it.kg) + " · " +
                                    weightUnit.format((it.kg - (pr?.weightKg ?: 0.0)).coerceAtLeast(0.0)) + " left") }
                                TextButton({ detail = null; editGoals() }) { Text("Edit goal") }
                                TextButton({ detail = null; editLiftIndex = idx }) { Text("Replace featured exercise") }
                                Text("Recent history", fontWeight = FontWeight.Bold)
                                history.asSequence().mapNotNull { w ->
                                    w.completedSets.filter { StatsCalculator.profileKey(it.exerciseName) == StatsCalculator.profileKey(label) && !it.isWarmup }
                                        .maxByOrNull { it.weightKg }?.let { java.text.DateFormat.getDateInstance().format(java.util.Date(w.workout.startedAtEpochMs)) + " · " + weightUnit.format(it.weightKg) + " × " + it.reps }
                                }.take(5).forEach { Text(it) }
                                TextButton(onHistory) { Text("History") }
                            }
                        }
                    }
                    if (manage) ModalBottomSheet(onDismissRequest = { manage = false }) {
                        TextButton({ manage = false; editGoals() }) { Text("Lift goals · $period") }
                        showcasedLifts.forEachIndexed { i, row -> TextButton({ manage = false; editLiftIndex = i }) { Text("Replace " + row.first) } }
                    }
                    if (showcasedLifts.size < 3) {
                        TextButton(onClick = { editLiftIndex = showcasedLifts.size }) { Text("+ Add lift") }
                    }
                }
            }
        }

        // 4. Featured 3 Achievements Showcase (customizable!)
        item {
            CyberCard(accentColor = MaterialTheme.colorScheme.tertiary) {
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
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "TROPHY SHOWCASE (3)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        onClick = { showEditTrophiesDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit displayed trophies",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                showcasedTrophies.forEachIndexed { idx, trophy ->
                    if (idx > 0) {
                        Spacer(Modifier.height(8.dp))
                    }
                    val tierColor = accentInk(Color(trophy.tier.accentHex))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (trophy.isUnlocked) tierColor.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(10.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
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
                                        imageVector = if (trophy.isUnlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = if (trophy.isUnlocked) tierColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = trophy.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = trophy.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = tierColor.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = trophy.tier.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tierColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { trophy.progress },
                                color = tierColor,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }
            }
        }

    }

    if (account) ModalBottomSheet(onDismissRequest = { account = false }) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                    val avatarShape = tokens.cardShape
                    val avatarBorder = when (tokens.mode) {
                        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
                        ThemeMode.FORGE -> Color(0xFFFFB45C)
                        ThemeMode.ABYSSAL_METAL -> CyberColors.BloodGlow
                        ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary
                    }
                    ProfilePhoto(tokens.logoResId, avatarShape, avatarBorder)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = athleteName.ifBlank { "RPE 11 ATHLETE" },
                                fontFamily = tokens.headerFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp,
                                color = if (tokens.mode == ThemeMode.PASTEL_POP) CyberColors.PastelPlum else MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { showEditNameDialog = true }
                            )
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                onClick = { showEditNameDialog = true },
                                shape = tokens.chipShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit athlete name",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Phase: ${calorieGoalMode.label} • ${achievements.unlockedCount}/${achievements.totalCount} Trophies",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MiniTrophyStat("P", achievements.platinumCount, accentInk(CyberColors.PlatinumTrophy))
                            MiniTrophyStat("G", achievements.goldCount, accentInk(CyberColors.GoldTrophy))
                            MiniTrophyStat("S", achievements.silverCount, accentInk(CyberColors.SilverTrophy))
                            MiniTrophyStat("B", achievements.bronzeCount, accentInk(CyberColors.BronzeTrophy))
                        }
                    }
                }
            TextButton(onClick = { account = false; showEditBfDialog = true }) { Text("Edit body fat") }
            TextButton(onClick = onBody) { Text("Weight, height and measurements") }
        }
    }
    if (showEditNameDialog) {
        EditAthleteNameDialog(
            initialName = athleteName,
            onDismiss = { showEditNameDialog = false },
            onConfirm = { newName ->
                onUpdateAthleteName(newName)
                showEditNameDialog = false
            }
        )
    }

    if (showEditBfDialog) {
        EditBodyFatDialog(
            initialBfPct = currentBfPct,
            onDismiss = { showEditBfDialog = false },
            onConfirm = { newBf ->
                onUpdateManualBodyFat(newBf)
                showEditBfDialog = false
            }
        )
    }

    editLiftIndex?.let { index ->
        ReplaceLiftDialog(
            current = pinnedLiftNames.getOrNull(index),
            pinned = pinnedLiftNames,
            heaviestSets = heaviestSets,
            catalog = exerciseCatalog,
            onDismiss = { editLiftIndex = null },
            onChoose = { name ->
                val updated = pinnedLiftNames.take(3).toMutableList()
                if (index in updated.indices) updated[index] = name else updated.add(name)
                onUpdatePinnedLifts(updated)
                editLiftIndex = null
            }
        )
    }

    if (showEditTrophiesDialog) {
        SelectThreeAchievementsDialog(
            initialIds = showcasedTrophies.map { it.id },
            allItems = achievements.items,
            onDismiss = { showEditTrophiesDialog = false },
            onConfirm = { chosen ->
                onUpdatePinnedAchievements(chosen)
                showEditTrophiesDialog = false
            }
        )
    }
}

@Composable
private fun EditAthleteNameDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var nameInput by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Athlete Name") },
        text = {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { if (it.length <= 32) nameInput = it },
                label = { Text("Display Name") },
                placeholder = { Text("RPE 11 ATHLETE") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                enabled = nameInput.trim().isNotEmpty(),
                onClick = { onConfirm(nameInput.trim()) }
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditBodyFatDialog(
    initialBfPct: Double?,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var bfInput by remember {
        mutableStateOf(initialBfPct?.toString() ?: "")
    }
    val parsed = bfInput.toDoubleOrNull()
    val valid = parsed != null && parsed in 3.0..60.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit BF Estimate (%)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter your body fat percentage (3% – 60%). Daily calorie maintenance updates automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = bfInput,
                    onValueChange = { raw ->
                        bfInput = raw.filter { c -> c.isDigit() || c == '.' }
                    },
                    label = { Text("Body Fat (%)") },
                    placeholder = { Text("e.g. 14.5") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                onClick = { parsed?.let(onConfirm) }
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MiniTrophyStat(code: String, count: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "$code:$count",
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

@Composable
private fun BioStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    note: String? = null, onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
        ) {
            Text(
                text = value,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 16.sp,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            note?.let { Text(it, fontSize = 11.sp) }
        }
    }
}

@Composable
internal fun ReplaceLiftDialog(
    current: String?,
    pinned: List<String>,
    heaviestSets: Map<String, ExerciseSetEntity>,
    catalog: List<ExerciseCatalogEntity>,
    onDismiss: () -> Unit,
    onChoose: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val options by rememberResult<List<String>>(emptyList(), heaviestSets, catalog, pinned) {
        val taken = pinned.map(StatsCalculator::profileKey).toSet()
        (heaviestSets.values.map { it.exerciseName } + listOf("Bench Press", "Squat", "Deadlift") + catalog.map { it.name })
            .distinctBy(StatsCalculator::profileKey).filterNot { StatsCalculator.profileKey(it) in taken }
    }
    val filtered by rememberResult(emptyList<String>(), options, query) {
        val text = query.trim()
        if (text.isEmpty()) options else options.filter {
            com.antigravity.ironlog.util.ExerciseSearchEngine.matchesAllTokens(text, it)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (current == null) "Add lift" else "Replace $current") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Search lifts") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus)
                )
                androidx.compose.runtime.LaunchedEffect(focus) { focus.requestFocus() }
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    if (filtered.isEmpty() && query.isNotBlank()) item { Text("No matching lifts") }
                    items(filtered, key = { it }) { name ->
                        Text(name, style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth().clickable { onChoose(name) }.padding(vertical = 15.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SelectThreeAchievementsDialog(
    initialIds: List<String>,
    allItems: List<AchievementItem>,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    val selected = remember { mutableStateListOf<String>().apply { addAll(initialIds.take(3)) } }
    val sorted = remember(allItems) {
        allItems.sortedWith(
            compareByDescending<AchievementItem> { it.isUnlocked }
                .thenByDescending { it.tier.rank }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose 3 Showcase Trophies (${selected.size}/3)") },
        text = {
            LazyColumn(modifier = Modifier.height(300.dp)) {
                items(sorted, key = { it.id }) { item ->
                    val isPicked = item.id in selected
                    val tierColor = accentInk(Color(item.tier.accentHex))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (isPicked) selected.remove(item.id)
                                else if (selected.size < 3) selected.add(item.id)
                            }
                            .padding(vertical = 4.dp)
                    ) {
                        Checkbox(
                            checked = isPicked,
                            onCheckedChange = { checked ->
                                if (checked && selected.size < 3 && !isPicked) selected.add(item.id)
                                else if (!checked) selected.remove(item.id)
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${item.tier.label} • ${if (item.isUnlocked) "Unlocked" else "${(item.progress * 100).roundToInt()}%"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tierColor
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selected.isNotEmpty(),
                onClick = { onConfirm(selected.toList()) }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun ProgressLine(fraction: Float) {
    val progress by androidx.compose.animation.core.animateFloatAsState(fraction.coerceIn(0f, 1f), label = "Progress")
    Row(verticalAlignment = Alignment.CenterVertically) {
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.weight(1f).height(4.dp))
        Text(if (fraction >= 1f) "✓ 100%" else "${(fraction*100).roundToInt().coerceAtMost(99)}%", Modifier.padding(start=10.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
    }
}
