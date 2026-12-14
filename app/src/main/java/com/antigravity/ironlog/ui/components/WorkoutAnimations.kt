package com.antigravity.ironlog.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.ironlog.data.model.CompletionAnimationMode
import com.antigravity.ironlog.data.model.SetCompletionAnimationStyle
import com.antigravity.ironlog.data.model.ThemeMode
import com.antigravity.ironlog.data.model.UserPreferences
import com.antigravity.ironlog.ui.theme.CyberColors
import com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Centralized router for resolving which set-completion animation should play
 * given the user's Settings (ON/OFF, Theme Default, Random, or Single).
 */
object SetCompletionAnimationRouter {
    fun resolveStyle(
        preferences: UserPreferences,
        randomSeed: Int = abs(System.nanoTime().toInt())
    ): SetCompletionAnimationStyle? {
        if (!preferences.completionAnimationsEnabled) return null
        return when (preferences.completionAnimationMode) {
            CompletionAnimationMode.THEME_DEFAULT -> preferences.themeMode.defaultAnimation
            CompletionAnimationMode.RANDOM -> {
                val all = SetCompletionAnimationStyle.entries
                all[abs(randomSeed) % all.size]
            }
            CompletionAnimationMode.SINGLE -> preferences.selectedCompletionAnimation
        }
    }
}

data class SetCompleteAnimationEvent(
    val id: Long = System.nanoTime(),
    val exerciseName: String,
    val style: SetCompletionAnimationStyle,
    val originScreenOffset: Offset? = null
)

data class PrCelebrationEvent(
    val id: Long = System.currentTimeMillis(),
    val exerciseName: String,
    val setLabel: String,
    val est1RmLabel: String
)

private val EaseOutBack = Easing { x ->
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val xm1 = x - 1f
    1f + c3 * xm1 * xm1 * xm1 + c1 * xm1 * xm1
}

/**
 * Wraps an ExerciseCard with GPU-accelerated set-completion effects:
 * - HEAVY_SLAM: Bold 'SET COMPLETE' stamp slams down (1.4x -> 1.0x ease-out-back), 3px micro-shake, shockwave ring, fades out after 1s.
 * - RIPPLE_HAPTIC: Dual concentric ripple rings expanding from final checkbox, subtle card flash + light haptic pulse.
 * - CYBERPUNK_OVERDRIVE: Cyan/magenta border flash, 200ms RGB chromatic aberration glitch, 'SET COMPLETE // SYS_LINKED' banner, vertical laser sweep, glowing segmented bar to 100%, glitch-fades out after 900ms.
 * - LASER_X_OUT: Triple-layer neon laser X slashes + spark burst + glitch scanlines.
 */
