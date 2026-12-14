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
