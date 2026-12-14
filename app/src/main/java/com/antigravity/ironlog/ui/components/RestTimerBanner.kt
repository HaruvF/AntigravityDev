package com.antigravity.ironlog.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.util.StatsCalculator
import com.antigravity.ironlog.viewmodel.RestTimerState
import java.util.Locale

@Composable
fun RestTimerBanner(
    state: RestTimerState,
    onTogglePause: () -> Unit,
    onAdjust: (Int) -> Unit,
    onReset: () -> Unit,
    onSkip: () -> Unit,
    onStartPreset: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = state.isVisible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        val primaryColor = MaterialTheme.colorScheme.primary
        val trackColor = MaterialTheme.colorScheme.outlineVariant

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(58.dp)
                        ) {
                            Canvas(modifier = Modifier.size(58.dp)) {
                                val strokeWidth = 5.dp.toPx()
                                drawArc(
                                    color = trackColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = primaryColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * state.progress,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = StatsCalculator.formatDuration(state.remainingSeconds.toLong()),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = if (state.remainingSeconds == 0 && !state.isRunning) {
                                    "Rest Complete!"
                                } else {
                                    "Rest Timer"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (state.isRunning) "Counting down..." else "Paused / Ready",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilledTonalIconButton(onClick = onTogglePause) {
                            Icon(
                                imageVector = if (state.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (state.isRunning) "Pause timer" else "Start timer"
                            )
                        }
                        IconButton(onClick = onReset) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reset timer")
                        }
                        IconButton(onClick = onSkip) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss timer")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilledTonalButton(
                        onClick = { onAdjust(-15) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("-15s")
                    }
                    FilledTonalButton(
                        onClick = { onAdjust(15) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("+15s")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    listOf(30 to "30s", 60 to "1m", 90 to "90s", 120 to "2m", 180 to "3m").forEach { (sec, label) ->
                        FilterChip(
                            selected = state.totalSeconds == sec,
                            onClick = { onStartPreset(sec) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                        )
                    }
                }
            }
        }
    }
}

private val InlineRestBlue = Color(0xFF2DA4FF)
private val InlineRestTrack = Color(0xFF1F2A38)

private fun formatShortRest(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

/**
 * Compact blue inline rest timer bar shown directly between sets during an active workout.
 */
@Composable
fun InlineRestTimerBar(
    state: RestTimerState,
    onTogglePause: () -> Unit,
    onAdjust: (Int) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = state.progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .height(32.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(InlineRestTrack)
            .clickable(onClick = onTogglePause)
    ) {
        // Blue progress fill
        Box(
            modifier = Modifier
                .fillMaxWidth(progress)
                .height(32.dp)
                .background(
                    if (state.isRunning) InlineRestBlue else InlineRestBlue.copy(alpha = 0.65f)
                )
        )

        // Centered countdown time
        Text(
            text = if (state.remainingSeconds == 0 && !state.isRunning) {
                "REST DONE"
            } else {
                formatShortRest(state.remainingSeconds)
            },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.align(Alignment.Center)
        )

        // Compact -15s on left
        Text(
            text = "-15s",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .clickable { onAdjust(-15) }
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )

        // Compact +15s and dismiss on right
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Text(
                text = "+15s",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .clickable { onAdjust(15) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Skip rest",
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(28.dp)
                    .clickable(onClick = onSkip)
                    .padding(6.dp)
            )
        }
    }
}

/**
 * Subtle blue rest-time divider between sets; tapping starts the inline rest timer at that slot.
 */
@Composable
fun InlineRestDivider(
    defaultRestSeconds: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(InlineRestBlue.copy(alpha = 0.25f))
        )
        Text(
            text = formatShortRest(defaultRestSeconds),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = InlineRestBlue.copy(alpha = 0.85f),
            modifier = Modifier.padding(horizontal = 10.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(InlineRestBlue.copy(alpha = 0.25f))
        )
    }
}

