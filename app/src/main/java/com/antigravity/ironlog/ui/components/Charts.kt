package com.antigravity.ironlog.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.util.MuscleGroupStat
import com.antigravity.ironlog.util.WeeklyChartBucket
import kotlin.math.roundToInt

@Composable
fun WeeklyVolumeBarChart(
    buckets: List<WeeklyChartBucket>,
    weightUnit: WeightUnit,
    modifier: Modifier = Modifier
) {
    val maxVolume = buckets.maxOfOrNull { it.volumeKg }?.takeIf { it > 0.0 } ?: 1.0
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryBarColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        // Value labels above bars
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth()
        ) {
            buckets.forEach { bucket ->
                val converted = weightUnit.fromKg(bucket.volumeKg)
                val shortLabel = when {
                    converted >= 1000.0 -> "${((converted / 100.0).roundToInt() / 10.0)}k"
                    converted > 0.0 -> converted.roundToInt().toString()
                    else -> "0"
                }
                Text(
                    text = shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (bucket.volumeKg > 0) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
        ) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            // Draw 3 horizontal guide lines
            listOf(0.05f, 0.5f, 0.98f).forEach { fraction ->
                val y = size.height * fraction
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (fraction < 0.9f) dashEffect else null
                )
            }

            if (buckets.isEmpty()) return@Canvas

            val slotWidth = size.width / buckets.size
            val barWidth = (slotWidth * 0.52f).coerceAtMost(42.dp.toPx())
            val cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            val maxBarHeight = size.height * 0.92f

            buckets.forEachIndexed { index, bucket ->
                val ratio = (bucket.volumeKg / maxVolume).toFloat().coerceIn(0f, 1f)
                val barHeight = (maxBarHeight * ratio).coerceAtLeast(if (bucket.workoutCount > 0) 8.dp.toPx() else 3.dp.toPx())
                val left = slotWidth * index + (slotWidth - barWidth) / 2f
                val top = size.height - barHeight
                val isLatest = index == buckets.lastIndex

                drawRoundRect(
                    color = if (isLatest) primaryColor else secondaryBarColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = cornerRadius
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // X-axis week labels + session count badge
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth()
        ) {
            buckets.forEachIndexed { idx, bucket ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = bucket.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (idx == buckets.lastIndex) FontWeight.Bold else FontWeight.Normal,
                        color = if (idx == buckets.lastIndex) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${bucket.workoutCount}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun MuscleGroupDistributionChart(
    stats: List<MuscleGroupStat>,
    weightUnit: WeightUnit,
    modifier: Modifier = Modifier
) {
    if (stats.isEmpty()) {
        Text(
            text = "Complete sets to see your muscle group balance.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier
        )
        return
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        // Segmented stacked bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
        ) {
            stats.forEach { item ->
                val weight = item.shareFraction.coerceAtLeast(0.02f)
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .height(14.dp)
                        .background(Color(item.muscleGroup.accentHex))
                )
            }
        }

        // Breakdown rows
        stats.forEach { item ->
            val pct = (item.shareFraction * 100f).roundToInt()
            val accent = Color(item.muscleGroup.accentHex)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item.muscleGroup.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = "${item.completedSets} sets ($pct%) • ${weightUnit.format(item.volumeKg)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LinearProgressIndicator(
                    progress = { item.shareFraction.coerceIn(0f, 1f) },
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
        }
    }
}

@Composable
fun Lift30DayBestSetChart(
    points: List<com.antigravity.ironlog.util.LiftSetPoint>,
    weightUnit: WeightUnit,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) {
        Text(
            text = "No completed sets logged for this lift in the last 30 days.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 12.dp)
        )
        return
    }

    val isWeighted = points.any { it.isWeighted }
    val values = points.map { if (isWeighted) weightUnit.fromKg(it.weightKg) else it.reps.toDouble() }
    val rawMin = values.minOrNull() ?: 0.0
    val rawMax = values.maxOrNull() ?: 1.0
    val pad = ((rawMax - rawMin) * 0.2).coerceAtLeast(if (isWeighted) 2.5 else 2.0)
    val minVal = (rawMin - pad).coerceAtLeast(0.0)
    val maxVal = (rawMax + pad).coerceAtLeast(minVal + 1.0)
    val midVal = (minVal + maxVal) / 2.0

    val today = java.time.LocalDate.now()
    val startDay = today.minusDays(30)
    val dateFmt = java.time.format.DateTimeFormatter.ofPattern("MMM d", java.util.Locale.US)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val unitSuffix = if (isWeighted) weightUnit.symbol else "reps"

    fun fmtAxis(v: Double): String {
        val r = (v * 10.0).roundToInt() / 10.0
        return if (r % 1.0 == 0.0) "${r.toInt()} $unitSuffix" else "$r $unitSuffix"
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .height(164.dp)
                    .padding(end = 6.dp)
            ) {
                Text(
                    text = fmtAxis(maxVal),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = fmtAxis(midVal),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = fmtAxis(minVal),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(164.dp)
            ) {
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                val topPad = 12.dp.toPx()
                val bottomPad = 12.dp.toPx()
                val hPad = 10.dp.toPx()
                val plotW = (size.width - hPad * 2f).coerceAtLeast(1f)
                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                listOf(0f, 0.5f, 1f).forEach { f ->
                    val y = topPad + plotH * f
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (f < 0.99f) dashEffect else null
                    )
                }

                val coords = points.mapIndexed { idx, pt ->
                    val dayOffset = java.time.temporal.ChronoUnit.DAYS.between(startDay, pt.date)
                        .coerceIn(0L, 30L)
                    val xFraction = if (points.size == 1) {
                        (dayOffset / 30f).coerceIn(0.15f, 0.92f)
                    } else {
                        (dayOffset / 30f).coerceIn(0f, 1f)
                    }
                    val v = values[idx]
                    val yFraction = ((v - minVal) / (maxVal - minVal)).toFloat().coerceIn(0f, 1f)
                    Offset(
                        x = hPad + xFraction * plotW,
                        y = topPad + (1f - yFraction) * plotH
                    )
                }

                if (coords.size >= 2) {
                    val areaPath = androidx.compose.ui.graphics.Path().apply {
                        moveTo(coords.first().x, topPad + plotH)
                        coords.forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, topPad + plotH)
                        close()
                    }
                    drawPath(
                        path = areaPath,
                        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.28f), Color.Transparent),
                            startY = topPad,
                            endY = topPad + plotH
                        )
                    )

                    val linePath = androidx.compose.ui.graphics.Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        coords.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(
                        path = linePath,
                        color = accentColor,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 2.5.dp.toPx(),
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            join = androidx.compose.ui.graphics.StrokeJoin.Round
                        )
                    )
                }

                coords.forEachIndexed { idx, pt ->
                    val isLatest = idx == coords.lastIndex
                    drawCircle(
                        color = accentColor.copy(alpha = 0.28f),
                        radius = if (isLatest) 8.dp.toPx() else 6.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = accentColor,
                        radius = if (isLatest) 4.5.dp.toPx() else 3.5.dp.toPx(),
                        center = pt
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 48.dp)
        ) {
            Text(
                text = dateFmt.format(startDay),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = dateFmt.format(today.minusDays(15)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Today",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
    }
}

data class MetricTrendPoint(
    val epochMs: Long,
    val value: Double
)

@Composable
fun MetricTrendLineChart(
    points: List<MetricTrendPoint>,
    unitSuffix: String,
    accentColor: Color,
    emptyText: String,
    modifier: Modifier = Modifier
) {
    val chronological = points.sortedBy { it.epochMs }.takeLast(30)
    if (chronological.isEmpty()) {
        Text(
            text = emptyText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 8.dp)
        )
        return
    }

    val values = chronological.map { it.value }
    val rawMin = values.minOrNull() ?: 0.0
    val rawMax = values.maxOrNull() ?: 1.0
    val pad = ((rawMax - rawMin) * 0.25).coerceAtLeast(1.0)
    val minVal = (rawMin - pad).coerceAtLeast(0.0)
    val maxVal = (rawMax + pad).coerceAtLeast(minVal + 1.0)
    val midVal = (minVal + maxVal) / 2.0

    val dateFmt = java.time.format.DateTimeFormatter.ofPattern("MMM d", java.util.Locale.US)
    val zone = java.time.ZoneId.systemDefault()
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    fun fmtVal(v: Double): String {
        val r = (v * 10.0).roundToInt() / 10.0
        val num = if (r % 1.0 == 0.0) r.toInt().toString() else r.toString()
        return if (unitSuffix == "%") "$num%" else "$num $unitSuffix"
    }

    fun fmtDate(ms: Long): String =
        dateFmt.format(java.time.Instant.ofEpochMilli(ms).atZone(zone))

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .height(136.dp)
                    .padding(end = 6.dp)
            ) {
                Text(fmtVal(maxVal), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(fmtVal(midVal), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(fmtVal(minVal), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(136.dp)
            ) {
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                val topPad = 10.dp.toPx()
                val bottomPad = 10.dp.toPx()
                val hPad = 10.dp.toPx()
                val plotW = (size.width - hPad * 2f).coerceAtLeast(1f)
                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                listOf(0f, 0.5f, 1f).forEach { f ->
                    val y = topPad + plotH * f
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (f < 0.99f) dashEffect else null
                    )
                }

                val coords = chronological.mapIndexed { idx, pt ->
                    val xFrac = if (chronological.size == 1) 0.5f else idx.toFloat() / (chronological.size - 1).toFloat()
                    val yFrac = ((pt.value - minVal) / (maxVal - minVal)).toFloat().coerceIn(0f, 1f)
                    Offset(
                        x = hPad + xFrac * plotW,
                        y = topPad + (1f - yFrac) * plotH
                    )
                }

                if (coords.size >= 2) {
                    val areaPath = androidx.compose.ui.graphics.Path().apply {
                        moveTo(coords.first().x, topPad + plotH)
                        coords.forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, topPad + plotH)
                        close()
                    }
                    drawPath(
                        path = areaPath,
                        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.26f), Color.Transparent),
                            startY = topPad,
                            endY = topPad + plotH
                        )
                    )
                    val linePath = androidx.compose.ui.graphics.Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        coords.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(
                        path = linePath,
                        color = accentColor,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 2.5.dp.toPx(),
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            join = androidx.compose.ui.graphics.StrokeJoin.Round
                        )
                    )
                }

                coords.forEachIndexed { idx, pt ->
                    val isLatest = idx == coords.lastIndex
                    drawCircle(
                        color = accentColor.copy(alpha = 0.26f),
                        radius = if (isLatest) 7.dp.toPx() else 5.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = accentColor,
                        radius = if (isLatest) 4.dp.toPx() else 3.dp.toPx(),
                        center = pt
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 46.dp)
        ) {
            Text(
                text = fmtDate(chronological.first().epochMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (chronological.size >= 3) {
                Text(
                    text = fmtDate(chronological[chronological.size / 2].epochMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = fmtVal(chronological.last().value),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
    }
}

