package com.antigravity.ironlog.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.ironlog.ui.theme.CyberColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class ExerciseFinishStyle(val stamp: String, val accentHex: Long) {
    DONE_CROSSOUT("X-ED OUT", 0xFF00FF9D),
    CRUSHED("CRUSHED", 0xFFFF2A54),
    OBLITERATED("OBLITERATED", 0xFFA855F7),
    RPE11_MAXED("RPE 11 MAXED", 0xFF00F0FF),
    TORCHED("TORCHED", 0xFFFF6B00);

    companion object {
        fun forExercise(name: String, offset: Int = 0): ExerciseFinishStyle {
            val idx = abs(name.lowercase().hashCode() + offset) % entries.size
            return entries[idx]
        }
    }
}

data class PrCelebrationEvent(
    val id: Long = System.currentTimeMillis(),
    val exerciseName: String,
    val setLabel: String,
    val est1RmLabel: String
)

/**
 * Wraps an ExerciseCard with bold, dramatic completion animations (blazing neon X-slash + sparks,
 * hydraulic crush, shockwave obliterate, overdrive sweep, or ember torch) when all sets finish.
 */
@Composable
fun ExerciseFinishAnimatedContainer(
    isAllCompleted: Boolean,
    style: ExerciseFinishStyle,
    replayNonce: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val animProgress = remember { Animatable(0f) }
    val impactShake = remember { Animatable(0f) }
    val sparkBurst = remember { Animatable(0f) }

    LaunchedEffect(isAllCompleted, style, replayNonce) {
        if (isAllCompleted) {
            animProgress.snapTo(0f)
            impactShake.snapTo(1f)
            sparkBurst.snapTo(0f)
            val pJob = launch {
                animProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
                )
            }
            val shakeJob = launch {
                impactShake.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 480, easing = LinearEasing)
                )
            }
            val sparkJob = launch {
                delay(160L)
                sparkBurst.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
                )
            }
            pJob.join()
            shakeJob.join()
            sparkJob.join()
        } else {
            animProgress.snapTo(0f)
            impactShake.snapTo(0f)
            sparkBurst.snapTo(0f)
        }
    }

    val p = animProgress.value
    val shake = impactShake.value
    val sparks = sparkBurst.value
    val accent = Color(style.accentHex)

    val cardScaleY = when {
        !isAllCompleted -> 1f
        style == ExerciseFinishStyle.DONE_CROSSOUT -> 1f + 0.035f * sin(p * PI * 2).toFloat() * shake
        style == ExerciseFinishStyle.CRUSHED -> 1f - 0.10f * sin(p * PI).toFloat() - 0.02f * p
        style == ExerciseFinishStyle.OBLITERATED -> 1f + 0.04f * sin(p * PI * 2).toFloat()
        else -> 1f
    }
    val cardScaleX = when {
        !isAllCompleted -> 1f
        style == ExerciseFinishStyle.DONE_CROSSOUT -> 1f - 0.02f * sin(p * PI * 2).toFloat() * shake
        style == ExerciseFinishStyle.CRUSHED -> 1f + 0.04f * sin(p * PI).toFloat()
        else -> 1f
    }
    val cardTranslateX = if (isAllCompleted) {
        when (style) {
            ExerciseFinishStyle.DONE_CROSSOUT -> sin(shake * PI * 9).toFloat() * 9f * shake
            ExerciseFinishStyle.CRUSHED, ExerciseFinishStyle.OBLITERATED -> sin(shake * PI * 7).toFloat() * 8f * shake
            else -> sin(shake * PI * 5).toFloat() * 4f * shake
        }
    } else {
        0f
    }
    val cardRotationZ = if (isAllCompleted && style == ExerciseFinishStyle.DONE_CROSSOUT) {
        sin(shake * PI * 6).toFloat() * 1.4f * shake
    } else {
        0f
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = cardScaleX
                scaleY = cardScaleY
                translationX = cardTranslateX
                rotationZ = cardRotationZ
                alpha = if (isAllCompleted) 0.94f else 1f
            }
    ) {
        content()

        if (isAllCompleted && p > 0f) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f
                val cy = h * 0.5f

                when (style) {
                    ExerciseFinishStyle.DONE_CROSSOUT -> {
                        // 1. Impact energy flash & cyber glitch scanlines
                        val flashAlpha = ((1f - p) * 0.36f).coerceIn(0f, 0.36f)
                        if (flashAlpha > 0.01f) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(accent.copy(alpha = flashAlpha), Color.Transparent),
                                    center = Offset(cx, cy),
                                    radius = maxOf(w, h) * (0.35f + 0.65f * p)
                                )
                            )
                        }

                        // Glitch horizontal slash streaks during impact
                        if (shake > 0.05f) {
                            listOf(0.22f, 0.48f, 0.74f).forEachIndexed { i, yFrac ->
                                val y = h * yFrac
                                val xStart = w * (if (i % 2 == 0) 0.02f else 0.32f)
                                val xEnd = w * (if (i % 2 == 0) 0.75f else 0.98f)
                                drawLine(
                                    color = Color.White.copy(alpha = 0.55f * shake),
                                    start = Offset(xStart, y),
                                    end = Offset(xEnd, y),
                                    strokeWidth = 2.dp.toPx()
                                )
                            }
                        }

                        // 2. Massive triple-layer neon laser X slashes (outer bloom + bold blade + white hot core)
                        val p1 = (p * 1.65f).coerceIn(0f, 1f)
                        val s1Start = Offset(w * 0.03f, h * 0.08f)
                        val s1End = Offset(w * (0.03f + 0.94f * p1), h * (0.08f + 0.84f * p1))
                        drawLine(accent.copy(alpha = 0.32f), s1Start, s1End, strokeWidth = 18.dp.toPx(), cap = StrokeCap.Square)
                        drawLine(accent.copy(alpha = 0.88f), s1Start, s1End, strokeWidth = 7.dp.toPx(), cap = StrokeCap.Square)
                        drawLine(Color.White.copy(alpha = 0.92f), s1Start, s1End, strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)

                        val p2 = ((p - 0.22f) * 1.65f).coerceIn(0f, 1f)
                        if (p2 > 0f) {
                            val s2Start = Offset(w * 0.97f, h * 0.08f)
                            val s2End = Offset(w * (0.97f - 0.94f * p2), h * (0.08f + 0.84f * p2))
                            drawLine(accent.copy(alpha = 0.32f), s2Start, s2End, strokeWidth = 18.dp.toPx(), cap = StrokeCap.Square)
                            drawLine(accent.copy(alpha = 0.88f), s2Start, s2End, strokeWidth = 7.dp.toPx(), cap = StrokeCap.Square)
                            drawLine(Color.White.copy(alpha = 0.92f), s2Start, s2End, strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
                        }

                        // 3. Expanding shockwave ring + explosive sparks from X center
                        if (sparks > 0f && sparks < 0.99f) {
                            val ringAlpha = (1f - sparks) * 0.85f
                            drawCircle(
                                color = accent.copy(alpha = ringAlpha),
                                radius = maxOf(w, h) * 0.48f * sparks,
                                center = Offset(cx, cy),
                                style = Stroke(width = (5.dp.toPx() * (1f - sparks * 0.7f)).coerceAtLeast(1f))
                            )
                            val sparkCount = 16
                            for (i in 0 until sparkCount) {
                                val angle = (i * 2.0 * PI / sparkCount + 0.18).toFloat()
                                val speed = if (i % 2 == 0) 1.0f else 0.65f
                                val r0 = 10f + maxOf(w, h) * 0.14f * sparks * speed
                                val r1 = 28f + maxOf(w, h) * 0.38f * sparks * speed
                                drawLine(
                                    color = if (i % 3 == 0) Color.White.copy(alpha = ringAlpha) else accent.copy(alpha = ringAlpha),
                                    start = Offset(cx + cos(angle) * r0, cy + sin(angle) * r0 * 0.62f),
                                    end = Offset(cx + cos(angle) * r1, cy + sin(angle) * r1 * 0.62f),
                                    strokeWidth = if (i % 2 == 0) 3.2.dp.toPx() else 2.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        // 4. Glowing center impact emblem
                        drawCircle(
                            color = accent.copy(alpha = 0.25f * p),
                            radius = 16.dp.toPx() * p,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.85f * p),
                            radius = 4.dp.toPx() * p,
                            center = Offset(cx, cy)
                        )
                    }

                    ExerciseFinishStyle.CRUSHED -> {
                        val bandH = h * 0.09f * p
                        drawRect(accent.copy(alpha = 0.28f * p), Offset.Zero, Size(w, bandH))
                        drawRect(accent.copy(alpha = 0.28f * p), Offset(0f, h - bandH), Size(w, bandH))
                        val crack = Path().apply {
                            moveTo(w * 0.08f, h * 0.52f)
                            lineTo(w * (0.08f + 0.24f * p), h * 0.40f)
                            lineTo(w * (0.08f + 0.44f * p), h * 0.62f)
                            lineTo(w * (0.08f + 0.66f * p), h * 0.38f)
                            lineTo(w * (0.08f + 0.84f * p), h * 0.56f)
                        }
                        drawPath(crack, accent.copy(alpha = 0.34f), style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round))
                        drawPath(crack, accent.copy(alpha = 0.92f), style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round))
                        drawPath(crack, Color.White.copy(alpha = 0.75f), style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
                    }

                    ExerciseFinishStyle.OBLITERATED -> {
                        val radius = maxOf(w, h) * 0.68f * p
                        drawCircle(
                            color = accent.copy(alpha = (1f - p) * 0.92f),
                            radius = radius,
                            center = Offset(cx, cy),
                            style = Stroke(width = 6.dp.toPx())
                        )
                        drawLine(accent.copy(alpha = 0.32f), Offset(0f, cy), Offset(w * p, cy), 10.dp.toPx())
                        drawLine(accent.copy(alpha = 0.85f), Offset(0f, cy), Offset(w * p, cy), 3.dp.toPx())
                    }

                    ExerciseFinishStyle.RPE11_MAXED -> {
                        val sweepX = w * p
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, accent.copy(alpha = 0.38f * (1f - p * 0.4f)), Color.Transparent),
                                startX = (sweepX - w * 0.28f).coerceAtLeast(0f),
                                endX = sweepX.coerceAtLeast(1f)
                            )
                        )
                        drawLine(accent.copy(alpha = 0.9f), Offset(0f, h * 0.02f), Offset(w * p, h * 0.02f), 4.dp.toPx())
                        drawLine(accent.copy(alpha = 0.9f), Offset(w, h * 0.98f), Offset(w * (1f - p), h * 0.98f), 4.dp.toPx())
                    }

                    ExerciseFinishStyle.TORCHED -> {
                        val emberH = h * (0.34f * (1f - p * 0.5f))
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, accent.copy(alpha = 0.42f)),
                                startY = h - emberH,
                                endY = h
                            ),
                            topLeft = Offset(0f, h - emberH),
                            size = Size(w, emberH)
                        )
                        drawLine(accent.copy(alpha = 0.32f), Offset(w * 0.04f, cy), Offset(w * (0.04f + 0.92f * p), cy), 10.dp.toPx(), StrokeCap.Round)
                        drawLine(accent.copy(alpha = 0.88f), Offset(w * 0.04f, cy), Offset(w * (0.04f + 0.92f * p), cy), 3.5.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
        }
    }
}

