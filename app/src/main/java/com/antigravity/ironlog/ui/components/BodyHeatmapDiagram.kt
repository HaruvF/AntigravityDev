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
            text = "ANATOMICAL HEATMAP // VITRUVIAN STUDY",
            style = MaterialTheme.typography.labelLarge,
            color = primaryAccent
        )
        Text(
            text = "Includes compound core bracing credit • tap any muscle for suggestions",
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
                            text = "${currentRecord.workoutCount} workouts • ${currentRecord.setsByRegion.values.sum()} effective muscle sets",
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
                val sets = currentRecord?.setsByRegion?.get(region) ?: 0
                FilterChip(
                    selected = selectedRegion == region,
                    onClick = { selectedRegion = if (selectedRegion == region) null else region },
                    label = { Text("${region.displayName} ($sets)", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        selectedRegion?.let { region ->
            val setsHit = currentRecord?.setsByRegion?.get(region) ?: 0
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
                setsHit == 0 -> "MISSED THIS WEEK — attack this muscle next session"
                setsHit < 6 -> "LOW VOLUME ($setsHit sets) — add 1–2 movements"
                setsHit < 12 -> "SOLID WORK ($setsHit sets)"
                else -> "PEAK STIMULUS ($setsHit sets)"
            }

            Text(
                text = "${region.displayName.uppercase()} // $statusText",
                style = MaterialTheme.typography.labelMedium,
                color = if (setsHit == 0) secondaryAccent else CyberColors.AcidMint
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
 * Draws a Da Vinci Vitruvian-style anatomical figure with fine geometric circle/square guides
 * and smooth curved anatomical contours.
 */
private fun DrawScope.drawVitruvianFigure(
    centerX: Float,
    figureHeight: Float,
    isFront: Boolean,
    sketchLine: Color,
    geometryLine: Color,
    selectedRegion: BodyHeatmapRegion?,
    selectedStroke: Color,
    fillColorFor: (BodyHeatmapRegion) -> Color,
    hitBoxes: MutableList<HitBox>
) {
    val u = figureHeight / 100f
    val fineStroke = Stroke(width = 1.05.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val guideStroke = Stroke(width = 0.7.dp.toPx())
    val selStroke = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

    // --- Vitruvian Geometric Circle & Square Reference Frame ---
    val circleRadius = 44.5f * u
    val circleCenter = Offset(centerX, 50f * u)
    drawCircle(
        color = geometryLine,
        radius = circleRadius,
        center = circleCenter,
        style = guideStroke
    )
    val sqHalf = 38f * u
    drawRect(
        color = geometryLine,
        topLeft = Offset(centerX - sqHalf, 12f * u),
        size = Size(sqHalf * 2f, 80f * u),
        style = guideStroke
    )
    // Subtle proportion crosshairs (navel / shoulder / knee lines)
    drawLine(geometryLine.copy(alpha = 0.22f), Offset(centerX, 5f * u), Offset(centerX, 95f * u), 0.6.dp.toPx())
    drawLine(geometryLine.copy(alpha = 0.22f), Offset(centerX - sqHalf, 21f * u), Offset(centerX + sqHalf, 21f * u), 0.6.dp.toPx())
    drawLine(geometryLine.copy(alpha = 0.22f), Offset(centerX - sqHalf, 50f * u), Offset(centerX + sqHalf, 50f * u), 0.6.dp.toPx())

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
            style = if (isSel) selStroke else fineStroke
        )
    }

    fun pt(dxU: Float, yU: Float) = Offset(centerX + dxU * u, yU * u)

    // --- Head & Neck (clean Vitruvian oval + tapered neck) ---
    drawOval(
        color = sketchLine.copy(alpha = 0.08f),
        topLeft = Offset(centerX - 4.4f * u, 6.2f * u),
        size = Size(8.8f * u, 10.6f * u)
    )
    drawOval(
        color = sketchLine,
        topLeft = Offset(centerX - 4.4f * u, 6.2f * u),
        size = Size(8.8f * u, 10.6f * u),
        style = fineStroke
    )
    val neckPath = Path().apply {
        moveTo(centerX - 2.3f * u, 16.4f * u)
        lineTo(centerX - 3.2f * u, 20.2f * u)
        lineTo(centerX + 3.2f * u, 20.2f * u)
        lineTo(centerX + 2.3f * u, 16.4f * u)
        close()
    }
    drawPath(neckPath, color = sketchLine, style = fineStroke)

    // Forearms & Hands (Vitruvian neutral outward angle, clean line sketch)
    for (side in listOf(-1f, 1f)) {
        val forearm = Path().apply {
            moveTo(centerX + side * 15.5f * u, 37.5f * u)
            lineTo(centerX + side * 21.8f * u, 50.5f * u)
            lineTo(centerX + side * 23.2f * u, 54.5f * u)
            lineTo(centerX + side * 20.4f * u, 55.2f * u)
            lineTo(centerX + side * 18.6f * u, 51.0f * u)
            lineTo(centerX + side * 12.6f * u, 39.2f * u)
            close()
        }
        drawPath(forearm, color = sketchLine.copy(alpha = 0.06f))
        drawPath(forearm, color = sketchLine.copy(alpha = 0.7f), style = fineStroke)
    }

    if (isFront) {
        // --- ANTERIOR (FRONT) ANATOMICAL PATHS ---

        // Deltoids (Left & Right curved caps)
        for (side in listOf(-1f, 1f)) {
            val delt = Path().apply {
                moveTo(centerX + side * 8.2f * u, 20.0f * u)
                quadraticTo(
                    centerX + side * 14.5f * u, 20.2f * u,
                    centerX + side * 14.8f * u, 27.6f * u
                )
                lineTo(centerX + side * 10.2f * u, 27.8f * u)
                close()
            }
            val minX = minOf(centerX + side * 8.2f * u, centerX + side * 14.8f * u)
            val maxX = maxOf(centerX + side * 8.2f * u, centerX + side * 14.8f * u)
            drawMusclePath(BodyHeatmapRegion.SHOULDERS, delt, Rect(minX, 19.5f * u, maxX, 28.2f * u))
        }

        // Pectorals (sculpted left & right chest contour)
        for (side in listOf(-1f, 1f)) {
            val pec = Path().apply {
                moveTo(centerX + side * 0.4f * u, 21.2f * u)
                lineTo(centerX + side * 8.5f * u, 20.4f * u)
                quadraticTo(
                    centerX + side * 10.4f * u, 25.5f * u,
                    centerX + side * 8.6f * u, 30.2f * u
                )
                quadraticTo(
                    centerX + side * 4.5f * u, 31.4f * u,
                    centerX + side * 0.4f * u, 29.8f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 0.4f * u, centerX + side * 10.2f * u)
            val maxX = maxOf(centerX + side * 0.4f * u, centerX + side * 10.2f * u)
            drawMusclePath(BodyHeatmapRegion.CHEST, pec, Rect(minX, 20.0f * u, maxX, 31.4f * u))
        }

        // Biceps (tapered angled upper arms)
        for (side in listOf(-1f, 1f)) {
            val bi = Path().apply {
                moveTo(centerX + side * 10.4f * u, 27.8f * u)
                lineTo(centerX + side * 14.8f * u, 27.6f * u)
                quadraticTo(
                    centerX + side * 16.5f * u, 33.0f * u,
                    centerX + side * 15.6f * u, 38.0f * u
                )
                lineTo(centerX + side * 12.2f * u, 39.2f * u)
                quadraticTo(
                    centerX + side * 10.6f * u, 33.5f * u,
                    centerX + side * 10.4f * u, 27.8f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 10.2f * u, centerX + side * 16.4f * u)
            val maxX = maxOf(centerX + side * 10.2f * u, centerX + side * 16.4f * u)
            drawMusclePath(BodyHeatmapRegion.BICEPS, bi, Rect(minX, 27.4f * u, maxX, 39.5f * u))
        }

        // Abs & Obliques (tapered anatomical Vitruvian torso)
        val absPath = Path().apply {
            moveTo(centerX - 8.2f * u, 30.6f * u)
            lineTo(centerX + 8.2f * u, 30.6f * u)
            quadraticTo(centerX + 6.8f * u, 40.0f * u, centerX + 7.6f * u, 48.2f * u)
            lineTo(centerX, 51.6f * u)
            lineTo(centerX - 7.6f * u, 48.2f * u)
            quadraticTo(centerX - 6.8f * u, 40.0f * u, centerX - 8.2f * u, 30.6f * u)
            close()
        }
        drawMusclePath(
            BodyHeatmapRegion.ABS,
            absPath,
            Rect(centerX - 8.4f * u, 30.4f * u, centerX + 8.4f * u, 51.6f * u)
        )
        // Minimal Da Vinci linea alba & tendinous intersections
        drawLine(sketchLine.copy(alpha = 0.35f), pt(0f, 31.2f), pt(0f, 48.8f), 0.7.dp.toPx())
        listOf(35.8f, 40.4f, 45.0f).forEach { y ->
            drawLine(sketchLine.copy(alpha = 0.3f), pt(-4.2f, y), pt(4.2f, y), 0.7.dp.toPx())
        }

        // Quadriceps (sculpted sweep from hip to knee)
        for (side in listOf(-1f, 1f)) {
            val quad = Path().apply {
                moveTo(centerX + side * 0.6f * u, 51.4f * u)
                lineTo(centerX + side * 7.8f * u, 48.5f * u)
                quadraticTo(
                    centerX + side * 10.4f * u, 59.5f * u,
                    centerX + side * 7.4f * u, 71.5f * u
                )
                lineTo(centerX + side * 2.2f * u, 71.5f * u)
                quadraticTo(
                    centerX + side * 0.6f * u, 61.0f * u,
                    centerX + side * 0.6f * u, 51.4f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 0.6f * u, centerX + side * 10.4f * u)
            val maxX = maxOf(centerX + side * 0.6f * u, centerX + side * 10.4f * u)
            drawMusclePath(BodyHeatmapRegion.QUADS, quad, Rect(minX, 48.5f * u, maxX, 71.8f * u))
        }

        // Calves / Lower Legs
        for (side in listOf(-1f, 1f)) {
            val calf = Path().apply {
                moveTo(centerX + side * 2.4f * u, 72.4f * u)
                lineTo(centerX + side * 7.2f * u, 72.4f * u)
                quadraticTo(
                    centerX + side * 8.6f * u, 80.5f * u,
                    centerX + side * 5.8f * u, 91.8f * u
                )
                lineTo(centerX + side * 3.0f * u, 91.8f * u)
                quadraticTo(
                    centerX + side * 1.4f * u, 81.0f * u,
                    centerX + side * 2.4f * u, 72.4f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 1.6f * u, centerX + side * 8.6f * u)
            val maxX = maxOf(centerX + side * 1.6f * u, centerX + side * 8.6f * u)
            drawMusclePath(BodyHeatmapRegion.CALVES, calf, Rect(minX, 72.2f * u, maxX, 92.0f * u))
        }
    } else {
        // --- POSTERIOR (BACK) ANATOMICAL PATHS ---

        // Upper Back / Trapezius diamond
        val traps = Path().apply {
            moveTo(centerX - 3.0f * u, 19.6f * u)
            lineTo(centerX + 3.0f * u, 19.6f * u)
            lineTo(centerX + 9.4f * u, 22.8f * u)
            lineTo(centerX + 5.6f * u, 31.8f * u)
            lineTo(centerX, 34.4f * u)
            lineTo(centerX - 5.6f * u, 31.8f * u)
            lineTo(centerX - 9.4f * u, 22.8f * u)
            close()
        }
        drawMusclePath(
            BodyHeatmapRegion.UPPER_BACK,
            traps,
            Rect(centerX - 9.5f * u, 19.4f * u, centerX + 9.5f * u, 34.4f * u)
        )

        // Rear Deltoids
        for (side in listOf(-1f, 1f)) {
            val rearDelt = Path().apply {
                moveTo(centerX + side * 9.0f * u, 21.0f * u)
                quadraticTo(
                    centerX + side * 14.8f * u, 21.4f * u,
                    centerX + side * 14.8f * u, 28.0f * u
                )
                lineTo(centerX + side * 10.2f * u, 28.0f * u)
                close()
            }
            val minX = minOf(centerX + side * 9.0f * u, centerX + side * 14.8f * u)
            val maxX = maxOf(centerX + side * 9.0f * u, centerX + side * 14.8f * u)
            drawMusclePath(BodyHeatmapRegion.SHOULDERS, rearDelt, Rect(minX, 20.6f * u, maxX, 28.4f * u))
        }

        // Lats / Mid-Back V-taper
        for (side in listOf(-1f, 1f)) {
            val lat = Path().apply {
                moveTo(centerX + side * 0.4f * u, 34.4f * u)
                lineTo(centerX + side * 5.8f * u, 31.8f * u)
                lineTo(centerX + side * 10.0f * u, 28.6f * u)
                quadraticTo(
                    centerX + side * 9.6f * u, 38.0f * u,
                    centerX + side * 6.8f * u, 47.4f * u
                )
                lineTo(centerX + side * 0.4f * u, 47.4f * u)
                close()
            }
            val minX = minOf(centerX + side * 0.4f * u, centerX + side * 10.0f * u)
            val maxX = maxOf(centerX + side * 0.4f * u, centerX + side * 10.0f * u)
            drawMusclePath(BodyHeatmapRegion.LATS, lat, Rect(minX, 28.6f * u, maxX, 47.6f * u))
        }

        // Triceps
        for (side in listOf(-1f, 1f)) {
            val tri = Path().apply {
                moveTo(centerX + side * 10.4f * u, 28.2f * u)
                lineTo(centerX + side * 14.8f * u, 28.0f * u)
                quadraticTo(
                    centerX + side * 16.5f * u, 33.2f * u,
                    centerX + side * 15.6f * u, 38.0f * u
                )
                lineTo(centerX + side * 12.2f * u, 39.2f * u)
                close()
            }
            val minX = minOf(centerX + side * 10.4f * u, centerX + side * 16.4f * u)
            val maxX = maxOf(centerX + side * 10.4f * u, centerX + side * 16.4f * u)
            drawMusclePath(BodyHeatmapRegion.TRICEPS, tri, Rect(minX, 27.8f * u, maxX, 39.4f * u))
        }

        // Glutes & Hamstrings
        for (side in listOf(-1f, 1f)) {
            val gluteHam = Path().apply {
                moveTo(centerX + side * 0.5f * u, 48.0f * u)
                lineTo(centerX + side * 7.6f * u, 48.0f * u)
                quadraticTo(
                    centerX + side * 10.4f * u, 54.0f * u,
                    centerX + side * 8.6f * u, 60.0f * u
                )
                quadraticTo(
                    centerX + side * 8.4f * u, 66.5f * u,
                    centerX + side * 7.2f * u, 71.8f * u
                )
                lineTo(centerX + side * 2.2f * u, 71.8f * u)
                quadraticTo(
                    centerX + side * 0.6f * u, 61.5f * u,
                    centerX + side * 0.5f * u, 48.0f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 0.5f * u, centerX + side * 10.4f * u)
            val maxX = maxOf(centerX + side * 0.5f * u, centerX + side * 10.4f * u)
            drawMusclePath(BodyHeatmapRegion.GLUTES_HAMS, gluteHam, Rect(minX, 47.8f * u, maxX, 72.0f * u))
        }

        // Posterior Calves (diamond gastrocnemius silhouette)
        for (side in listOf(-1f, 1f)) {
            val calf = Path().apply {
                moveTo(centerX + side * 2.4f * u, 72.4f * u)
                lineTo(centerX + side * 7.2f * u, 72.4f * u)
                quadraticTo(
                    centerX + side * 9.0f * u, 79.5f * u,
                    centerX + side * 5.8f * u, 91.8f * u
                )
                lineTo(centerX + side * 3.0f * u, 91.8f * u)
                quadraticTo(
                    centerX + side * 1.2f * u, 79.5f * u,
                    centerX + side * 2.4f * u, 72.4f * u
                )
                close()
            }
            val minX = minOf(centerX + side * 1.2f * u, centerX + side * 9.0f * u)
            val maxX = maxOf(centerX + side * 1.2f * u, centerX + side * 9.0f * u)
            drawMusclePath(BodyHeatmapRegion.CALVES, calf, Rect(minX, 72.2f * u, maxX, 92.0f * u))
        }
    }
}