@Composable
fun ExerciseFinishAnimatedContainer(
    isAllCompleted: Boolean,
    activeEvent: SetCompleteAnimationEvent?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val tokens = LocalRpeThemeTokens.current
    val haptic = LocalHapticFeedback.current
    val style = activeEvent?.style
    val eventId = activeEvent?.id ?: 0L

    val mainProgress = remember { Animatable(0f) }
    val secondaryProgress = remember { Animatable(0f) }
    val stampAlpha = remember { Animatable(0f) }
    val shakeIntensity = remember { Animatable(0f) }

    LaunchedEffect(eventId, isAllCompleted) {
        if (!isAllCompleted || activeEvent == null) {
            mainProgress.snapTo(0f)
            secondaryProgress.snapTo(0f)
            stampAlpha.snapTo(0f)
            shakeIntensity.snapTo(0f)
            return@LaunchedEffect
        }

        mainProgress.snapTo(0f)
        secondaryProgress.snapTo(0f)
        stampAlpha.snapTo(0f)
        shakeIntensity.snapTo(0f)

        when (activeEvent.style) {
            SetCompletionAnimationStyle.HEAVY_SLAM -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                stampAlpha.snapTo(1f)
                shakeIntensity.snapTo(1f)
                val slamJob = launch {
                    mainProgress.animateTo(1f, tween(340, easing = EaseOutBack))
                }
                val ringJob = launch {
                    secondaryProgress.animateTo(1f, tween(540, easing = FastOutSlowInEasing))
                }
                val shakeJob = launch {
                    shakeIntensity.animateTo(0f, tween(320, easing = LinearEasing))
                }
                slamJob.join()
                ringJob.join()
                shakeJob.join()
                delay(1000L)
                stampAlpha.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
            }

            SetCompletionAnimationStyle.RIPPLE_HAPTIC -> {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val r1 = launch {
                    mainProgress.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
                }
                val r2 = launch {
                    delay(140L)
                    secondaryProgress.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
                }
                r1.join()
                r2.join()
            }

            SetCompletionAnimationStyle.CYBERPUNK_OVERDRIVE -> {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                stampAlpha.snapTo(1f)
                // 200ms RGB chromatic glitch phase -> laser sweep + segmented bar -> glitch fade after 900ms
                val glitchJob = launch {
                    shakeIntensity.snapTo(1f)
                    delay(200L)
                    shakeIntensity.animateTo(0f, tween(120, easing = LinearEasing))
                }
                val sweepJob = launch {
                    mainProgress.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
                }
                val barJob = launch {
                    delay(120L)
                    secondaryProgress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
                }
                glitchJob.join()
                sweepJob.join()
                barJob.join()
                delay(320L) // ~900ms total display
                shakeIntensity.snapTo(0.8f)
                stampAlpha.animateTo(0f, tween(220, easing = LinearEasing))
                shakeIntensity.snapTo(0f)
            }

            SetCompletionAnimationStyle.LASER_X_OUT -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                shakeIntensity.snapTo(1f)
                val pJob = launch { mainProgress.animateTo(1f, tween(580, easing = FastOutSlowInEasing)) }
                val sJob = launch { shakeIntensity.animateTo(0f, tween(460, easing = LinearEasing)) }
                val sparkJob = launch {
                    delay(150L)
                    secondaryProgress.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
                }
                pJob.join()
                sJob.join()
                sparkJob.join()
            }

            else -> {
                // GAMIFIED_TOAST, CONFETTI, FLAME_BOLT_BADGE use subtle card pulse here
                mainProgress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            }
        }
    }

    val p = mainProgress.value
    val p2 = secondaryProgress.value
    val sAlpha = stampAlpha.value
    val shake = shakeIntensity.value

    val translateX = when (style) {
        SetCompletionAnimationStyle.HEAVY_SLAM -> sin(shake * PI * 8).toFloat() * 3f * shake
        SetCompletionAnimationStyle.LASER_X_OUT -> sin(shake * PI * 9).toFloat() * 8f * shake
        SetCompletionAnimationStyle.CYBERPUNK_OVERDRIVE -> sin(shake * PI * 12).toFloat() * 4f * shake
        else -> 0f
    }
    val translateY = when (style) {
        SetCompletionAnimationStyle.HEAVY_SLAM -> cos(shake * PI * 6).toFloat() * 3f * shake
        else -> 0f
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = translateX
                translationY = translateY
            }
    ) {
        content()

        // Overlay effects drawn on top of card (non-blocking)
        if (isAllCompleted && activeEvent != null) {
            when (style) {
                SetCompletionAnimationStyle.HEAVY_SLAM -> {
                    val slamAccent = if (tokens.mode == ThemeMode.PASTEL_POP) CyberColors.PastelPlum else MaterialTheme.colorScheme.primary
                    // Expanding center shockwave ring
                    if (p2 > 0f && p2 < 0.99f) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val r = maxOf(size.width, size.height) * 0.55f * p2
                            drawCircle(
                                color = slamAccent.copy(alpha = (1f - p2) * 0.85f),
                                radius = r,
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                style = Stroke(width = (6.dp.toPx() * (1f - p2 * 0.65f)).coerceAtLeast(1.5f))
                            )
                        }
                    }
                    // Bold 'SET COMPLETE' stamp slamming down 1.4x -> 1.0x with ease-out-back
                    if (sAlpha > 0.01f) {
                        val stampScale = 1.4f - 0.4f * p
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer {
                                    scaleX = stampScale
                                    scaleY = stampScale
                                    rotationZ = -5f
                                    alpha = sAlpha
                                }
                        ) {
                            Surface(
                                shape = tokens.buttonShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
                                border = BorderStroke(3.dp, slamAccent)
                            ) {
                                Text(
                                    text = "SET COMPLETE",
                                    fontFamily = tokens.headerFontFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 20.sp,
                                    letterSpacing = 2.2.sp,
                                    color = slamAccent,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                SetCompletionAnimationStyle.RIPPLE_HAPTIC -> {
                    val rippleColor = MaterialTheme.colorScheme.primary
                    if (p < 0.99f || p2 < 0.99f) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            // Subtle brief card background flash
                            val flashAlpha = ((1f - p) * 0.22f).coerceIn(0f, 0.22f)
                            if (flashAlpha > 0.005f) {
                                drawRect(color = rippleColor.copy(alpha = flashAlpha))
                            }
                            // Final checkbox anchor near bottom-right of sets area
                            val anchor = Offset(size.width - 34.dp.toPx(), (size.height - 62.dp.toPx()).coerceAtLeast(size.height * 0.5f))
                            val maxRadius = maxOf(size.width, size.height) * 0.65f
                            if (p > 0f && p < 0.99f) {
                                drawCircle(
                                    color = rippleColor.copy(alpha = (1f - p) * 0.78f),
                                    radius = 12.dp.toPx() + maxRadius * p,
                                    center = anchor,
                                    style = Stroke(width = 3.dp.toPx() * (1f - p * 0.5f))
                                )
                            }
                            if (p2 > 0f && p2 < 0.99f) {
                                drawCircle(
                                    color = rippleColor.copy(alpha = (1f - p2) * 0.65f),
                                    radius = 10.dp.toPx() + maxRadius * 0.85f * p2,
                                    center = anchor,
                                    style = Stroke(width = 2.2.dp.toPx() * (1f - p2 * 0.5f))
                                )
                            }
                        }
                    }
                }

                SetCompletionAnimationStyle.CYBERPUNK_OVERDRIVE -> {
                    if (sAlpha > 0.01f) {
                        // Neon cyan/magenta border flash + vertical laser scanline + horizontal glitch slices
                        Canvas(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = sAlpha }
                        ) {
                            val w = size.width
                            val h = size.height
                            val borderColor = if (((p * 10).toInt() % 2) == 0) CyberColors.NeonCyan else CyberColors.NeonMagenta
                            drawRect(
                                color = borderColor.copy(alpha = 0.85f),
                                style = Stroke(width = 3.dp.toPx())
                            )
                            // Chromatic horizontal glitch slices during 200ms glitch phase
                            if (shake > 0.05f) {
                                val sliceHeights = listOf(0.18f, 0.42f, 0.66f, 0.82f)
                                sliceHeights.forEachIndexed { idx, frac ->
                                    val y = h * frac
                                    val c = if (idx % 2 == 0) CyberColors.NeonCyan else CyberColors.NeonMagenta
                                    drawRect(
                                        color = c.copy(alpha = 0.22f * shake),
                                        topLeft = Offset(if (idx % 2 == 0) 0f else w * 0.14f, y),
                                        size = Size(w * 0.86f, 6.dp.toPx())
                                    )
                                }
                            }
                            // Vertical laser scanline sweeping top -> bottom
                            val scanY = h * p
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, CyberColors.NeonCyan.copy(alpha = 0.45f), Color.White.copy(alpha = 0.85f), Color.Transparent),
                                    startY = (scanY - 22.dp.toPx()).coerceAtLeast(0f),
                                    endY = (scanY + 10.dp.toPx()).coerceAtMost(h)
                                ),
                                topLeft = Offset(0f, (scanY - 22.dp.toPx()).coerceAtLeast(0f)),
                                size = Size(w, 32.dp.toPx())
                            )
                        }

                        // Holographic 'SET COMPLETE // SYS_LINKED' banner + RGB chromatic shadow + segmented bar
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = sAlpha }
                        ) {
                            Surface(
                                shape = CyberButtonShape,
                                color = Color(0xE8070B16),
                                border = BorderStroke(1.5.dp, CyberColors.NeonCyan),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (shake > 0.05f) {
                                            val off = (shake * 4f).roundToInt()
                                            Text(
                                                text = "SET COMPLETE // SYS_LINKED",
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 12.sp,
                                                letterSpacing = 1.1.sp,
                                                color = CyberColors.NeonMagenta.copy(alpha = 0.85f),
                                                modifier = Modifier.offset { IntOffset(-off, 0) }
                                            )
                                            Text(
                                                text = "SET COMPLETE // SYS_LINKED",
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 12.sp,
                                                letterSpacing = 1.1.sp,
                                                color = CyberColors.NeonCyan.copy(alpha = 0.85f),
                                                modifier = Modifier.offset { IntOffset(off, 0) }
                                            )
                                        }
                                        Text(
                                            text = "SET COMPLETE // SYS_LINKED",
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp,
                                            letterSpacing = 1.1.sp,
                                            color = Color.White
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    // Glowing segmented progress bar hitting 100%
                                    val segments = 10
                                    val litCount = (p2 * segments).roundToInt().coerceIn(0, segments)
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        for (i in 0 until segments) {
                                            val lit = i < litCount
                                            val barCol = when {
                                                p2 >= 0.99f -> Color.White
                                                lit && i % 2 == 0 -> CyberColors.NeonCyan
                                                lit -> CyberColors.NeonMagenta
                                                else -> Color(0xFF1F2B44)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(6.dp)
                                                    .background(barCol)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SetCompletionAnimationStyle.LASER_X_OUT -> {
                    val accent = MaterialTheme.colorScheme.primary
                    if (p > 0f) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val w = size.width
                            val h = size.height
                            val cx = w * 0.5f
                            val cy = h * 0.5f

                            val flashAlpha = ((1f - p) * 0.34f).coerceIn(0f, 0.34f)
                            if (flashAlpha > 0.01f) {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(accent.copy(alpha = flashAlpha), Color.Transparent),
                                        center = Offset(cx, cy),
                                        radius = maxOf(w, h) * (0.35f + 0.65f * p)
                                    )
                                )
                            }

                            val p1 = (p * 1.65f).coerceIn(0f, 1f)
                            val s1Start = Offset(w * 0.03f, h * 0.08f)
                            val s1End = Offset(w * (0.03f + 0.94f * p1), h * (0.08f + 0.84f * p1))
                            drawLine(accent.copy(alpha = 0.32f), s1Start, s1End, strokeWidth = 18.dp.toPx(), cap = StrokeCap.Square)
                            drawLine(accent.copy(alpha = 0.88f), s1Start, s1End, strokeWidth = 7.dp.toPx(), cap = StrokeCap.Square)
                            drawLine(Color.White.copy(alpha = 0.92f), s1Start, s1End, strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)

                            val s2p = ((p - 0.22f) * 1.65f).coerceIn(0f, 1f)
                            if (s2p > 0f) {
                                val s2Start = Offset(w * 0.97f, h * 0.08f)
                                val s2End = Offset(w * (0.97f - 0.94f * s2p), h * (0.08f + 0.84f * s2p))
                                drawLine(accent.copy(alpha = 0.32f), s2Start, s2End, strokeWidth = 18.dp.toPx(), cap = StrokeCap.Square)
                                drawLine(accent.copy(alpha = 0.88f), s2Start, s2End, strokeWidth = 7.dp.toPx(), cap = StrokeCap.Square)
                                drawLine(Color.White.copy(alpha = 0.92f), s2Start, s2End, strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
                            }

                            if (p2 > 0f && p2 < 0.99f) {
                                val ringAlpha = (1f - p2) * 0.85f
                                drawCircle(
                                    color = accent.copy(alpha = ringAlpha),
                                    radius = maxOf(w, h) * 0.45f * p2,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 4.dp.toPx() * (1f - p2 * 0.6f))
                                )
                                for (i in 0 until 14) {
                                    val angle = (i * 2.0 * PI / 14).toFloat()
                                    val r0 = 10f + maxOf(w, h) * 0.14f * p2
                                    val r1 = 26f + maxOf(w, h) * 0.36f * p2
                                    drawLine(
                                        color = if (i % 3 == 0) Color.White.copy(alpha = ringAlpha) else accent.copy(alpha = ringAlpha),
                                        start = Offset(cx + cos(angle) * r0, cy + sin(angle) * r0 * 0.6f),
                                        end = Offset(cx + cos(angle) * r1, cy + sin(angle) * r1 * 0.6f),
                                        strokeWidth = 2.6.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}

/**
 * Animated Flame / Lightning Bolt completion badge:
 * Springs in with bounce, flickers for 800ms, then settles into a clean static badge.
 */
@Composable
fun AnimatedCompletionStatusBadge(
    isAllCompleted: Boolean,
    style: SetCompletionAnimationStyle,
    triggerId: Long,
    onClick: () -> Unit
) {
    if (!isAllCompleted) return
    val tokens = LocalRpeThemeTokens.current
    val badgeColor = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        ThemeMode.ABYSSAL_METAL -> CyberColors.BloodGlow
        ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary
    }
    val useFlameOrBolt = style == SetCompletionAnimationStyle.FLAME_BOLT_BADGE
    val iconVector = when {
        useFlameOrBolt && (triggerId % 2L == 0L) -> Icons.Rounded.Whatshot
        useFlameOrBolt -> Icons.Rounded.Bolt
        else -> Icons.Rounded.CheckCircle
    }

    val scaleAnim = remember(triggerId) { Animatable(if (useFlameOrBolt) 0.25f else 1f) }
    var flickerAlpha by remember(triggerId) { mutableStateOf(1f) }

    LaunchedEffect(triggerId, useFlameOrBolt) {
        if (useFlameOrBolt) {
            scaleAnim.snapTo(0.25f)
            val springJob = launch {
                scaleAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
            // Flicker briefly for 800ms, then settle into a crisp static badge
            val steps = 10
            repeat(steps) { idx ->
                flickerAlpha = if (idx % 2 == 0) 0.55f else 1f
                delay(80L)
            }
            flickerAlpha = 1f
            springJob.join()
        } else {
            scaleAnim.snapTo(1f)
            flickerAlpha = 1f
        }
    }

    val fillCol = if (tokens.mode == ThemeMode.PASTEL_POP) CyberColors.PastelButter else badgeColor.copy(alpha = 0.20f)
    Surface(
        onClick = onClick,
        shape = tokens.chipShape,
        color = fillCol,
        border = BorderStroke(tokens.buttonBorderWidth, badgeColor),
        modifier = Modifier.graphicsLayer {
            scaleX = scaleAnim.value
            scaleY = scaleAnim.value
            alpha = flickerAlpha
        }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = iconVector,
                contentDescription = style.stamp,
                tint = badgeColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = style.stamp,
                fontFamily = tokens.headerFontFamily,
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Gamified top floating toast:
 * Slides in at the top showing "+1 Set Completed", rapidly fills a glowing progress bar
 * to 100%, flashes pure white at 100%, and slides smoothly back out.
 */
@Composable
fun GamifiedSetCompleteToast(
    event: SetCompleteAnimationEvent?,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalRpeThemeTokens.current
    var visible by remember(event?.id) { mutableStateOf(false) }
    val fillProgress = remember(event?.id) { Animatable(0f) }
    val whiteFlash = remember(event?.id) { Animatable(0f) }

    LaunchedEffect(event?.id) {
        if (event == null) {
            visible = false
            return@LaunchedEffect
        }
        visible = true
        fillProgress.snapTo(0f)
        whiteFlash.snapTo(0f)
        delay(80L)
        fillProgress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        // Flash pure white at 100%!
        whiteFlash.snapTo(1f)
        whiteFlash.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
        delay(650L)
        visible = false
        delay(280L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible && event != null,
        enter = slideInVertically(initialOffsetY = { -it - 40 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it - 40 }) + fadeOut(),
        modifier = modifier
    ) {
        event?.let { ev ->
            val flash = whiteFlash.value
            val accent = MaterialTheme.colorScheme.primary
            val borderCol = lerpColor(accent, Color.White, flash)
            val barCol = lerpColor(accent, Color.White, flash)

            Surface(
                shape = tokens.cardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(2.dp, borderCol),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Box {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = barCol,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "+1 Set Completed",
                                    fontFamily = tokens.headerFontFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${(fillProgress.value * 100).roundToInt()}%",
                                fontFamily = tokens.numberFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                color = barCol
                            )
                        }
                        if (ev.exerciseName.isNotBlank()) {
                            Text(
                                text = ev.exerciseName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                        // Glowing progress bar that fills rapidly and flashes white at 100%
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(tokens.chipShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fillProgress.value.coerceIn(0f, 1f))
                                    .height(7.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                barCol.copy(alpha = 0.78f),
                                                barCol,
                                                Color.White.copy(alpha = (0.35f + 0.65f * flash).coerceIn(0f, 1f))
                                            )
                                        )
                                    )
                            )
                        }
                    }
                    // Subtle white flash sheen over the entire toast at 100%
                    if (flash > 0.02f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.White.copy(alpha = flash * 0.42f))
                        )
                    }
                }
            }
        }
    }
}

private enum class ConfettiShapeKind { RECT_SHARD, HEART, STAR, CIRCLE, DIAMOND }

private class ConfettiParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val sizePx: Float,
    val color: Color,
    val outlineColor: Color?,
    val shape: ConfettiShapeKind,
    var rotationDeg: Float,
    val rotationSpeedDeg: Float,
    var tiltPhase: Float,
    val tiltSpeed: Float,
    val maxLifeSec: Float,
    var ageSec: Float = 0f
)

/**
 * Full-screen, non-touch-blocking 60fps Canvas confetti fountain overlay.
 * Dynamically pulls colors & shapes from active theme:
 * - Cyberpunk: Neon cyan, magenta, electric yellow rectangles/shards
 * - Pastel Pop: Pastel pink, lavender, butter yellow, cream mini hearts, stars & circles
 * - Abyssal Metal: Crimson red, ash white, charcoal metallic embers/diamonds
 */
@Composable
fun ConfettiBurstCanvasOverlay(
    event: SetCompleteAnimationEvent?,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (event == null) return
    val tokens = LocalRpeThemeTokens.current
    val mode = tokens.mode
    var frameTick by remember(event.id) { mutableLongStateOf(0L) }
    val particles = remember(event.id) { mutableListOf<ConfettiParticle>() }
    var initialized by remember(event.id) { mutableStateOf(false) }
    var canvasSize by remember(event.id) { mutableStateOf(Size.Zero) }

    LaunchedEffect(event.id, canvasSize) {
        if (canvasSize.width <= 0f || canvasSize.height <= 0f) return@LaunchedEffect
        if (!initialized) {
            initialized = true
            particles.clear()
            val rng = Random(event.id)
            val originX = (event.originScreenOffset?.x ?: (canvasSize.width * 0.5f))
                .coerceIn(canvasSize.width * 0.15f, canvasSize.width * 0.85f)
            val originY = (event.originScreenOffset?.y ?: (canvasSize.height * 0.62f))
                .coerceIn(canvasSize.height * 0.25f, canvasSize.height * 0.85f)

            val count = 56
            val palette = tokens.confettiColors
            val outline = if (mode == ThemeMode.PASTEL_POP) CyberColors.PastelPlum else null

            repeat(count) { idx ->
                // Fan/fountain upward arc (-142 deg to -38 deg)
                val spreadAngle = ((-142.0 + rng.nextDouble() * 104.0) * PI / 180.0).toFloat()
                val speed = 620f + rng.nextFloat() * 760f
                val shape = when (mode) {
                    ThemeMode.CYBERPUNK -> if (idx % 3 == 0) ConfettiShapeKind.DIAMOND else ConfettiShapeKind.RECT_SHARD
                    ThemeMode.PASTEL_POP -> when (idx % 3) {
                        0 -> ConfettiShapeKind.HEART
                        1 -> ConfettiShapeKind.STAR
                        else -> ConfettiShapeKind.CIRCLE
                    }
                    ThemeMode.ABYSSAL_METAL -> if (idx % 2 == 0) ConfettiShapeKind.DIAMOND else ConfettiShapeKind.RECT_SHARD
                }
                particles.add(
                    ConfettiParticle(
                        x = originX + (rng.nextFloat() - 0.5f) * 32f,
                        y = originY + (rng.nextFloat() - 0.5f) * 18f,
                        vx = cos(spreadAngle) * speed,
                        vy = sin(spreadAngle) * speed - 180f,
                        sizePx = 11f + rng.nextFloat() * 11f,
                        color = palette[idx % palette.size],
                        outlineColor = outline,
                        shape = shape,
                        rotationDeg = rng.nextFloat() * 360f,
                        rotationSpeedDeg = (rng.nextFloat() - 0.5f) * 540f,
                        tiltPhase = rng.nextFloat() * (2f * PI.toFloat()),
                        tiltSpeed = 5f + rng.nextFloat() * 9f,
                        maxLifeSec = 1.2f + rng.nextFloat() * 0.35f
                    )
                )
            }
        }

        var lastNanos = 0L
        while (particles.isNotEmpty()) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = frameNanos

                val gravity = 1550f
                val drag = 0.985f
                val iter = particles.iterator()
                while (iter.hasNext()) {
                    val pt = iter.next()
                    pt.ageSec += dt
                    pt.vx *= drag
                    pt.vy = pt.vy * drag + gravity * dt
                    pt.x += pt.vx * dt
                    pt.y += pt.vy * dt
                    pt.rotationDeg += pt.rotationSpeedDeg * dt
                    pt.tiltPhase += pt.tiltSpeed * dt
                    if (pt.ageSec >= pt.maxLifeSec || pt.y > canvasSize.height + 60f) {
                        iter.remove()
                    }
                }
                frameTick = frameNanos
            }
        }
        onFinished()
    }

    // Pure passive Canvas (no pointerInput/clickable -> zero touch interception!)
    Canvas(modifier = modifier.fillMaxSize()) {
        if (canvasSize != size) {
            canvasSize = size
        }
        // Read frameTick so Canvas invalidates at 60fps
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        for (pt in particles) {
            val lifeRatio = (pt.ageSec / pt.maxLifeSec).coerceIn(0f, 1f)
            val alpha = if (lifeRatio < 0.65f) 1f else ((1f - lifeRatio) / 0.35f).coerceIn(0f, 1f)
            val tumbleScaleY = cos(pt.tiltPhase).coerceIn(-1f, 1f)
            val safeScaleY = if (abs(tumbleScaleY) < 0.14f) 0.14f else tumbleScaleY

            withTransform({
                translate(left = pt.x, top = pt.y)
                rotate(degrees = pt.rotationDeg, pivot = Offset.Zero)
                scale(scaleX = 1f, scaleY = safeScaleY, pivot = Offset.Zero)
            }) {
                drawConfettiPiece(pt, alpha)
            }
        }
    }
}