/**
 * Celebratory floating holographic banner & gold starburst played whenever the lifter logs a new PR!
 */
@Composable
fun PrCelebrationOverlay(
    event: PrCelebrationEvent?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val burstProgress = remember(event?.id) { Animatable(0f) }

    LaunchedEffect(event?.id) {
        if (event != null) {
            burstProgress.snapTo(0f)
            burstProgress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
            delay(2400L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = event != null,
        enter = scaleIn(initialScale = 0.72f) + fadeIn(),
        exit = scaleOut(targetScale = 0.9f) + fadeOut(),
        modifier = modifier
    ) {
        event?.let { pr ->
            val p = burstProgress.value
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clickable(onClick = onDismiss)
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val rays = 16
                    for (i in 0 until rays) {
                        val angle = (i * 2.0 * PI / rays).toFloat()
                        val rStart = 20f + 40f * p
                        val rEnd = 55f + 120f * p
                        val alpha = (1f - p).coerceIn(0f, 1f) * 0.95f
                        drawLine(
                            color = CyberColors.GoldTrophy.copy(alpha = alpha),
                            start = Offset(cx + cos(angle) * rStart, cy + sin(angle) * rStart * 0.45f),
                            end = Offset(cx + cos(angle) * rEnd, cy + sin(angle) * rEnd * 0.45f),
                            strokeWidth = 3.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                Surface(
                    shape = CyberCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(2.dp, CyberColors.GoldTrophy),
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        CyberColors.GoldTrophy.copy(alpha = 0.24f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "New PR",
                            tint = CyberColors.GoldTrophy,
                            modifier = Modifier.size(34.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NEW PERSONAL RECORD!",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                letterSpacing = 1.2.sp,
                                color = CyberColors.GoldTrophy
                            )
                            Text(
                                text = "${pr.exerciseName} • ${pr.setLabel}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (pr.est1RmLabel.isNotBlank()) {
                                Text(
                                    text = "Est. 1RM: ${pr.est1RmLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
