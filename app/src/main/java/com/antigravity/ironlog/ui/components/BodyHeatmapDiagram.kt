package com.antigravity.ironlog.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.model.BodyHeatmapRegion
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.ui.theme.CyberColors
import com.antigravity.ironlog.util.WeeklyMuscleRecord

private data class HitBox(
    val region: BodyHeatmapRegion,
    val rect: Rect
)

/**
 * Clean Da Vinci / Vitruvian Man inspired anatomical Front & Back body diagram.
 * Framed by minimalist Vitruvian circle + square geometry with curved anatomical paths.
 * Heavy compound lifts (Squat, Deadlift, OHP, Rows) automatically credit Abs & Core.
 */
private fun displaySets(value: Double) = java.math.BigDecimal.valueOf(value)
    .setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

@Composable
fun WeeklyBodyHeatmapCard(
    weeklyRecords: List<WeeklyMuscleRecord>,
    exerciseCatalog: List<ExerciseCatalogEntity>,
    onInspectExercise: (ExerciseCatalogEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var weekIndex by remember(weeklyRecords.size) { mutableIntStateOf(0) }
    val safeIndex = weekIndex.coerceIn(0, (weeklyRecords.size - 1).coerceAtLeast(0))
    val currentRecord = weeklyRecords.getOrNull(safeIndex)
    var selectedRegion by remember { mutableStateOf<BodyHeatmapRegion?>(null) }

    val primaryAccent = MaterialTheme.colorScheme.primary
    val secondaryAccent = MaterialTheme.colorScheme.secondary
    val tertiaryAccent = MaterialTheme.colorScheme.tertiary
    val dimFill = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.35f)
    val sketchLine = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    val geometryLine = MaterialTheme.colorScheme.outline.copy(alpha = 0.32f)

    CyberCard(accentColor = primaryAccent, modifier = modifier) {
        Text(
            text = "MUSCLE HEATMAP // ANATOMY",
            style = MaterialTheme.typography.labelLarge,
            color = primaryAccent
        )
        Text(
            text = "Includes compound core bracing credit • tap any muscle for exercises",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(10.dp))

        // Week Switcher Bar
        if (currentRecord != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    IconButton(
                        enabled = safeIndex < weeklyRecords.lastIndex,
                        onClick = { weekIndex = (safeIndex + 1).coerceAtMost(weeklyRecords.lastIndex) }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous week",
                            tint = if (safeIndex < weeklyRecords.lastIndex) {
                                primaryAccent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            }
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = currentRecord.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${currentRecord.workoutCount} workouts • ${displaySets(currentRecord.setsByRegion.values.sum())} effective muscle sets",
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryAccent
                        )
                    }

                    IconButton(
                        enabled = safeIndex > 0,
                        onClick = { weekIndex = (safeIndex - 1).coerceAtLeast(0) }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Next week",
                            tint = if (safeIndex > 0) {
                                primaryAccent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "ANTERIOR (FRONT)",
                style = MaterialTheme.typography.labelSmall,
                color = primaryAccent,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "POSTERIOR (BACK)",
                style = MaterialTheme.typography.labelSmall,
                color = secondaryAccent,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(4.dp))

        var hitBoxes by remember { mutableStateOf<List<HitBox>>(emptyList()) }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .pointerInput(currentRecord) {
                    detectTapGestures { tapOffset ->
                        val hit = hitBoxes.lastOrNull { it.rect.contains(tapOffset) }
                        if (hit != null) {
                            selectedRegion = if (selectedRegion == hit.region) null else hit.region
                        }
                    }
                }
        ) {
            val boxes = mutableListOf<HitBox>()
            val halfW = size.width / 2f
            val h = size.height

            fun fillColorFor(region: BodyHeatmapRegion): Color {
                val intensity = currentRecord?.heatIntensity(region) ?: 0f
                return when {
                    intensity <= 0f -> dimFill
                    intensity < 0.45f -> primaryAccent.copy(alpha = 0.28f)
                    intensity < 0.80f -> primaryAccent.copy(alpha = 0.62f)
                    else -> primaryAccent.copy(alpha = 0.92f)
                }
            }

            drawVitruvianFigure(
                centerX = halfW * 0.5f,
                figureHeight = h,
                isFront = true,
                sketchLine = sketchLine,
                geometryLine = geometryLine,
                selectedRegion = selectedRegion,
                selectedStroke = tertiaryAccent,
                fillColorFor = ::fillColorFor,
                hitBoxes = boxes
            )

            drawVitruvianFigure(
                centerX = halfW * 1.5f,
                figureHeight = h,
                isFront = false,
                sketchLine = sketchLine,
                geometryLine = geometryLine,
                selectedRegion = selectedRegion,
                selectedStroke = tertiaryAccent,
                fillColorFor = ::fillColorFor,
                hitBoxes = boxes
            )

            hitBoxes = boxes
        }

        Spacer(Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth()
        ) {
            HeatLegendDot("Missed (0)", dimFill)
            HeatLegendDot("Light (1–4)", primaryAccent.copy(alpha = 0.30f))
            HeatLegendDot("Solid (5–9)", primaryAccent.copy(alpha = 0.64f))
            HeatLegendDot("Peak (10+)", primaryAccent)
        }

        Spacer(Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            BodyHeatmapRegion.entries.forEach { region ->
                val sets = currentRecord?.setsByRegion?.get(region) ?: 0.0
                FilterChip(
                    selected = selectedRegion == region,
                    onClick = { selectedRegion = if (selectedRegion == region) null else region },
                    label = { Text("${region.displayName} (${displaySets(sets)})", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        selectedRegion?.let { region ->
            val setsHit = currentRecord?.setsByRegion?.get(region) ?: 0.0
            val performed = currentRecord?.exercisesByRegion?.get(region).orEmpty()
            val performedLower = performed.map { it.lowercase() }.toSet()

            val suggestedExercises = remember(region, exerciseCatalog, performedLower) {
                exerciseCatalog
                    .filter { ex ->
                        val regions = BodyHeatmapRegion.classify(
                            exerciseName = ex.name,
                            primaryMuscle = ex.primaryMuscle,
                            muscleGroup = MuscleGroup.fromNameOrDefault(ex.muscleGroup)
                        )
                        region in regions && ex.name.lowercase() !in performedLower
                    }
                    .sortedByDescending { it.instructions.isNotEmpty() }
                    .take(6)
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(10.dp))

            val statusText = when {
                setsHit == 0.0 -> "MISSED THIS WEEK — attack this muscle next session"
                setsHit < 6 -> "LOW VOLUME (${displaySets(setsHit)} sets) — add 1–2 movements"
                setsHit < 12 -> "SOLID WORK (${displaySets(setsHit)} sets)"
                else -> "PEAK STIMULUS (${displaySets(setsHit)} sets)"
            }

            Text(
                text = "${region.displayName.uppercase()} // $statusText",
                style = MaterialTheme.typography.labelMedium,
                color = if (setsHit == 0.0) secondaryAccent else CyberColors.AcidMint
            )

            if (performed.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Stimulated by: ${performed.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "EXERCISES TO HIT ${region.displayName.uppercase()} HARDER:",
                style = MaterialTheme.typography.labelSmall,
                color = primaryAccent
            )
            Spacer(Modifier.height(6.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestedExercises.forEach { ex ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, primaryAccent.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                            .clickable { onInspectExercise(ex) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FitnessCenter,
                                    contentDescription = null,
                                    tint = primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = ex.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${ex.equipment} • tap for cues & rep range",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
                .border(0.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Computes per-region muscle activation intensity (0.0..1.0) for a single exercise,
 * combining primary target regions, secondary muscles from the exercise DB, and
 * heavy compound Abs & Core bracing credit.
 */
fun computeExerciseActivationMap(
    exerciseName: String,
    primaryMuscle: String = "",
    secondaryMuscles: String = "",
    muscleGroup: MuscleGroup = MuscleGroup.inferFromExerciseName(exerciseName)
): Map<BodyHeatmapRegion, Float> {
    val map = LinkedHashMap<BodyHeatmapRegion, Float>()
    val weighted = BodyHeatmapRegion.classifyWeighted(exerciseName, primaryMuscle, muscleGroup)
    weighted.forEach { (region, weight) ->
        val pct = weight.toFloat().coerceIn(0.25f, 1.0f)
        map[region] = maxOf(map[region] ?: 0f, pct)
    }

    // Parse secondary muscles comma-separated list (e.g. "Shoulders, Triceps, Glutes")
    // Major movers act as true synergists (65%); calves/forearms/neck/core-assist default to stabilizers (42%).
    secondaryMuscles.split(",")
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .forEach { sec ->
            val secRegions: List<Pair<BodyHeatmapRegion, Float>> = when {
                sec.contains("chest") -> listOf(BodyHeatmapRegion.CHEST to 0.65f)
                sec.contains("shoulder") -> listOf(BodyHeatmapRegion.SHOULDERS to 0.65f)
                sec.contains("bicep") -> listOf(BodyHeatmapRegion.BICEPS to 0.65f)
                sec.contains("forearm") -> listOf(BodyHeatmapRegion.BICEPS to 0.42f)
                sec.contains("tricep") -> listOf(BodyHeatmapRegion.TRICEPS to 0.65f)
                sec.contains("trap") -> listOf(BodyHeatmapRegion.UPPER_BACK to 0.65f)
                sec.contains("neck") -> listOf(BodyHeatmapRegion.UPPER_BACK to 0.42f)
                sec.contains("lat") || sec.contains("middle back") || sec.contains("lower back") ->
                    listOf(BodyHeatmapRegion.LATS to 0.65f)
                sec.contains("quad") -> listOf(BodyHeatmapRegion.QUADS to 0.65f)
                sec.contains("hamstring") || sec.contains("glute") -> listOf(BodyHeatmapRegion.GLUTES_HAMS to 0.68f)
                sec.contains("calf") || sec.contains("calves") -> listOf(BodyHeatmapRegion.CALVES to 0.42f)
                sec.contains("abdom") || sec.contains("core") -> listOf(BodyHeatmapRegion.ABS to 0.48f)
                else -> emptyList()
            }
            secRegions.forEach { (r, w) ->
                map[r] = maxOf(map[r] ?: 0f, w)
            }
        }
    return map
}

/**
 * Compact Da Vinci Vitruvian muscle activation visual for a single exercise,
 * showing Primary (80-100%) vs Secondary/Stabilizer (40-75%) muscle activation.
 */
@Composable
fun ExerciseMuscleActivationVisual(
    exerciseName: String,
    primaryMuscle: String,
    secondaryMuscles: String,
    muscleGroup: MuscleGroup,
    modifier: Modifier = Modifier
) {
    val activationMap = remember(exerciseName, primaryMuscle, secondaryMuscles, muscleGroup) {
        computeExerciseActivationMap(exerciseName, primaryMuscle, secondaryMuscles, muscleGroup)
    }
    val sortedActivations = remember(activationMap) {
        activationMap.entries.sortedByDescending { it.value }
    }

    val primaryAccent = MaterialTheme.colorScheme.primary
    val secondaryAccent = MaterialTheme.colorScheme.secondary
    val tertiaryAccent = MaterialTheme.colorScheme.tertiary
    val dimFill = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.30f)
    val sketchLine = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    val geometryLine = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "FRONT",
                style = MaterialTheme.typography.labelSmall,
                color = primaryAccent,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "BACK",
                style = MaterialTheme.typography.labelSmall,
                color = secondaryAccent,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(4.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        ) {
            val halfW = size.width / 2f
            val h = size.height
            val dummyBoxes = mutableListOf<HitBox>()

            fun fillFor(region: BodyHeatmapRegion): Color {
                val level = activationMap[region] ?: 0f
                return when {
                    level <= 0f -> dimFill
                    level >= 0.85f -> primaryAccent.copy(alpha = 0.92f)
                    level >= 0.55f -> secondaryAccent.copy(alpha = 0.72f)
                    else -> tertiaryAccent.copy(alpha = 0.52f)
                }
            }

            drawVitruvianFigure(
                centerX = halfW * 0.5f,
                figureHeight = h,
                isFront = true,
                sketchLine = sketchLine,
                geometryLine = geometryLine,
                selectedRegion = null,
                selectedStroke = tertiaryAccent,
                fillColorFor = ::fillFor,
                hitBoxes = dummyBoxes
            )
            drawVitruvianFigure(
                centerX = halfW * 1.5f,
                figureHeight = h,
                isFront = false,
                sketchLine = sketchLine,
                geometryLine = geometryLine,
                selectedRegion = null,
                selectedStroke = tertiaryAccent,
                fillColorFor = ::fillFor,
                hitBoxes = dummyBoxes
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth()
        ) {
            HeatLegendDot("Primary", primaryAccent)
            HeatLegendDot("Synergist", secondaryAccent.copy(alpha = 0.8f))
            HeatLegendDot("Stabilizer", tertiaryAccent.copy(alpha = 0.7f))
        }

        if (sortedActivations.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                sortedActivations.forEach { (region, level) ->
                    val pct = (level * 100f).toInt()
                    val role = when {
                        level >= 0.85f -> "Primary"
                        level >= 0.55f -> "Synergist"
                        else -> "Stabilizer"
                    }
                    val barColor = when {
                        level >= 0.85f -> primaryAccent
                        level >= 0.55f -> secondaryAccent
                        else -> tertiaryAccent
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${region.displayName} ($role)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelSmall,
                                color = barColor
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(level.coerceIn(0.05f, 1f))
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(barColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean, detailed medical-illustration anatomical Front & Back body diagram.
 * Features contoured silhouette (head, ears, neck, hands, feet) and finely separated muscle groups
 * with smooth Bézier curves and internal anatomical definition lines.
 */
private fun DrawScope.drawVitruvianFigure(
    centerX: Float,
    figureHeight: Float,
    isFront: Boolean,
    sketchLine: Color,
    @Suppress("UNUSED_PARAMETER") geometryLine: Color,
    selectedRegion: BodyHeatmapRegion?,
    selectedStroke: Color,
    fillColorFor: (BodyHeatmapRegion) -> Color,
    hitBoxes: MutableList<HitBox>
) {
    val u = figureHeight / 100f
    val outlineStroke = Stroke(width = 1.05.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val detailStroke = Stroke(width = 0.72.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val selStroke = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val detailColor = sketchLine.copy(alpha = 0.58f)
    val baseFill = sketchLine.copy(alpha = 0.05f)

    fun p(dx: Float, y: Float) = Offset(centerX + dx * u, y * u)

    fun drawMusclePath(
        region: BodyHeatmapRegion,
        path: Path,
        bounds: Rect
    ) {
        hitBoxes.add(HitBox(region, bounds))
        val isSel = selectedRegion == region
        drawPath(path = path, color = fillColorFor(region))
        drawPath(
            path = path,
            color = if (isSel) selectedStroke else sketchLine,
            style = if (isSel) selStroke else outlineStroke
        )
    }

    // --- 1. Head with Ears & Contoured Neck ---
    val headPath = Path().apply {
        moveTo(centerX, 3.0f * u)
        cubicTo(centerX + 4.4f * u, 3.0f * u, centerX + 4.6f * u, 7.6f * u, centerX + 4.2f * u, 10.6f * u)
        // Right ear
        cubicTo(centerX + 5.1f * u, 10.4f * u, centerX + 5.0f * u, 12.8f * u, centerX + 4.0f * u, 12.8f * u)
        // Jaw to chin
        cubicTo(centerX + 3.4f * u, 15.2f * u, centerX + 1.6f * u, 16.4f * u, centerX, 16.4f * u)
        cubicTo(centerX - 1.6f * u, 16.4f * u, centerX - 3.4f * u, 15.2f * u, centerX - 4.0f * u, 12.8f * u)
        // Left ear
        cubicTo(centerX - 5.0f * u, 12.8f * u, centerX - 5.1f * u, 10.4f * u, centerX - 4.2f * u, 10.6f * u)
        cubicTo(centerX - 4.6f * u, 7.6f * u, centerX - 4.4f * u, 3.0f * u, centerX, 3.0f * u)
        close()
    }
    drawPath(headPath, color = baseFill)
    drawPath(headPath, color = sketchLine, style = outlineStroke)

    // Neck & collar contour
    val neckPath = Path().apply {
        moveTo(centerX - 2.6f * u, 14.8f * u)
        cubicTo(centerX - 2.6f * u, 17.5f * u, centerX - 4.8f * u, 19.0f * u, centerX - 8.4f * u, 20.0f * u)
        lineTo(centerX + 8.4f * u, 20.0f * u)
        cubicTo(centerX + 4.8f * u, 19.0f * u, centerX + 2.6f * u, 17.5f * u, centerX + 2.6f * u, 14.8f * u)
        close()
    }
    drawPath(neckPath, color = baseFill)
    drawPath(neckPath, color = sketchLine, style = outlineStroke)
    if (isFront) {
        // Sternocleidomastoid & clavicle lines
        for (side in listOf(-1f, 1f)) {
            drawPath(
                Path().apply {
                    moveTo(centerX + side * 2.2f * u, 15.4f * u)
                    quadraticTo(centerX + side * 1.6f * u, 18.2f * u, centerX + side * 0.6f * u, 20.0f * u)
                },
                color = detailColor,
                style = detailStroke
            )
            drawPath(
                Path().apply {
                    moveTo(centerX + side * 0.7f * u, 20.0f * u)
                    quadraticTo(centerX + side * 4.5f * u, 19.3f * u, centerX + side * 8.6f * u, 20.3f * u)
                },
                color = detailColor,
                style = detailStroke
            )
        }
    }

    // --- 2. Forearms & Five-Fingered Hands (clean anatomical linework) ---
    for (side in listOf(-1f, 1f)) {
        val forearmPath = Path().apply {
            moveTo(centerX + side * 15.8f * u, 37.2f * u)
            cubicTo(
                centerX + side * 18.5f * u, 41.2f * u,
                centerX + side * 20.4f * u, 46.2f * u,
                centerX + side * 22.0f * u, 50.6f * u
            )
            // Thumb + palm + fingers
            lineTo(centerX + side * 24.4f * u, 53.6f * u)
            lineTo(centerX + side * 23.6f * u, 54.4f * u)
            lineTo(centerX + side * 22.2f * u, 53.0f * u)
            lineTo(centerX + side * 22.6f * u, 57.2f * u)
            lineTo(centerX + side * 21.6f * u, 57.6f * u)
            lineTo(centerX + side * 21.0f * u, 58.6f * u)
            lineTo(centerX + side * 19.9f * u, 58.2f * u)
            lineTo(centerX + side * 19.2f * u, 57.0f * u)
            lineTo(centerX + side * 19.4f * u, 51.4f * u)
            cubicTo(
                centerX + side * 17.6f * u, 46.6f * u,
                centerX + side * 15.2f * u, 42.6f * u,
                centerX + side * 13.0f * u, 38.6f * u
            )
            close()
        }
        drawPath(forearmPath, color = baseFill)
        drawPath(forearmPath, color = sketchLine, style = outlineStroke)
        // Forearm muscle lines (brachioradialis / flexors)
        drawPath(
            Path().apply {
                moveTo(centerX + side * 14.8f * u, 38.0f * u)
                quadraticTo(centerX + side * 17.8f * u, 43.2f * u, centerX + side * 20.6f * u, 50.6f * u)
            },
            color = detailColor,
            style = detailStroke
        )
        drawPath(
            Path().apply {
                moveTo(centerX + side * 13.9f * u, 38.6f * u)
                quadraticTo(centerX + side * 16.4f * u, 44.0f * u, centerX + side * 19.8f * u, 50.8f * u)
            },
            color = detailColor,
            style = detailStroke
        )
    }

    // --- 3. Ankles & Feet ---
    for (side in listOf(-1f, 1f)) {
        val footPath = Path().apply {
            moveTo(centerX + side * 3.6f * u, 91.2f * u)
            lineTo(centerX + side * 6.0f * u, 91.2f * u)
            cubicTo(
                centerX + side * 7.4f * u, 93.4f * u,
                centerX + side * 8.6f * u, 95.4f * u,
                centerX + side * 8.2f * u, 96.4f * u
            )
            lineTo(centerX + side * 3.0f * u, 96.4f * u)
            cubicTo(
                centerX + side * 2.8f * u, 94.6f * u,
                centerX + side * 3.4f * u, 93.0f * u,
                centerX + side * 3.6f * u, 91.2f * u
            )
            close()
        }
        drawPath(footPath, color = baseFill)
        drawPath(footPath, color = sketchLine, style = outlineStroke)
    }

    if (isFront) {
        // --- ANTERIOR (FRONT) ---

        // Upper Trapezius slopes (front visibility)
        for (side in listOf(-1f, 1f)) {
            val trapFront = Path().apply {
                moveTo(centerX + side * 2.8f * u, 16.6f * u)
                quadraticTo(centerX + side * 5.6f * u, 18.8f * u, centerX + side * 9.0f * u, 20.0f * u)
                lineTo(centerX + side * 3.6f * u, 20.3f * u)
                close()
            }
            val minX = minOf(centerX + side * 2.8f * u, centerX + side * 9.0f * u)
            val maxX = maxOf(centerX + side * 2.8f * u, centerX + side * 9.0f * u)
            drawMusclePath(BodyHeatmapRegion.UPPER_BACK, trapFront, Rect(minX, 16.5f * u, maxX, 20.4f * u))
        }

        // Deltoids (sculpted rounded shoulder caps)
        for (side in listOf(-1f, 1f)) {
            val delt = Path().apply {
                moveTo(centerX + side * 8.4f * u, 20.0f * u)
                cubicTo(
                    centerX + side * 13.2f * u, 19.6f * u,
                    centerX + side * 15.6f * u, 22.8f * u,
                    centerX + side * 15.0f * u, 28.0f * u
                )
                quadraticTo(
                    centerX + side * 12.4f * u, 29.0f * u,
                    centerX + side * 10.2f * u, 27.6f * u
                )
                quadraticTo(
                    centerX + side * 9.8f * u, 23.8f * u,
                    centerX + side * 8.4f * u, 20.0f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 8.4f * u, centerX + side * 15.6f * u)
            val maxX = maxOf(centerX + side * 8.4f * u, centerX + side * 15.6f * u)
            drawMusclePath(BodyHeatmapRegion.SHOULDERS, delt, Rect(minX, 19.6f * u, maxX, 28.8f * u))
            // Anterior/lateral delt head separation
            drawPath(
                Path().apply {
                    moveTo(centerX + side * 11.4f * u, 20.6f * u)
                    quadraticTo(centerX + side * 13.4f * u, 23.6f * u, centerX + side * 13.2f * u, 27.8f * u)
                },
                color = detailColor,
                style = detailStroke
            )
        }

        // Pectorals (sculpted left & right pecs with clean sternal split)
        for (side in listOf(-1f, 1f)) {
            val pec = Path().apply {
                moveTo(centerX + side * 0.4f * u, 20.8f * u)
                cubicTo(
                    centerX + side * 4.4f * u, 20.4f * u,
                    centerX + side * 7.8f * u, 20.4f * u,
                    centerX + side * 9.8f * u, 22.6f * u
                )
                cubicTo(
                    centerX + side * 10.6f * u, 25.4f * u,
                    centerX + side * 10.0f * u, 28.8f * u,
                    centerX + side * 8.4f * u, 29.8f * u
                )
                cubicTo(
                    centerX + side * 5.2f * u, 30.8f * u,
                    centerX + side * 1.4f * u, 30.4f * u,
                    centerX + side * 0.4f * u, 28.8f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 0.4f * u, centerX + side * 10.4f * u)
            val maxX = maxOf(centerX + side * 0.4f * u, centerX + side * 10.4f * u)
            drawMusclePath(BodyHeatmapRegion.CHEST, pec, Rect(minX, 20.2f * u, maxX, 30.8f * u))
        }

        // Biceps & Brachialis
        for (side in listOf(-1f, 1f)) {
            val bi = Path().apply {
                moveTo(centerX + side * 10.2f * u, 27.6f * u)
                lineTo(centerX + side * 15.0f * u, 28.0f * u)
                cubicTo(
                    centerX + side * 16.6f * u, 31.6f * u,
                    centerX + side * 16.8f * u, 34.8f * u,
                    centerX + side * 15.8f * u, 37.4f * u
                )
                lineTo(centerX + side * 13.0f * u, 38.6f * u)
                cubicTo(
                    centerX + side * 11.4f * u, 35.0f * u,
                    centerX + side * 10.4f * u, 31.4f * u,
                    centerX + side * 10.2f * u, 27.6f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 10.2f * u, centerX + side * 16.6f * u)
            val maxX = maxOf(centerX + side * 10.2f * u, centerX + side * 16.6f * u)
            drawMusclePath(BodyHeatmapRegion.BICEPS, bi, Rect(minX, 27.6f * u, maxX, 38.6f * u))
            // Biceps long/short head line
            drawPath(
                Path().apply {
                    moveTo(centerX + side * 12.8f * u, 28.4f * u)
                    quadraticTo(centerX + side * 14.4f * u, 33.2f * u, centerX + side * 14.4f * u, 37.6f * u)
                },
                color = detailColor,
                style = detailStroke
            )
        }

        // Abs, Serratus & Obliques (contoured torso with distinct 6-pack blocks)
        val absPath = Path().apply {
            moveTo(centerX - 8.4f * u, 29.8f * u)
            quadraticTo(centerX, 30.8f * u, centerX + 8.4f * u, 29.8f * u)
            cubicTo(centerX + 7.4f * u, 35.8f * u, centerX + 7.2f * u, 41.2f * u, centerX + 8.0f * u, 46.8f * u)
            cubicTo(centerX + 5.0f * u, 49.4f * u, centerX + 1.8f * u, 51.6f * u, centerX, 52.0f * u)
            cubicTo(centerX - 1.8f * u, 51.6f * u, centerX - 5.0f * u, 49.4f * u, centerX - 8.0f * u, 46.8f * u)
            cubicTo(centerX - 7.2f * u, 41.2f * u, centerX - 7.4f * u, 35.8f * u, centerX - 8.4f * u, 29.8f * u)
            close()
        }
        drawMusclePath(
            BodyHeatmapRegion.ABS,
            absPath,
            Rect(centerX - 8.6f * u, 29.6f * u, centerX + 8.6f * u, 52.0f * u)
        )
        // Rectus abdominis 6-pack & obliques definition
        drawLine(detailColor, p(0f, 30.6f), p(0f, 49.8f), 0.75.dp.toPx())
        for (side in listOf(-1f, 1f)) {
            drawPath(
                Path().apply {
                    moveTo(centerX + side * 4.2f * u, 30.8f * u)
                    cubicTo(
                        centerX + side * 4.5f * u, 37.0f * u,
                        centerX + side * 4.2f * u, 43.2f * u,
                        centerX + side * 2.4f * u, 49.8f * u
                    )
                },
                color = detailColor,
                style = detailStroke
            )
            // Horizontal ab segments & serratus ribs
            listOf(34.8f, 39.2f, 43.4f).forEach { y ->
                drawLine(detailColor, p(side * 0.5f, y), p(side * 4.0f, y - 0.3f), 0.7.dp.toPx())
            }
            listOf(32.8f, 35.6f, 38.4f).forEach { y ->
                drawLine(detailColor, p(side * 5.0f, y), p(side * 7.4f, y - 1.0f), 0.65.dp.toPx())
            }
        }

        // Quadriceps (sculpted thighs with rectus femoris, vastus lateralis & medialis lines)
        for (side in listOf(-1f, 1f)) {
            val quad = Path().apply {
                moveTo(centerX + side * 0.6f * u, 51.8f * u)
                lineTo(centerX + side * 8.0f * u, 46.8f * u)
                cubicTo(
                    centerX + side * 10.6f * u, 53.0f * u,
                    centerX + side * 10.0f * u, 62.5f * u,
                    centerX + side * 7.6f * u, 70.6f * u
                )
                quadraticTo(
                    centerX + side * 5.0f * u, 72.2f * u,
                    centerX + side * 2.6f * u, 70.6f * u
                )
                cubicTo(
                    centerX + side * 1.4f * u, 63.0f * u,
                    centerX + side * 0.7f * u, 57.0f * u,
                    centerX + side * 0.6f * u, 51.8f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 0.6f * u, centerX + side * 10.6f * u)
            val maxX = maxOf(centerX + side * 0.6f * u, centerX + side * 10.6f * u)
            drawMusclePath(BodyHeatmapRegion.QUADS, quad, Rect(minX, 46.8f * u, maxX, 72.0f * u))
            // Rectus femoris & vastus separation curves
            drawPath(
                Path().apply {
                    moveTo(centerX + side * 6.8f * u, 49.0f * u)
                    cubicTo(centerX + side * 7.8f * u, 56.5f * u, centerX + side * 7.2f * u, 63.8f * u, centerX + side * 5.6f * u, 69.2f * u)
                },
                color = detailColor,
                style = detailStroke
            )
            drawPath(
                Path().apply {
                    moveTo(centerX + side * 5.2f * u, 50.0f * u)
                    cubicTo(centerX + side * 4.0f * u, 57.0f * u, centerX + side * 3.6f * u, 63.5f * u, centerX + side * 4.4f * u, 69.2f * u)
                },
                color = detailColor,
                style = detailStroke
            )
            // Patella (knee cap)
            drawOval(
                color = detailColor,
                topLeft = Offset(
                    if (side > 0) centerX + 3.6f * u else centerX - 6.6f * u,
                    70.4f * u
                ),
                size = Size(3.0f * u, 2.8f * u),
                style = detailStroke
            )
        }

        // Anterior Calves / Shins
        for (side in listOf(-1f, 1f)) {
            val calf = Path().apply {
                moveTo(centerX + side * 2.8f * u, 72.6f * u)
                lineTo(centerX + side * 7.4f * u, 72.6f * u)
                cubicTo(
                    centerX + side * 8.6f * u, 77.6f * u,
                    centerX + side * 7.8f * u, 84.8f * u,
                    centerX + side * 6.0f * u, 91.2f * u
                )
                lineTo(centerX + side * 3.6f * u, 91.2f * u)
                cubicTo(
                    centerX + side * 2.0f * u, 84.8f * u,
                    centerX + side * 1.6f * u, 78.0f * u,
                    centerX + side * 2.8f * u, 72.6f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 1.8f * u, centerX + side * 8.6f * u)
            val maxX = maxOf(centerX + side * 1.8f * u, centerX + side * 8.6f * u)
            drawMusclePath(BodyHeatmapRegion.CALVES, calf, Rect(minX, 72.4f * u, maxX, 91.4f * u))
            // Tibialis anterior line
            drawPath(
                Path().apply {
                    moveTo(centerX + side * 5.6f * u, 73.6f * u)
                    quadraticTo(centerX + side * 6.4f * u, 81.2f * u, centerX + side * 5.0f * u, 90.4f * u)
                },
                color = detailColor,
                style = detailStroke
            )
        }
    } else {
        // --- POSTERIOR (BACK) ---

        // Upper & Mid Trapezius diamond
        val traps = Path().apply {
            moveTo(centerX - 2.6f * u, 16.4f * u)
            lineTo(centerX + 2.6f * u, 16.4f * u)
            quadraticTo(centerX + 6.4f * u, 19.0f * u, centerX + 9.4f * u, 21.4f * u)
            cubicTo(centerX + 7.2f * u, 25.4f * u, centerX + 4.4f * u, 30.2f * u, centerX, 34.4f * u)
            cubicTo(centerX - 4.4f * u, 30.2f * u, centerX - 7.2f * u, 25.4f * u, centerX - 9.4f * u, 21.4f * u)
            quadraticTo(centerX - 6.4f * u, 19.0f * u, centerX - 2.6f * u, 16.4f * u)
            close()
        }
        drawMusclePath(
            BodyHeatmapRegion.UPPER_BACK,
            traps,
            Rect(centerX - 9.6f * u, 16.4f * u, centerX + 9.6f * u, 34.4f * u)
        )
        drawLine(detailColor, p(0f, 17.2f), p(0f, 34.0f), 0.75.dp.toPx())

        // Rear Deltoids + Scapular detail
        for (side in listOf(-1f, 1f)) {
            val rearDelt = Path().apply {
                moveTo(centerX + side * 8.6f * u, 20.0f * u)
                cubicTo(
                    centerX + side * 13.4f * u, 19.8f * u,
                    centerX + side * 15.6f * u, 23.0f * u,
                    centerX + side * 15.0f * u, 28.0f * u
                )
                quadraticTo(
                    centerX + side * 12.2f * u, 28.8f * u,
                    centerX + side * 9.8f * u, 27.0f * u
                )
                quadraticTo(
                    centerX + side * 9.6f * u, 23.4f * u,
                    centerX + side * 8.6f * u, 20.0f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 8.6f * u, centerX + side * 15.6f * u)
            val maxX = maxOf(centerX + side * 8.6f * u, centerX + side * 15.6f * u)
            drawMusclePath(BodyHeatmapRegion.SHOULDERS, rearDelt, Rect(minX, 19.8f * u, maxX, 28.6f * u))
        }

        // Lats, Teres Major & Lower Back / Erectors
        for (side in listOf(-1f, 1f)) {
            val lat = Path().apply {
                moveTo(centerX + side * 0.3f * u, 34.4f * u)
                cubicTo(
                    centerX + side * 4.4f * u, 30.2f * u,
                    centerX + side * 7.6f * u, 26.8f * u,
                    centerX + side * 9.8f * u, 27.0f * u
                )
                cubicTo(
                    centerX + side * 10.6f * u, 32.8f * u,
                    centerX + side * 8.8f * u, 39.8f * u,
                    centerX + side * 7.8f * u, 46.2f * u
                )
                quadraticTo(
                    centerX + side * 4.2f * u, 45.4f * u,
                    centerX + side * 0.3f * u, 46.8f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 0.3f * u, centerX + side * 10.6f * u)
            val maxX = maxOf(centerX + side * 0.3f * u, centerX + side * 10.6f * u)
            drawMusclePath(BodyHeatmapRegion.LATS, lat, Rect(minX, 26.8f * u, maxX, 46.8f * u))
            // Infraspinatus / erector spinae lines
            drawPath(
                Path().apply {
                    moveTo(centerX + side * 2.2f * u, 33.4f * u)
                    quadraticTo(centerX + side * 3.0f * u, 40.0f * u, centerX + side * 2.4f * u, 46.0f * u)
                },
                color = detailColor,
                style = detailStroke
            )
            drawPath(
                Path().apply {
                    moveTo(centerX + side * 5.8f * u, 28.8f * u)
                    quadraticTo(centerX + side * 8.2f * u, 33.4f * u, centerX + side * 6.8f * u, 39.6f * u)
                },
                color = detailColor,
                style = detailStroke
            )
        }

        // Triceps (horseshoe lateral & long heads)
        for (side in listOf(-1f, 1f)) {
            val tri = Path().apply {
                moveTo(centerX + side * 10.2f * u, 27.2f * u)
                lineTo(centerX + side * 15.0f * u, 28.0f * u)
                cubicTo(
                    centerX + side * 16.6f * u, 31.6f * u,
                    centerX + side * 16.8f * u, 34.8f * u,
                    centerX + side * 15.8f * u, 37.4f * u
                )
                lineTo(centerX + side * 13.0f * u, 38.6f * u)
                cubicTo(
                    centerX + side * 11.4f * u, 35.0f * u,
                    centerX + side * 10.4f * u, 31.4f * u,
                    centerX + side * 10.2f * u, 27.2f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 10.2f * u, centerX + side * 16.6f * u)
            val maxX = maxOf(centerX + side * 10.2f * u, centerX + side * 16.6f * u)
            drawMusclePath(BodyHeatmapRegion.TRICEPS, tri, Rect(minX, 27.2f * u, maxX, 38.6f * u))
            drawPath(
                Path().apply {
                    moveTo(centerX + side * 12.6f * u, 28.2f * u)
                    quadraticTo(centerX + side * 14.0f * u, 32.8f * u, centerX + side * 14.2f * u, 37.0f * u)
                },
                color = detailColor,
                style = detailStroke
            )
        }

        // Sculpted Glutes + Separated Hamstring Heads
        for (side in listOf(-1f, 1f)) {
            val glute = Path().apply {
                moveTo(centerX + side * 0.3f * u, 46.8f * u)
                quadraticTo(centerX + side * 4.4f * u, 45.2f * u, centerX + side * 8.2f * u, 46.6f * u)
                cubicTo(
                    centerX + side * 10.6f * u, 49.4f * u,
                    centerX + side * 10.4f * u, 55.2f * u,
                    centerX + side * 8.6f * u, 57.6f * u
                )
                cubicTo(
                    centerX + side * 5.6f * u, 59.0f * u,
                    centerX + side * 1.6f * u, 58.6f * u,
                    centerX + side * 0.3f * u, 56.2f * u
                )
                close()
            }
            val minGX = minOf(centerX + side * 0.3f * u, centerX + side * 10.6f * u)
            val maxGX = maxOf(centerX + side * 0.3f * u, centerX + side * 10.6f * u)
            drawMusclePath(BodyHeatmapRegion.GLUTES_HAMS, glute, Rect(minGX, 45.4f * u, maxGX, 58.8f * u))

            val ham = Path().apply {
                moveTo(centerX + side * 1.0f * u, 57.2f * u)
                quadraticTo(centerX + side * 5.2f * u, 59.2f * u, centerX + side * 9.0f * u, 57.2f * u)
                cubicTo(
                    centerX + side * 9.4f * u, 62.6f * u,
                    centerX + side * 8.4f * u, 67.6f * u,
                    centerX + side * 7.4f * u, 71.8f * u
                )
                lineTo(centerX + side * 2.6f * u, 71.8f * u)
                cubicTo(
                    centerX + side * 1.6f * u, 66.8f * u,
                    centerX + side * 1.0f * u, 62.0f * u,
                    centerX + side * 1.0f * u, 57.2f * u
                )
                close()
            }
            val minHX = minOf(centerX + side * 1.0f * u, centerX + side * 9.4f * u)
            val maxHX = maxOf(centerX + side * 1.0f * u, centerX + side * 9.4f * u)
            drawMusclePath(BodyHeatmapRegion.GLUTES_HAMS, ham, Rect(minHX, 57.0f * u, maxHX, 72.0f * u))
            // Biceps femoris / semitendinosus separation
            drawPath(
                Path().apply {
                    moveTo(centerX + side * 5.4f * u, 58.6f * u)
                    quadraticTo(centerX + side * 5.2f * u, 65.0f * u, centerX + side * 5.0f * u, 71.2f * u)
                },
                color = detailColor,
                style = detailStroke
            )
        }

        // Posterior Calves (gastrocnemius dual heads + Achilles taper)
        for (side in listOf(-1f, 1f)) {
            val calf = Path().apply {
                moveTo(centerX + side * 2.8f * u, 72.2f * u)
                lineTo(centerX + side * 7.4f * u, 72.2f * u)
                cubicTo(
                    centerX + side * 9.0f * u, 77.2f * u,
                    centerX + side * 8.2f * u, 83.2f * u,
                    centerX + side * 6.0f * u, 91.2f * u
                )
                lineTo(centerX + side * 3.6f * u, 91.2f * u)
                cubicTo(
                    centerX + side * 1.6f * u, 83.2f * u,
                    centerX + side * 1.4f * u, 77.2f * u,
                    centerX + side * 2.8f * u, 72.2f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 1.4f * u, centerX + side * 9.0f * u)
            val maxX = maxOf(centerX + side * 1.4f * u, centerX + side * 9.0f * u)
            drawMusclePath(BodyHeatmapRegion.CALVES, calf, Rect(minX, 72.0f * u, maxX, 91.4f * u))
            // Medial/lateral gastrocnemius + Achilles tendon line
            drawPath(
                Path().apply {
                    moveTo(centerX + side * 5.1f * u, 73.2f * u)
                    lineTo(centerX + side * 5.0f * u, 81.8f * u)
                    moveTo(centerX + side * 3.4f * u, 82.0f * u)
                    quadraticTo(centerX + side * 5.0f * u, 84.4f * u, centerX + side * 6.6f * u, 82.0f * u)
                },
                color = detailColor,
                style = detailStroke
            )
        }
    }
}
