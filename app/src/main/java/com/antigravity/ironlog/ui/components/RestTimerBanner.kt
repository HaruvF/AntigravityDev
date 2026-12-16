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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

private val inlineRestAccent: Color
    @Composable get() = com.antigravity.ironlog.ui.theme.liftAccent(Color(0xFF2DA4FF))
private val InlineRestTrack = Color(0xFF1F2A38)
private val InlineRestDoneBg = Color(0xFF363C45)
private val InlineRestDoneText = Color(0xFFADB6C4)

private fun formatShortRest(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

/**
 * Compact blue inline rest timer bar shown directly between sets during an active workout.
 * - Tapping the center time opens a custom time input dialog while running/paused (or restarts if DONE).
 * - When the countdown finishes (0:00), the bar turns greyed out and displays "DONE".
 */
@Composable
fun InlineRestTimerBar(
    state: RestTimerState,
    onTogglePause: () -> Unit,
    onAdjust: (Int) -> Unit,
    onSetCustomSeconds: (Int) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current
    val isDone = state.remainingSeconds == 0 && !state.isRunning
    val progress = state.progress.coerceIn(0f, 1f)
    var showTimeDialog by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    val white = tokens.isLight && tokens.mode == com.antigravity.ironlog.data.model.ThemeMode.CYBERPUNK
    val scheme = MaterialTheme.colorScheme
    val trackBg = when {
        white -> scheme.surfaceContainerHigh
        tokens.isLight -> Color(0xFFE7DDFC)
        tokens.mode == com.antigravity.ironlog.data.model.ThemeMode.CYBERPUNK -> scheme.surfaceContainerHigh
        else -> InlineRestTrack
    }
    val doneBg = if (white) scheme.surfaceVariant else if (tokens.isLight) Color(0xFFE8DCE4) else InlineRestDoneBg
    val doneText = if (white) scheme.onSurfaceVariant else if (tokens.isLight) Color(0xFF7A4463) else InlineRestDoneText
    val activeFill = when (tokens.mode) {
        com.antigravity.ironlog.data.model.ThemeMode.PASTEL_POP -> Color(0xFF8B6CE8)
        com.antigravity.ironlog.data.model.ThemeMode.ABYSSAL_METAL -> Color(0xFFFF4D00)
        com.antigravity.ironlog.data.model.ThemeMode.FORGE -> Color(0xFFFFB45C)
        com.antigravity.ironlog.data.model.ThemeMode.CYBERPUNK -> if (white) Color(0xFF9DCEED) else inlineRestAccent
    }
    val barFg = if (white) scheme.onSurface else if (tokens.isLight && !isDone && progress < 0.35f) Color(0xFF4A1936) else Color.White

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .height(34.dp)
            .clip(CyberChipShape)
            .background(if (isDone) doneBg else trackBg)
    ) {
        if (!isDone) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(34.dp)
                    .background(
                        if (state.isRunning) activeFill else activeFill.copy(alpha = 0.60f)
                    )
            )
        }

        // Compact -15s on left (hidden when DONE)
        if (!isDone) {
            Text(
                text = "-15s",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = barFg.copy(alpha = 0.9f),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .clickable { onAdjust(-15) }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }

        if (isDone) {
            // Cross off the finished rest timer across the pill
            androidx.compose.foundation.Canvas(modifier = Modifier.matchParentSize()) {
                val y = size.height * 0.5f
                drawLine(
                    color = doneText.copy(alpha = 0.55f),
                    start = androidx.compose.ui.geometry.Offset(14.dp.toPx(), y),
                    end = androidx.compose.ui.geometry.Offset(size.width - 34.dp.toPx(), y),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        // Centered countdown time — tap to type custom time (or restart when DONE)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .clickable {
                    if (isDone) {
                        onTogglePause()
                    } else {
                        showTimeDialog = true
                    }
                }
                .padding(horizontal = 18.dp, vertical = 4.dp)
        ) {
            Text(
                text = if (isDone) "REST DONE" else formatShortRest(state.remainingSeconds),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                textDecoration = if (isDone) androidx.compose.ui.text.style.TextDecoration.LineThrough else androidx.compose.ui.text.style.TextDecoration.None,
                color = if (isDone) doneText else barFg
            )
        }

        // Right controls: +15s and dismiss (only dismiss when DONE)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            if (!isDone) {
                Text(
                    text = "+15s",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = barFg.copy(alpha = 0.9f),
                    modifier = Modifier
                        .clickable { onAdjust(15) }
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                )
            }
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss rest timer",
                tint = if (isDone) doneText else barFg.copy(alpha = 0.9f),
                modifier = Modifier
                    .size(28.dp)
                    .clickable(onClick = onSkip)
                    .padding(6.dp)
            )
        }
    }

    if (showTimeDialog) {
        var timeInput by androidx.compose.runtime.remember(state.remainingSeconds) {
            androidx.compose.runtime.mutableStateOf(formatShortRest(state.remainingSeconds))
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showTimeDialog = false },
            title = { Text("SET REST TIME") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = timeInput,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == ':' }.take(5)
                            timeInput = clean
                        },
                        label = { Text("Seconds or mm:ss (e.g. 90 or 1:30)") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        listOf(45 to "45s", 60 to "1:00", 90 to "1:30", 120 to "2:00", 180 to "3:00").forEach { (sec, label) ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onSetCustomSeconds(sec)
                                    showTimeDialog = false
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                CyberButton(
                    onClick = {
                        val parsed = parseRestTimeToSeconds(timeInput)
                        if (parsed != null && parsed > 0) {
                            onSetCustomSeconds(parsed)
                        }
                        showTimeDialog = false
                    }
                ) { Text("SET") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            onTogglePause()
                            showTimeDialog = false
                        }
                    ) { Text(if (state.isRunning) "Pause" else "Resume") }
                    androidx.compose.material3.TextButton(onClick = { showTimeDialog = false }) { Text("Cancel") }
                }
            }
        )
    }
}

private fun parseRestTimeToSeconds(raw: String): Int? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    return if (trimmed.contains(":")) {
        val parts = trimmed.split(":")
        val mins = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val secs = parts.getOrNull(1)?.toIntOrNull() ?: 0
        (mins * 60 + secs).coerceIn(5, 600)
    } else {
        trimmed.toIntOrNull()?.coerceIn(5, 600)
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
                .background(inlineRestAccent.copy(alpha = 0.25f))
        )
        Text(
            text = formatShortRest(defaultRestSeconds),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = inlineRestAccent.copy(alpha = 0.85f),
            modifier = Modifier.padding(horizontal = 10.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(inlineRestAccent.copy(alpha = 0.25f))
        )
    }
}