private fun DrawScope.drawConfettiPiece(pt: ConfettiParticle, alpha: Float) {
    val s = pt.sizePx
    val fill = pt.color.copy(alpha = alpha)
    when (pt.shape) {
        ConfettiShapeKind.RECT_SHARD -> {
            drawRect(
                color = fill,
                topLeft = Offset(-s * 0.65f, -s * 0.32f),
                size = Size(s * 1.3f, s * 0.64f)
            )
        }
        ConfettiShapeKind.CIRCLE -> {
            drawCircle(color = fill, radius = s * 0.45f, center = Offset.Zero)
            pt.outlineColor?.let {
                drawCircle(color = it.copy(alpha = alpha * 0.7f), radius = s * 0.45f, center = Offset.Zero, style = Stroke(1.5f))
            }
        }
        ConfettiShapeKind.DIAMOND -> {
            val path = Path().apply {
                moveTo(0f, -s * 0.7f)
                lineTo(s * 0.48f, 0f)
                lineTo(0f, s * 0.7f)
                lineTo(-s * 0.48f, 0f)
                close()
            }
            drawPath(path, color = fill)
        }
        ConfettiShapeKind.HEART -> {
            val r = s * 0.52f
            val path = Path().apply {
                moveTo(0f, r * 0.85f)
                cubicTo(-r * 1.3f, r * 0.1f, -r * 1.1f, -r * 0.95f, 0f, -r * 0.25f)
                cubicTo(r * 1.1f, -r * 0.95f, r * 1.3f, r * 0.1f, 0f, r * 0.85f)
                close()
            }
            drawPath(path, color = fill)
            pt.outlineColor?.let {
                drawPath(path, color = it.copy(alpha = alpha * 0.7f), style = Stroke(1.4f))
            }
        }
        ConfettiShapeKind.STAR -> {
            val outer = s * 0.6f
            val inner = s * 0.26f
            val path = Path()
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) outer else inner
                val angle = (-PI / 2.0 + i * PI / 5.0).toFloat()
                val px = cos(angle) * r
                val py = sin(angle) * r
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path, color = fill)
            pt.outlineColor?.let {
                drawPath(path, color = it.copy(alpha = alpha * 0.7f), style = Stroke(1.4f))
            }
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val clamped = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * clamped,
        green = a.green + (b.green - a.green) * clamped,
        blue = a.blue + (b.blue - a.blue) * clamped,
        alpha = a.alpha + (b.alpha - a.alpha) * clamped
    )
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
    val tokens = LocalRpeThemeTokens.current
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
                    shape = tokens.cardShape,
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
                                fontFamily = tokens.headerFontFamily,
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
