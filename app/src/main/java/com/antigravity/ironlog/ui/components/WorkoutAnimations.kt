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
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.ironlog.R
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
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Optional sound-effect audio hook — drop in any SFX/metal roar audio player here.
 */
object AnimationAudioHook {
    var onPlaySetCompleteCue: ((SetCompletionAnimationStyle) -> Unit)? = null
    var onPlayPrBlastCue: (() -> Unit)? = null
}

/**
 * Centralized router resolving which set-completion animation should play
 * given Settings (ON/OFF, Theme Default, Random All, or multi-select Selected Pool).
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
            CompletionAnimationMode.CUSTOM_POOL -> {
                val pool = SetCompletionAnimationStyle.entries.filter {
                    it in preferences.selectedCompletionAnimations
                }
                if (pool.isEmpty()) {
                    preferences.selectedCompletionAnimation
                } else {
                    pool[abs(randomSeed) % pool.size]
                }
            }
        }
    }
}

data class SetCompleteAnimationEvent(
    val id: Long = System.nanoTime(),
    val exerciseName: String,
    val style: SetCompletionAnimationStyle,
    val originScreenOffset: Offset? = null,
    val isWorkoutComplete: Boolean = false
)

data class PrCelebrationEvent(
    val id: Long = System.currentTimeMillis(),
    val exerciseName: String,
    val setLabel: String,
    val est1RmLabel: String,
    val exerciseDone: Boolean = false
)

/**
 * Root-level controller for full-screen non-blocking takeover animations & viewport impact transforms.
 */
@Stable
class FullScreenEffectController {
    var activeSetEvent by mutableStateOf<SetCompleteAnimationEvent?>(null)
        private set
    var activePrEvent by mutableStateOf<PrCelebrationEvent?>(null)
        private set
    var viewportScale by mutableFloatStateOf(1f)
    var viewportShakeX by mutableFloatStateOf(0f)
    var viewportShakeY by mutableFloatStateOf(0f)

    fun triggerSetCompleteAnimation(
        style: SetCompletionAnimationStyle,
        exerciseName: String = "",
        isWorkoutComplete: Boolean = false
    ): SetCompleteAnimationEvent {
        val ev = SetCompleteAnimationEvent(
            exerciseName = exerciseName,
            style = style,
            isWorkoutComplete = isWorkoutComplete
        )
        activeSetEvent = ev
        AnimationAudioHook.onPlaySetCompleteCue?.invoke(style)
        return ev
    }

    fun triggerPrBlast(event: PrCelebrationEvent) {
        activePrEvent = event
        AnimationAudioHook.onPlayPrBlastCue?.invoke()
    }

    fun clearSetEvent(eventId: Long? = null) {
        if (eventId == null || activeSetEvent?.id == eventId) {
            activeSetEvent = null
            resetViewport()
        }
    }

    fun clearPrEvent() {
        activePrEvent = null
        resetViewport()
    }

    fun resetViewport() {
        viewportScale = 1f
        viewportShakeX = 0f
        viewportShakeY = 0f
    }
}

val LocalFullScreenEffectController = staticCompositionLocalOf { FullScreenEffectController() }

private val EaseOutBack = Easing { x ->
    val c1 = 1.95f
    val c3 = c1 + 1f
    val xm1 = x - 1f
    1f + c3 * xm1 * xm1 * xm1 + c1 * xm1 * xm1
}

/**
 * Lightweight card-level feedback pulse on finished exercise cards.
 * All heavy cinematic animations now run full-screen via [FullScreenSetCompletionOverlay].
 */
@Composable
fun ExerciseFinishAnimatedContainer(
    isAllCompleted: Boolean,
    activeEvent: SetCompleteAnimationEvent?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val eventId = activeEvent?.id ?: 0L
    val pulse = remember { Animatable(0f) }

    LaunchedEffect(eventId, isAllCompleted) {
        if (!isAllCompleted || activeEvent == null) {
            pulse.snapTo(0f)
            return@LaunchedEffect
        }
        pulse.snapTo(1f)
        pulse.animateTo(0f, tween(520, easing = FastOutSlowInEasing))
    }

    val p = pulse.value
    Box(modifier = modifier.fillMaxWidth()) {
        content()
        if (isAllCompleted && p > 0.01f) {
            val accent = MaterialTheme.colorScheme.primary
            Canvas(modifier = Modifier.matchParentSize()) {
                drawRect(color = accent.copy(alpha = p * 0.22f))
                drawRect(color = accent.copy(alpha = p * 0.85f), style = Stroke(width = 3.dp.toPx()))
            }
        }
    }
}

/**
 * Explosive spring-bounce completion badge on finished exercise cards.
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
        ThemeMode.FORGE -> Color(0xFFFFB45C)
        ThemeMode.ABYSSAL_METAL -> CyberColors.BloodGlow
        ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary
    }
    val iconVector = when (style) {
        SetCompletionAnimationStyle.HELLFIRE_SKULL,
        SetCompletionAnimationStyle.SCREEN_IGNITION -> Icons.Rounded.Whatshot
        SetCompletionAnimationStyle.ANIME_CHEER -> Icons.Rounded.Favorite
        SetCompletionAnimationStyle.BLAST_DOOR -> Icons.Rounded.Lock
        SetCompletionAnimationStyle.CYBERPUNK_MELTDOWN,
        SetCompletionAnimationStyle.SONIC_DETONATION,
        SetCompletionAnimationStyle.GAMIFIED_TOAST -> Icons.Rounded.Bolt
        else -> Icons.Rounded.CheckCircle
    }

    val scaleAnim = remember(triggerId) { Animatable(if (triggerId != 0L) 0.2f else 1f) }
    LaunchedEffect(triggerId) {
        if (triggerId != 0L) {
            scaleAnim.snapTo(0.2f)
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        } else {
            scaleAnim.snapTo(1f)
        }
    }

    val fillCol = if (tokens.mode == ThemeMode.PASTEL_POP) CyberColors.PastelButter else badgeColor.copy(alpha = 0.24f)
    Surface(
        onClick = onClick,
        shape = tokens.chipShape,
        color = fillCol,
        border = BorderStroke(tokens.buttonBorderWidth, badgeColor),
        modifier = Modifier.graphicsLayer {
            scaleX = scaleAnim.value
            scaleY = scaleAnim.value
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

private enum class FxParticleKind { SPARK, SHARD, ROCK, HEART, STAR, GLITTER, STEAM, EMBER, TRIANGLE }

private class FxParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val sizePx: Float,
    val color: Color,
    val outlineColor: Color? = null,
    val kind: FxParticleKind,
    var rotationDeg: Float = 0f,
    val rotationSpeedDeg: Float = 0f,
    var tiltPhase: Float = 0f,
    val tiltSpeed: Float = 0f,
    val gravity: Float = 900f,
    val drag: Float = 0.985f,
    val maxLifeSec: Float = 1.1f,
    var ageSec: Float = 0f
)

/**
 * TOP-LEVEL FULL-SCREEN 60FPS TAKEOVER OVERLAY (strictly non-touch-blocking / pointer-events: none).
 * Renders above the entire app, drives real-time viewport scale compression & screen shake,
 * and unmounts cleanly in 1.1–1.4 seconds.
 */
@Composable
fun FullScreenSetCompletionOverlay(
    controller: FullScreenEffectController,
    modifier: Modifier = Modifier
) {
    val event = controller.activeSetEvent ?: return
    when (event.style) {
        SetCompletionAnimationStyle.HELLFIRE_SKULL -> HellfireSkullRushOverlay(event, controller, modifier)
        SetCompletionAnimationStyle.IRON_CRUSH -> IronCrushOverlay(event, controller, modifier)
        SetCompletionAnimationStyle.SCREEN_IGNITION -> ScreenIgnitionOverlay(event, controller, modifier)
        SetCompletionAnimationStyle.CYBERPUNK_MELTDOWN -> CyberpunkMeltdownOverlay(event, controller, modifier)
        SetCompletionAnimationStyle.SONIC_DETONATION -> SonicDetonationOverlay(event, controller, modifier)
        SetCompletionAnimationStyle.PINK_SUPERNOVA -> PinkSupernovaOverlay(event, controller, modifier)
        SetCompletionAnimationStyle.ANIME_CHEER -> AnimeCheerOverlay(event, controller, modifier)
        SetCompletionAnimationStyle.BLAST_DOOR -> BlastDoorContainmentOverlay(event, controller, modifier)
        SetCompletionAnimationStyle.GAMIFIED_TOAST -> GamifiedOverdriveOverlay(event, controller, modifier)
        SetCompletionAnimationStyle.LASER_X_OUT -> LaserXOutFullScreenOverlay(event, controller, modifier)
    }
}

// =================================================================================================
// 1. HELLFIRE SKULL RUSH (1.25s — Abyssal Metal Default)
// 0–150ms Ignition (occult rune seal + fiery crimson vignette)
// 150–420ms 3D Skull Rush (horned skull zooms 0.15x -> 1.65x with ±4.5° jitter + embers)
// 420–650ms Screen Collision Climax (damped 8px shake + crimson-orange flash + 48 exploding embers)
// 650–1250ms Dissipate (skull surges past camera 1.95x -> alpha 0, metallic SET COMPLETE // CARNAGE)
// =================================================================================================
@Composable
private fun HellfireSkullRushOverlay(
    event: SetCompleteAnimationEvent,
    controller: FullScreenEffectController,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    var elapsedSec by remember(event.id) { mutableFloatStateOf(0f) }
    var canvasSize by remember(event.id) { mutableStateOf(Size.Zero) }
    val particles = remember(event.id) { mutableListOf<FxParticle>() }
    var burstSpawned by remember(event.id) { mutableStateOf(false) }

    LaunchedEffect(event.id) {
        val totalDuration = 1.25f
        val rng = Random(event.id)
        var lastNanos = 0L
        var peakHapticFired = false
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)

        while (elapsedSec < totalDuration) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = frameNanos
                elapsedSec += dt
                val tMs = elapsedSec * 1000f

                val w = canvasSize.width
                val h = canvasSize.height
                if (w > 0f && h > 0f) {
                    // Ambient rising flame embers during 100–650ms
                    if (tMs in 100f..650f && particles.size < 95) {
                        repeat(2) {
                            particles.add(
                                FxParticle(
                                    x = w * 0.5f + (rng.nextFloat() - 0.5f) * w * 0.45f,
                                    y = h * 0.55f + (rng.nextFloat() - 0.5f) * h * 0.35f,
                                    vx = (rng.nextFloat() - 0.5f) * 320f,
                                    vy = -380f - rng.nextFloat() * 520f,
                                    sizePx = 6f + rng.nextFloat() * 11f,
                                    color = if (rng.nextBoolean()) Color(0xFFFF1E27) else Color(0xFFFF6A00),
                                    kind = FxParticleKind.EMBER,
                                    gravity = -180f,
                                    drag = 0.985f,
                                    maxLifeSec = 0.55f + rng.nextFloat() * 0.4f
                                )
                            )
                        }
                    }

                    // 420ms Climax explosion: 48 fiery embers blasting radially outward!
                    if (tMs >= 420f && !burstSpawned) {
                        burstSpawned = true
                        if (!peakHapticFired) {
                            peakHapticFired = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        repeat(48) { idx ->
                            val ang = (rng.nextDouble() * 2.0 * PI).toFloat()
                            val spd = 480f + rng.nextFloat() * 1350f
                            val c = when (idx % 4) {
                                0 -> Color(0xFFFF1E27)
                                1 -> Color(0xFFFF6A00)
                                2 -> Color(0xFFFFD000)
                                else -> Color(0xFFEAEAEF)
                            }
                            particles.add(
                                FxParticle(
                                    x = w * 0.5f,
                                    y = h * 0.48f,
                                    vx = cos(ang) * spd,
                                    vy = sin(ang) * spd,
                                    sizePx = 7f + rng.nextFloat() * 14f,
                                    color = c,
                                    kind = if (idx % 3 == 0) FxParticleKind.SHARD else FxParticleKind.EMBER,
                                    rotationDeg = rng.nextFloat() * 360f,
                                    rotationSpeedDeg = (rng.nextFloat() - 0.5f) * 780f,
                                    gravity = 420f,
                                    drag = 0.97f,
                                    maxLifeSec = 0.55f + rng.nextFloat() * 0.45f
                                )
                            )
                        }
                    }
                    stepParticles(particles, dt)
                }

                // Viewport shake on collision (420–700ms)
                if (tMs in 420f..700f) {
                    val decay = 1f - ((tMs - 420f) / 280f).coerceIn(0f, 1f)
                    controller.viewportShakeX = sin(tMs * 0.14f) * 8f * density * decay
                    controller.viewportShakeY = cos(tMs * 0.11f) * 6f * density * decay
                    controller.viewportScale = 1f - 0.03f * decay
                } else {
                    controller.resetViewport()
                }
            }
        }
        controller.clearSetEvent(event.id)
    }

    val tMs = elapsedSec * 1000f
    // Skull scale & opacity curve across 4 phases
    val skullScale = when {
        tMs < 140f -> 0.12f
        tMs < 420f -> {
            val u = ((tMs - 140f) / 280f).coerceIn(0f, 1f)
            0.15f + 1.50f * (u * u) // aggressive ease-in rush toward camera!
        }
        tMs < 650f -> {
            val u = ((tMs - 420f) / 230f).coerceIn(0f, 1f)
            1.65f + 0.08f * sin(u * PI.toFloat())
        }
        else -> {
            val u = ((tMs - 650f) / 420f).coerceIn(0f, 1f)
            1.65f + 0.42f * u // surge past camera to 2.07x
        }
    }
    val skullAlpha = when {
        tMs < 130f -> 0f
        tMs < 200f -> ((tMs - 130f) / 70f).coerceIn(0f, 1f)
        tMs < 650f -> 1f
        else -> (1f - (tMs - 650f) / 360f).coerceIn(0f, 1f)
    }
    val skullTilt = if (tMs in 150f..650f) sin(tMs * 0.085f) * 4.5f else 0f

    val runeScale = when {
        tMs < 180f -> 0.30f + 0.72f * (tMs / 180f).coerceIn(0f, 1f)
        tMs < 650f -> 1.02f + 0.18f * ((tMs - 180f) / 470f).coerceIn(0f, 1f)
        else -> 1.20f + 0.45f * ((tMs - 650f) / 600f).coerceIn(0f, 1f)
    }
    val runeAlpha = when {
        tMs < 120f -> (tMs / 120f).coerceIn(0f, 1f)
        tMs < 720f -> 0.95f
        else -> (1f - (tMs - 720f) / 480f).coerceIn(0f, 1f)
    }
    val carnageAlpha = when {
        tMs < 620f -> 0f
        tMs < 730f -> ((tMs - 620f) / 110f).coerceIn(0f, 1f)
        tMs < 1030f -> 1f
        else -> (1f - (tMs - 1030f) / 220f).coerceIn(0f, 1f)
    }
    val carnageScale = if (tMs < 760f) {
        val u = ((tMs - 620f) / 140f).coerceIn(0f, 1f)
        1.45f - 0.45f * EaseOutBack.transform(u)
    } else 1f

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Layer 1: Fiery crimson vignette + rotating occult rune seal + blazing aura + embers
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (canvasSize != size) canvasSize = size
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.48f
            val minDim = minOf(w, h)

            // Fiery crimson vignette
            val vigAlpha = when {
                tMs < 150f -> (tMs / 150f) * 0.72f
                tMs < 950f -> 0.72f
                else -> (1f - (tMs - 950f) / 300f).coerceIn(0f, 1f) * 0.72f
            }
            if (vigAlpha > 0.01f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF280205).copy(alpha = vigAlpha * 0.42f),
                            Color(0xFF7A040E).copy(alpha = vigAlpha * 0.68f),
                            Color(0xFF0A0002).copy(alpha = vigAlpha * 0.92f)
                        ),
                        center = Offset(cx, cy),
                        radius = hypot(w, h) * 0.65f
                    )
                )
            }

            // Rotating Occult Rune Ring (double ring + inverted pentagram + jagged runes)
            if (runeAlpha > 0.01f) {
                val baseR = minDim * 0.42f * runeScale
                val rotDeg = elapsedSec * 195f
                withTransform({
                    translate(cx, cy)
                    rotate(rotDeg, Offset.Zero)
                }) {
                    // Outer & inner crimson ember rings
                    drawCircle(
                        color = Color(0xFFFF6A00).copy(alpha = runeAlpha * 0.42f),
                        radius = baseR,
                        center = Offset.Zero,
                        style = Stroke(12.dp.toPx())
                    )
                    drawCircle(
                        color = Color(0xFFFF1E27).copy(alpha = runeAlpha),
                        radius = baseR,
                        center = Offset.Zero,
                        style = Stroke(3.2.dp.toPx())
                    )
                    drawCircle(
                        color = Color(0xFFFF6A00).copy(alpha = runeAlpha * 0.9f),
                        radius = baseR * 0.80f,
                        center = Offset.Zero,
                        style = Stroke(2.2.dp.toPx())
                    )

                    // Inverted Pentagram geometry
                    val starR = baseR * 0.79f
                    val starPts = (0 until 5).map { i ->
                        // Point down at +90 deg
                        val ang = ((90.0 + i * 72.0) * PI / 180.0).toFloat()
                        Offset(cos(ang) * starR, sin(ang) * starR)
                    }
                    val order = listOf(0, 2, 4, 1, 3, 0)
                    val starPath = Path().apply {
                        moveTo(starPts[order[0]].x, starPts[order[0]].y)
                        for (k in 1 until order.size) {
                            lineTo(starPts[order[k]].x, starPts[order[k]].y)
                        }
                    }
                    drawPath(starPath, Color(0xFFFF6A00).copy(alpha = runeAlpha * 0.4f), style = Stroke(8.dp.toPx()))
                    drawPath(starPath, Color(0xFFFF1E27).copy(alpha = runeAlpha), style = Stroke(2.8.dp.toPx()))

                    // 12 jagged occult runic markings around ring band
                    for (rIdx in 0 until 12) {
                        val a = (rIdx * 30.0 * PI / 180.0).toFloat()
                        val rIn = baseR * 0.83f
                        val rOut = baseR * 0.96f
                        val perp = a + (PI / 2.0).toFloat()
                        val tick = baseR * 0.045f
                        val p0 = Offset(cos(a) * rIn, sin(a) * rIn)
                        val p1 = Offset(cos(a) * rOut, sin(a) * rOut)
                        val pMid = Offset(cos(a) * ((rIn + rOut) * 0.5f), sin(a) * ((rIn + rOut) * 0.5f))
                        val pBranch = Offset(pMid.x + cos(perp) * tick, pMid.y + sin(perp) * tick)
                        drawLine(Color(0xFFFFB703).copy(alpha = runeAlpha * 0.9f), p0, p1, strokeWidth = 2.dp.toPx())
                        drawLine(Color(0xFFFF1E27).copy(alpha = runeAlpha * 0.9f), pMid, pBranch, strokeWidth = 1.8.dp.toPx())
                    }
                }
            }

            // Blazing radial fire glow behind skull
            if (skullAlpha > 0.01f) {
                val fireR = minDim * 0.45f * skullScale.coerceAtMost(1.75f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFD000).copy(alpha = skullAlpha * 0.65f),
                            Color(0xFFFF6A00).copy(alpha = skullAlpha * 0.58f),
                            Color(0xFFFF1E27).copy(alpha = skullAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = fireR
                    ),
                    radius = fireR,
                    center = Offset(cx, cy)
                )
            }

            // Climax collision radial flash (420–620ms)
            if (tMs in 420f..640f) {
                val f = (1f - (tMs - 420f) / 220f).coerceIn(0f, 1f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = f * 0.78f),
                            Color(0xFFFF6A00).copy(alpha = f * 0.62f),
                            Color(0xFFFF1E27).copy(alpha = f * 0.40f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = hypot(w, h) * 0.75f
                    )
                )
            }

            drawParticles(particles)
        }

        // Layer 2: 3D Screaming Horned Skull rushing straight at the user
        if (skullAlpha > 0.01f) {
            Image(
                painter = painterResource(id = R.drawable.rpe11_skull_hellfire_cutout),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(270.dp)
                    .graphicsLayer {
                        cameraDistance = 12f * density
                        scaleX = skullScale
                        scaleY = skullScale
                        rotationZ = skullTilt
                        alpha = skullAlpha
                    }
            )
        }

        // Layer 3: Metallic 'SET COMPLETE // CARNAGE' stamp on settle (620–1250ms)
        if (carnageAlpha > 0.01f) {
            Surface(
                shape = com.antigravity.ironlog.ui.theme.JaggedMetalCardShape,
                color = Color(0xF00B0608),
                border = BorderStroke(3.dp, Color(0xFFFF1E27)),
                shadowElevation = 20.dp,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        scaleX = carnageScale
                        scaleY = carnageScale
                        alpha = carnageAlpha
                    }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x55FF1E27), Color(0x22FF6A00), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 26.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = if (event.isWorkoutComplete) "WORKOUT COMPLETE //" else "SET COMPLETE //",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 3.0.sp,
                        color = Color(0xFFFF6A00)
                    )
                    Text(
                        text = "CARNAGE",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Black,
                        fontSize = 32.sp,
                        letterSpacing = 4.2.sp,
                        color = Color(0xFFEAEAEF)
                    )
                }
            }
        }
    }
}

// =================================================================================================
// 2. IRON CRUSH (1.30s — Full-Screen Heavy Impact)
// Giant forged iron 'SET COMPLETE' slab violently drops from above -> 0.95x viewport crush,
// 11px damped shake, full-screen spiderweb cracks, 85+ sparks/rocks, dissolves into metal shards.
// =================================================================================================
@Composable
private fun IronCrushOverlay(
    event: SetCompleteAnimationEvent,
    controller: FullScreenEffectController,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    var elapsedSec by remember(event.id) { mutableFloatStateOf(0f) }
    var canvasSize by remember(event.id) { mutableStateOf(Size.Zero) }
    val particles = remember(event.id) { mutableListOf<FxParticle>() }
    var impactFired by remember(event.id) { mutableStateOf(false) }
    var shatterFired by remember(event.id) { mutableStateOf(false) }

    LaunchedEffect(event.id) {
        val total = 1.30f
        val rng = Random(event.id)
        var lastNanos = 0L

        while (elapsedSec < total) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = frameNanos
                elapsedSec += dt
                val tMs = elapsedSec * 1000f

                val w = canvasSize.width
                val h = canvasSize.height
                if (w > 0f && h > 0f) {
                    // Impact at 180ms: 85 hot metal sparks, rock chunks & dust plumes!
                    if (tMs >= 180f && !impactFired) {
                        impactFired = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        repeat(85) { idx ->
                            val ang = (rng.nextDouble() * 2.0 * PI).toFloat()
                            val spd = 340f + rng.nextFloat() * 1400f
                            val isRock = idx % 4 == 0
                            val isDust = idx % 5 == 0
                            particles.add(
                                FxParticle(
                                    x = w * (0.15f + rng.nextFloat() * 0.7f),
                                    y = h * 0.5f + (rng.nextFloat() - 0.5f) * 60f,
                                    vx = cos(ang) * spd,
                                    vy = sin(ang) * spd - 220f,
                                    sizePx = if (isDust) 26f + rng.nextFloat() * 28f else if (isRock) 11f + rng.nextFloat() * 12f else 6f + rng.nextFloat() * 10f,
                                    color = when {
                                        isDust -> Color(0xFF9C9CA8).copy(alpha = 0.45f)
                                        isRock -> Color(0xFF4A4A54)
                                        idx % 3 == 0 -> Color.White
                                        idx % 2 == 0 -> Color(0xFFFF8800)
                                        else -> Color(0xFFFF1E27)
                                    },
                                    kind = when {
                                        isDust -> FxParticleKind.STEAM
                                        isRock -> FxParticleKind.ROCK
                                        else -> FxParticleKind.SPARK
                                    },
                                    rotationDeg = rng.nextFloat() * 360f,
                                    rotationSpeedDeg = (rng.nextFloat() - 0.5f) * 820f,
                                    gravity = if (isDust) 160f else 1700f,
                                    drag = if (isDust) 0.96f else 0.985f,
                                    maxLifeSec = 0.75f + rng.nextFloat() * 0.45f
                                )
                            )
                        }
                    }

                    // Dissolve shatter at 620ms into falling iron fragments
                    if (tMs >= 620f && !shatterFired) {
                        shatterFired = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        repeat(36) {
                            particles.add(
                                FxParticle(
                                    x = w * (0.1f + rng.nextFloat() * 0.8f),
                                    y = h * (0.42f + rng.nextFloat() * 0.16f),
                                    vx = (rng.nextFloat() - 0.5f) * 460f,
                                    vy = -120f + rng.nextFloat() * 380f,
                                    sizePx = 14f + rng.nextFloat() * 18f,
                                    color = if (rng.nextBoolean()) Color(0xFF565664) else Color(0xFF282832),
                                    kind = FxParticleKind.ROCK,
                                    rotationDeg = rng.nextFloat() * 360f,
                                    rotationSpeedDeg = (rng.nextFloat() - 0.5f) * 650f,
                                    gravity = 1900f,
                                    drag = 0.99f,
                                    maxLifeSec = 0.65f
                                )
                            )
                        }
                    }
                    stepParticles(particles, dt)
                }

                // Viewport compression (0.95x) + extreme 11px damped shake on impact
                if (tMs in 180f..560f) {
                    val u = ((tMs - 180f) / 380f).coerceIn(0f, 1f)
                    val decay = 1f - u
                    controller.viewportScale = if (tMs < 270f) 0.95f else 0.95f + 0.05f * ((tMs - 270f) / 140f).coerceIn(0f, 1f)
                    controller.viewportShakeX = sin(tMs * 0.16f) * 11f * density * decay
                    controller.viewportShakeY = cos(tMs * 0.13f) * 9f * density * decay
                } else {
                    controller.resetViewport()
                }
            }
        }
        controller.clearSetEvent(event.id)
    }

    val tMs = elapsedSec * 1000f
    val dropProgress = (tMs / 180f).coerceIn(0f, 1f)
    val plateAlpha = when {
        tMs < 620f -> 1f
        else -> (1f - (tMs - 620f) / 420f).coerceIn(0f, 1f)
    }
    val plateYOffset = when {
        tMs < 180f -> -(1f - dropProgress * dropProgress) * 900f
        tMs < 620f -> 0f
        else -> ((tMs - 620f) / 420f).pow(2) * 260f
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (canvasSize != size) canvasSize = size
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val diag = hypot(w, h)

            // Full-screen spiderweb cracked-glass / concrete fracture lines on impact
            if (tMs >= 180f) {
                val crackU = ((tMs - 180f) / 900f).coerceIn(0f, 1f)
                val crackAlpha = (1f - crackU).coerceIn(0f, 1f) * 0.92f
                val flashAlpha = (1f - ((tMs - 180f) / 180f).coerceIn(0f, 1f)) * 0.55f
                if (flashAlpha > 0.01f) {
                    drawRect(Color.White.copy(alpha = flashAlpha))
                }
                val numCracks = 16
                for (i in 0 until numCracks) {
                    val a0 = (i * 2.0 * PI / numCracks + 0.15).toFloat()
                    val len = diag * (0.42f + (i % 3) * 0.14f) * ((tMs - 180f) / 110f).coerceIn(0f, 1f)
                    val p1 = Offset(cx + cos(a0 + 0.09f) * len * 0.35f, cy + sin(a0 + 0.09f) * len * 0.35f)
                    val p2 = Offset(cx + cos(a0 - 0.07f) * len * 0.7f, cy + sin(a0 - 0.07f) * len * 0.7f)
                    val p3 = Offset(cx + cos(a0) * len, cy + sin(a0) * len)
                    drawLine(Color(0xFF050507).copy(alpha = crackAlpha), Offset(cx, cy), p1, 4.dp.toPx())
                    drawLine(Color(0xFFEAEAEF).copy(alpha = crackAlpha * 0.75f), Offset(cx, cy), p1, 2.dp.toPx())
                    drawLine(Color(0xFFFF1E27).copy(alpha = crackAlpha * 0.85f), p1, p2, 2.2.dp.toPx())
                    drawLine(Color(0xFFEAEAEF).copy(alpha = crackAlpha * 0.6f), p2, p3, 1.4.dp.toPx())
                }
                // Shockwave ring
                val ringU = ((tMs - 180f) / 480f).coerceIn(0f, 1f)
                if (ringU < 0.99f) {
                    drawCircle(
                        color = Color(0xFFFF4D2D).copy(alpha = (1f - ringU) * 0.9f),
                        radius = diag * 0.65f * ringU,
                        center = Offset(cx, cy),
                        style = Stroke(12.dp.toPx() * (1f - ringU * 0.65f))
                    )
                }
            }

            drawParticles(particles)
        }

        // Giant Screen-Spanning Forged Iron Plate dropping straight down
        if (plateAlpha > 0.01f) {
            Surface(
                shape = com.antigravity.ironlog.ui.theme.JaggedMetalCardShape,
                color = Color(0xF514141A),
                border = BorderStroke(4.dp, Color(0xFFFF1E27)),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .graphicsLayer {
                        translationY = plateYOffset
                        rotationZ = -2.5f
                        alpha = plateAlpha
                    }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF2B2B34), Color(0xFF14141A), Color(0xFF0A0A0D))
                            )
                        )
                        .padding(vertical = 22.dp, horizontal = 16.dp)
                ) {
                    Text(
                        text = if (event.isWorkoutComplete) "WORKOUT COMPLETE" else "SET COMPLETE",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Black,
                        fontSize = 32.sp,
                        letterSpacing = 3.2.sp,
                        color = Color(0xFFEAEAEF)
                    )
                    Text(
                        text = "IRON CRUSHED",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        letterSpacing = 4.0.sp,
                        color = Color(0xFFFF1E27)
                    )
                }
            }
        }
    }
}

// =================================================================================================
// 3. SCREEN IGNITION (1.28s — Full-Screen Blazing Inferno)
// Fiery shockwave ignites all 4 screen borders, roaring flames crawl inward, 110+ fire embers
// sweep upward across viewport, molten white-hot 'SET COMPLETE' emblem blazes before burning to ash.
// =================================================================================================
@Composable
private fun ScreenIgnitionOverlay(
    event: SetCompleteAnimationEvent,
    controller: FullScreenEffectController,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    var elapsedSec by remember(event.id) { mutableFloatStateOf(0f) }
    var canvasSize by remember(event.id) { mutableStateOf(Size.Zero) }
    val particles = remember(event.id) { mutableListOf<FxParticle>() }
    var waveSpawned by remember(event.id) { mutableStateOf(false) }

    LaunchedEffect(event.id) {
        val total = 1.28f
        val rng = Random(event.id)
        var lastNanos = 0L
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)

        while (elapsedSec < total) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = frameNanos
                elapsedSec += dt
                val tMs = elapsedSec * 1000f

                val w = canvasSize.width
                val h = canvasSize.height
                if (w > 0f && h > 0f) {
                    if (!waveSpawned) {
                        waveSpawned = true
                        repeat(110) { idx ->
                            val isAsh = idx % 5 == 0
                            particles.add(
                                FxParticle(
                                    x = rng.nextFloat() * w,
                                    y = h * (0.55f + rng.nextFloat() * 0.5f),
                                    vx = (rng.nextFloat() - 0.5f) * 260f,
                                    vy = -650f - rng.nextFloat() * 1150f,
                                    sizePx = if (isAsh) 9f + rng.nextFloat() * 10f else 6f + rng.nextFloat() * 14f,
                                    color = when {
                                        isAsh -> Color(0xFF3A3636)
                                        idx % 4 == 0 -> Color(0xFFFFF3B0)
                                        idx % 3 == 0 -> Color(0xFFFF8800)
                                        else -> Color(0xFFFF1E27)
                                    },
                                    kind = if (isAsh) FxParticleKind.ROCK else FxParticleKind.EMBER,
                                    rotationDeg = rng.nextFloat() * 360f,
                                    rotationSpeedDeg = (rng.nextFloat() - 0.5f) * 520f,
                                    gravity = -240f,
                                    drag = 0.985f,
                                    maxLifeSec = 0.75f + rng.nextFloat() * 0.55f
                                )
                            )
                        }
                    }
                    stepParticles(particles, dt)
                }

                if (tMs < 360f) {
                    val decay = 1f - (tMs / 360f)
                    controller.viewportShakeX = sin(tMs * 0.14f) * 6f * density * decay
                    controller.viewportShakeY = cos(tMs * 0.12f) * 5f * density * decay
                } else {
                    controller.resetViewport()
                }
            }
        }
        controller.clearSetEvent(event.id)
    }

    val tMs = elapsedSec * 1000f
    val flameIntensity = when {
        tMs < 180f -> (tMs / 180f).coerceIn(0f, 1f)
        tMs < 760f -> 1f
        else -> (1f - (tMs - 760f) / 520f).coerceIn(0f, 1f)
    }
    val emblemAlpha = when {
        tMs < 110f -> (tMs / 110f).coerceIn(0f, 1f)
        tMs < 820f -> 1f
        else -> (1f - (tMs - 820f) / 420f).coerceIn(0f, 1f)
    }
    val emblemScale = if (tMs < 240f) 1.55f - 0.55f * EaseOutBack.transform((tMs / 240f).coerceIn(0f, 1f)) else 1f

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (canvasSize != size) canvasSize = size
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val diag = hypot(w, h)

            // Initial white-orange flash + expanding volcanic ring
            val flash = (1f - (tMs / 220f).coerceIn(0f, 1f))
            if (flash > 0.01f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = flash * 0.85f),
                            Color(0xFFFF8800).copy(alpha = flash * 0.65f),
                            Color(0xFFFF1E27).copy(alpha = flash * 0.35f)
                        ),
                        center = Offset(cx, cy),
                        radius = diag * 0.72f
                    )
                )
            }
            val waveU = (tMs / 520f).coerceIn(0f, 1f)
            if (waveU < 0.99f) {
                drawCircle(
                    color = Color(0xFFFF6A00).copy(alpha = (1f - waveU) * 0.92f),
                    radius = diag * 0.70f * waveU,
                    center = Offset(cx, cy),
                    style = Stroke(14.dp.toPx() * (1f - waveU * 0.6f))
                )
            }

            // Roaring Hellfire crawling inward from ALL 4 SCREEN BORDERS
            if (flameIntensity > 0.01f) {
                val borderDepth = minOf(w, h) * 0.28f * flameIntensity
                // Bottom roaring flames
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xFFFF6A00).copy(alpha = 0.68f * flameIntensity), Color(0xFFFF1E27).copy(alpha = 0.92f * flameIntensity)),
                        startY = h - borderDepth * 1.45f,
                        endY = h
                    ),
                    topLeft = Offset(0f, h - borderDepth * 1.45f),
                    size = Size(w, borderDepth * 1.45f)
                )
                // Top roaring flames
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFF1E27).copy(alpha = 0.85f * flameIntensity), Color(0xFFFF6A00).copy(alpha = 0.55f * flameIntensity), Color.Transparent),
                        startY = 0f,
                        endY = borderDepth
                    ),
                    topLeft = Offset.Zero,
                    size = Size(w, borderDepth)
                )
                // Left & Right borders
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFFFF1E27).copy(alpha = 0.82f * flameIntensity), Color(0xFFFF6A00).copy(alpha = 0.45f * flameIntensity), Color.Transparent),
                        startX = 0f,
                        endX = borderDepth * 0.85f
                    ),
                    topLeft = Offset.Zero,
                    size = Size(borderDepth * 0.85f, h)
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color(0xFFFF6A00).copy(alpha = 0.45f * flameIntensity), Color(0xFFFF1E27).copy(alpha = 0.82f * flameIntensity)),
                        startX = w - borderDepth * 0.85f,
                        endX = w
                    ),
                    topLeft = Offset(w - borderDepth * 0.85f, 0f),
                    size = Size(borderDepth * 0.85f, h)
                )

                // Animated jagged flame tongues leaping from bottom & top
                val tongues = 14
                val step = w / tongues
                val bottomPath = Path().apply {
                    moveTo(0f, h)
                    for (i in 0..tongues) {
                        val x = i * step
                        val wobble = sin(elapsedSec * 16f + i * 1.7f) * 32.dp.toPx()
                        val tipY = h - (borderDepth * 1.15f + wobble)
                        if (i == 0) lineTo(x, tipY) else {
                            val midX = x - step * 0.5f
                            lineTo(midX, h - borderDepth * 0.35f)
                            lineTo(x, tipY)
                        }
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    bottomPath,
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFFFD166).copy(alpha = 0.72f * flameIntensity), Color(0xFFFF4500).copy(alpha = 0.88f * flameIntensity)),
                        startY = h - borderDepth * 1.5f,
                        endY = h
                    )
                )
            }

            drawParticles(particles)
        }

        // White-hot molten 'SET COMPLETE' metal emblem
        if (emblemAlpha > 0.01f) {
            Surface(
                shape = com.antigravity.ironlog.ui.theme.JaggedMetalCardShape,
                color = Color(0xEC1A0502),
                border = BorderStroke(3.dp, Color(0xFFFFB703)),
                shadowElevation = 22.dp,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        scaleX = emblemScale
                        scaleY = emblemScale
                        alpha = emblemAlpha
                    }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0x99FFF3B0), Color(0x66FF6A00), Color(0x44D90429))
                            )
                        )
                        .padding(horizontal = 28.dp, vertical = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Whatshot,
                        contentDescription = null,
                        tint = Color(0xFFFFF3B0),
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = if (event.isWorkoutComplete) "WORKOUT COMPLETE" else "SET COMPLETE",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Black,
                        fontSize = 28.sp,
                        letterSpacing = 3.0.sp,
                        color = Color.White
                    )
                    Text(
                        text = "INFERNO IGNITED",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        letterSpacing = 3.2.sp,
                        color = Color(0xFFFFD166)
                    )
                }
            }
        }
    }
}

// =================================================================================================
// 4. CYBERPUNK MELTDOWN / OVERDRIVE (1.28s — Full-Screen System Glitch)
// Horizontal screen-tear glitch slices, RGB chromatic split, full-viewport neon laser grid,
// slamming HUD corner brackets, electric neon arcs, 'SET COMPLETE // MAXIMUM OVERDRIVE' + 12-seg bar.
// =================================================================================================
@Composable
private fun CyberpunkMeltdownOverlay(
    event: SetCompleteAnimationEvent,
    controller: FullScreenEffectController,
    modifier: Modifier = Modifier
) {
    val pulseMain = MaterialTheme.colorScheme.primary
    val pulseLight = MaterialTheme.colorScheme.secondary
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    var elapsedSec by remember(event.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(event.id) {
        val total = 1.28f
        var lastNanos = 0L
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        while (elapsedSec < total) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = frameNanos
                elapsedSec += dt
                val tMs = elapsedSec * 1000f

                val glitchActive = tMs < 320f || tMs > 1000f
                if (glitchActive) {
                    controller.viewportShakeX = sin(tMs * 0.24f) * 9f * density
                    controller.viewportShakeY = cos(tMs * 0.19f) * 3.5f * density
                } else {
                    controller.resetViewport()
                }
            }
        }
        controller.clearSetEvent(event.id)
    }

    val tMs = elapsedSec * 1000f
    val masterAlpha = when {
        tMs < 70f -> (tMs / 70f).coerceIn(0f, 1f)
        tMs < 1020f -> 1f
        else -> (1f - (tMs - 1020f) / 260f).coerceIn(0f, 1f)
    }
    val glitchStrength = when {
        tMs < 320f -> 1f - (tMs / 320f) * 0.4f
        tMs > 980f -> ((tMs - 980f) / 300f).coerceIn(0f, 1f)
        else -> 0.18f
    }
    val sweepU = (tMs / 780f).coerceIn(0f, 1f)
    val barU = ((tMs - 140f) / 560f).coerceIn(0f, 1f)
    val bracketU = EaseOutBack.transform((tMs / 240f).coerceIn(0f, 1f))

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = masterAlpha },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Dark CRT overlay tint + scanlines
            drawRect(Color(0x88040812))
            val gridCols = 8
            val gridRows = 14
            for (c in 1 until gridCols) {
                val x = w * (c.toFloat() / gridCols)
                drawLine(pulseMain.copy(alpha = 0.16f), Offset(x, 0f), Offset(x, h), 1.dp.toPx())
            }
            for (r in 1 until gridRows) {
                val y = h * (r.toFloat() / gridRows)
                drawLine(pulseLight.copy(alpha = 0.14f), Offset(0f, y), Offset(w, y), 1.dp.toPx())
            }

            // Strobing full-viewport neon perimeter frame
            val frameCol = when (((tMs / 65f).toInt()) % 3) {
                0 -> pulseMain
                1 -> pulseLight
                else -> CyberColors.CyberVolt
            }
            drawRect(color = frameCol.copy(alpha = 0.9f), style = Stroke(5.dp.toPx()))

            // Giant slamming HUD corner brackets from screen edges
            val pad = (1f - bracketU) * 110.dp.toPx() + 18.dp.toPx()
            val bLen = 46.dp.toPx()
            val bStroke = 4.5.dp.toPx()
            // TL
            drawLine(pulseMain, Offset(pad, pad), Offset(pad + bLen, pad), bStroke)
            drawLine(pulseMain, Offset(pad, pad), Offset(pad, pad + bLen), bStroke)
            // TR
            drawLine(pulseLight, Offset(w - pad, pad), Offset(w - pad - bLen, pad), bStroke)
            drawLine(pulseLight, Offset(w - pad, pad), Offset(w - pad, pad + bLen), bStroke)
            // BL
            drawLine(pulseLight, Offset(pad, h - pad), Offset(pad + bLen, h - pad), bStroke)
            drawLine(pulseLight, Offset(pad, h - pad), Offset(pad, h - pad - bLen), bStroke)
            // BR
            drawLine(pulseMain, Offset(w - pad, h - pad), Offset(w - pad - bLen, h - pad), bStroke)
            drawLine(pulseMain, Offset(w - pad, h - pad), Offset(w - pad, h - pad - bLen), bStroke)

            // Violent horizontal glitch slices & digital static bars
            if (glitchStrength > 0.15f) {
                val slices = listOf(0.08f, 0.19f, 0.31f, 0.48f, 0.63f, 0.76f, 0.88f)
                slices.forEachIndexed { idx, frac ->
                    val shift = sin(tMs * 0.09f + idx * 2.1f) * 36.dp.toPx()
                    val y = h * frac
                    val col = when (idx % 3) {
                        0 -> pulseMain
                        1 -> pulseLight
                        else -> CyberColors.CyberVolt
                    }
                    drawRect(
                        color = col.copy(alpha = 0.34f * glitchStrength),
                        topLeft = Offset(shift.coerceAtLeast(0f), y),
                        size = Size(w * 0.85f, (6 + (idx % 4) * 3).dp.toPx())
                    )
                }
            }

            // Giant vertical neon laser sweep across full viewport
            val scanY = h * sweepU
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, pulseLight.copy(alpha = 0.45f), pulseMain.copy(alpha = 0.9f), Color.White, Color.Transparent),
                    startY = (scanY - 38.dp.toPx()).coerceAtLeast(0f),
                    endY = (scanY + 18.dp.toPx()).coerceAtMost(h)
                ),
                topLeft = Offset(0f, (scanY - 38.dp.toPx()).coerceAtLeast(0f)),
                size = Size(w, 56.dp.toPx())
            )
        }

        // Massive RGB-Split Holographic Banner + 12-Segment Overdrive Bar
        Surface(
            shape = CyberButtonShape,
            color = Color(0xF2050914),
            border = BorderStroke(2.5.dp, if (barU >= 0.99f) Color.White else pulseMain),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val offX = (glitchStrength * 10f).roundToInt()
                    val offY = (glitchStrength * 3f).roundToInt()
                    Text(
                        text = if (event.isWorkoutComplete) "WORKOUT COMPLETE" else "SET COMPLETE",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 24.sp,
                        letterSpacing = 2.0.sp,
                        color = pulseLight.copy(alpha = 0.9f),
                        modifier = Modifier.offset { IntOffset(-offX, offY) }
                    )
                    Text(
                        text = if (event.isWorkoutComplete) "WORKOUT COMPLETE" else "SET COMPLETE",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 24.sp,
                        letterSpacing = 2.0.sp,
                        color = pulseMain.copy(alpha = 0.9f),
                        modifier = Modifier.offset { IntOffset(offX, -offY) }
                    )
                    Text(
                        text = if (event.isWorkoutComplete) "WORKOUT COMPLETE" else "SET COMPLETE",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 24.sp,
                        letterSpacing = 2.0.sp,
                        color = Color.White
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "// MAXIMUM OVERDRIVE [0xFF]",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 2.0.sp,
                    color = CyberColors.CyberVolt
                )
                Spacer(Modifier.height(12.dp))
                val segments = 12
                val litCount = (barU * segments).roundToInt().coerceIn(0, segments)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    for (i in 0 until segments) {
                        val lit = i < litCount
                        val c = when {
                            barU >= 0.99f -> Color.White
                            lit && i % 3 == 0 -> pulseMain
                            lit && i % 3 == 1 -> pulseLight
                            lit -> CyberColors.CyberVolt
                            else -> Color(0xFF1B243A)
                        }
                        Box(Modifier.weight(1f).height(10.dp).background(c))
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 5. SONIC DETONATION / SONIC BOOM (1.20s — Full-Screen Shockwave & Shatter)
// 0–85ms: Tension compress entire app to 0.95x
// 85ms+: Snap back to 1.0x + blinding electric-blue energy flash + triple concentric shockwaves
//        scaling 0.2x -> 2.6x + radial shatter lines + 70 geometric force shards + 3D 'SET COMPLETE!' pop.
// =================================================================================================
@Composable
private fun SonicDetonationOverlay(
    event: SetCompleteAnimationEvent,
    controller: FullScreenEffectController,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    var elapsedSec by remember(event.id) { mutableFloatStateOf(0f) }
    var canvasSize by remember(event.id) { mutableStateOf(Size.Zero) }
    val particles = remember(event.id) { mutableListOf<FxParticle>() }
    var detonated by remember(event.id) { mutableStateOf(false) }

    LaunchedEffect(event.id) {
        val total = 1.20f
        val rng = Random(event.id)
        var lastNanos = 0L

        while (elapsedSec < total) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = frameNanos
                elapsedSec += dt
                val tMs = elapsedSec * 1000f

                val w = canvasSize.width
                val h = canvasSize.height
                if (tMs < 85f) {
                    // Tension compression to 0.95x!
                    val u = (tMs / 85f).coerceIn(0f, 1f)
                    controller.viewportScale = 1f - 0.05f * u
                    controller.viewportShakeX = 0f
                    controller.viewportShakeY = 0f
                } else {
                    if (!detonated && w > 0f && h > 0f) {
                        detonated = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        repeat(72) { idx ->
                            val ang = (rng.nextDouble() * 2.0 * PI).toFloat()
                            val spd = 650f + rng.nextFloat() * 1750f
                            val col = when (idx % 4) {
                                0 -> Color(0xFF00E5FF)
                                1 -> Color(0xFF2979FF)
                                2 -> Color.White
                                else -> Color(0xFF80D8FF)
                            }
                            particles.add(
                                FxParticle(
                                    x = w * 0.5f,
                                    y = h * 0.5f,
                                    vx = cos(ang) * spd,
                                    vy = sin(ang) * spd,
                                    sizePx = 10f + rng.nextFloat() * 16f,
                                    color = col,
                                    kind = if (idx % 2 == 0) FxParticleKind.TRIANGLE else FxParticleKind.SHARD,
                                    rotationDeg = rng.nextFloat() * 360f,
                                    rotationSpeedDeg = (rng.nextFloat() - 0.5f) * 980f,
                                    gravity = 120f,
                                    drag = 0.975f,
                                    maxLifeSec = 0.65f + rng.nextFloat() * 0.35f
                                )
                            )
                        }
                    }
                    if (w > 0f && h > 0f) stepParticles(particles, dt)

                    val snapU = ((tMs - 85f) / 280f).coerceIn(0f, 1f)
                    val decay = 1f - snapU
                    controller.viewportScale = 1f + 0.025f * sin(snapU * PI.toFloat())
                    controller.viewportShakeX = sin(tMs * 0.19f) * 8f * density * decay
                    controller.viewportShakeY = cos(tMs * 0.15f) * 7f * density * decay
                }
            }
        }
        controller.clearSetEvent(event.id)
    }

    val tMs = elapsedSec * 1000f
    val postMs = (tMs - 85f).coerceAtLeast(0f)
    val ring1 = (postMs / 480f).coerceIn(0f, 1f)
    val ring2 = ((postMs - 90f) / 500f).coerceIn(0f, 1f)
    val ring3 = ((postMs - 170f) / 520f).coerceIn(0f, 1f)

    val textPopU = (postMs / 220f).coerceIn(0f, 1f)
    val textScale = if (postMs <= 0f) 0.4f else 0.5f + 0.58f * EaseOutBack.transform(textPopU)
    val textAlpha = when {
        postMs <= 0f -> 0f
        postMs < 620f -> 1f
        else -> (1f - (postMs - 620f) / 380f).coerceIn(0f, 1f)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (canvasSize != size) canvasSize = size
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val diag = hypot(w, h)

            if (postMs > 0f) {
                // Blinding electric-blue & white energy burst flash
                val flash = (1f - (postMs / 210f).coerceIn(0f, 1f))
                if (flash > 0.01f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = flash * 0.92f), Color(0xFF00E5FF).copy(alpha = flash * 0.72f), Color(0xFF2979FF).copy(alpha = flash * 0.35f)),
                            center = Offset(cx, cy),
                            radius = diag * 0.78f
                        )
                    )
                }

                // Concentric electric-blue sonic shockwaves scaling 0.2x -> 2.6x
                fun drawWave(u: Float, col: Color, widthDp: Float) {
                    if (u in 0.001f..0.99f) {
                        val r = minOf(w, h) * (0.12f + 1.35f * u)
                        drawCircle(
                            color = col.copy(alpha = (1f - u) * 0.95f),
                            radius = r,
                            center = Offset(cx, cy),
                            style = Stroke(width = (widthDp.dp.toPx() * (1f - u * 0.65f)).coerceAtLeast(2f))
                        )
                        // Inner refraction halo ring
                        drawCircle(
                            color = Color.White.copy(alpha = (1f - u) * 0.55f),
                            radius = (r - 10.dp.toPx()).coerceAtLeast(4f),
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
                drawWave(ring1, Color(0xFF00E5FF), 16f)
                drawWave(ring2, Color(0xFF2979FF), 11f)
                drawWave(ring3, Color.White, 6f)

                // Radial kinetic shatter lines across the full viewport
                val shatterU = (postMs / 650f).coerceIn(0f, 1f)
                if (shatterU < 0.98f) {
                    val alpha = (1f - shatterU) * 0.85f
                    for (i in 0 until 20) {
                        val ang = (i * 2.0 * PI / 20).toFloat()
                        val r0 = diag * 0.12f * shatterU
                        val r1 = diag * (0.28f + 0.55f * shatterU)
                        drawLine(
                            color = if (i % 2 == 0) Color.White.copy(alpha = alpha) else Color(0xFF00E5FF).copy(alpha = alpha),
                            start = Offset(cx + cos(ang) * r0, cy + sin(ang) * r0),
                            end = Offset(cx + cos(ang) * r1, cy + sin(ang) * r1),
                            strokeWidth = if (i % 3 == 0) 3.dp.toPx() else 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            drawParticles(particles)
        }

        // Kinetic 3D 'SET COMPLETE!' pop with electric motion-blur ghost echoes
        if (textAlpha > 0.01f) {
            val blurSpread = ((1f - textPopU) * 18f).roundToInt()
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.graphicsLayer {
                    scaleX = textScale
                    scaleY = textScale
                    alpha = textAlpha
                }
            ) {
                if (blurSpread > 1) {
                    Text(
                        text = if (event.isWorkoutComplete) "WORKOUT COMPLETE!" else "SET COMPLETE!",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Black,
                        fontSize = 36.sp,
                        letterSpacing = 2.0.sp,
                        color = Color(0xFF2979FF).copy(alpha = 0.55f),
                        modifier = Modifier.offset { IntOffset(-blurSpread, 0) }
                    )
                    Text(
                        text = if (event.isWorkoutComplete) "WORKOUT COMPLETE!" else "SET COMPLETE!",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Black,
                        fontSize = 36.sp,
                        letterSpacing = 2.0.sp,
                        color = Color(0xFF00E5FF).copy(alpha = 0.55f),
                        modifier = Modifier.offset { IntOffset(blurSpread, 0) }
                    )
                }
                Surface(
                    shape = CyberButtonShape,
                    color = Color(0xE8041226),
                    border = BorderStroke(3.dp, Color(0xFF00E5FF)),
                    shadowElevation = 20.dp
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = if (event.isWorkoutComplete) "WORKOUT COMPLETE!" else "SET COMPLETE!",
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Black,
                            fontSize = 30.sp,
                            letterSpacing = 1.8.sp,
                            color = Color.White
                        )
                        Text(
                            text = "SONIC DETONATION",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            letterSpacing = 3.2.sp,
                            color = Color(0xFF00E5FF)
                        )
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 6. PINK SUPERNOVA (1.38s — Full-Screen Extreme Kawaii Blast — Pastel Pop Default)
// Huge pink-and-gold burst, concentric shockwaves of hearts/stars/glitter, pastel ribbons,
// 120+ raining hearts, holographic glitter & stars, bubbly 'SET COMPLETED! 💖' banner.
// =================================================================================================
@Composable
private fun PinkSupernovaOverlay(
    event: SetCompleteAnimationEvent,
    controller: FullScreenEffectController,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var elapsedSec by remember(event.id) { mutableFloatStateOf(0f) }
    var canvasSize by remember(event.id) { mutableStateOf(Size.Zero) }
    val particles = remember(event.id) { mutableListOf<FxParticle>() }
    var spawned by remember(event.id) { mutableStateOf(false) }

    LaunchedEffect(event.id) {
        val total = 1.38f
        val rng = Random(event.id)
        var lastNanos = 0L
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)

        while (elapsedSec < total) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = frameNanos
                elapsedSec += dt

                val w = canvasSize.width
                val h = canvasSize.height
                if (w > 0f && h > 0f) {
                    if (!spawned) {
                        spawned = true
                        val palette = listOf(
                            Color(0xFFFF66B2),
                            Color(0xFFFF99C8),
                            Color(0xFFB8A4F7),
                            Color(0xFFFFF0A6),
                            Color(0xFFFFD700),
                            Color(0xFFFFF9F2)
                        )
                        // 70 center supernova radial burst hearts/stars/glitter
                        repeat(70) { idx ->
                            val ang = (rng.nextDouble() * 2.0 * PI).toFloat()
                            val spd = 420f + rng.nextFloat() * 1350f
                            val kind = when (idx % 3) {
                                0 -> FxParticleKind.HEART
                                1 -> FxParticleKind.STAR
                                else -> FxParticleKind.GLITTER
                            }
                            particles.add(
                                FxParticle(
                                    x = w * 0.5f,
                                    y = h * 0.5f,
                                    vx = cos(ang) * spd,
                                    vy = sin(ang) * spd - 140f,
                                    sizePx = 14f + rng.nextFloat() * 16f,
                                    color = palette[idx % palette.size],
                                    outlineColor = CyberColors.PastelPlum,
                                    kind = kind,
                                    rotationDeg = rng.nextFloat() * 360f,
                                    rotationSpeedDeg = (rng.nextFloat() - 0.5f) * 620f,
                                    tiltPhase = rng.nextFloat() * 6.28f,
                                    tiltSpeed = 8f + rng.nextFloat() * 8f,
                                    gravity = 920f,
                                    drag = 0.98f,
                                    maxLifeSec = 1.05f + rng.nextFloat() * 0.35f
                                )
                            )
                        }
                        // 55 top-to-bottom raining pastel hearts, stars & holographic flakes
                        repeat(55) { idx ->
                            val kind = when (idx % 3) {
                                0 -> FxParticleKind.HEART
                                1 -> FxParticleKind.STAR
                                else -> FxParticleKind.GLITTER
                            }
                            particles.add(
                                FxParticle(
                                    x = rng.nextFloat() * w,
                                    y = -40f - rng.nextFloat() * h * 0.25f,
                                    vx = (rng.nextFloat() - 0.5f) * 240f,
                                    vy = 480f + rng.nextFloat() * 760f,
                                    sizePx = 12f + rng.nextFloat() * 15f,
                                    color = palette[idx % palette.size],
                                    outlineColor = CyberColors.PastelPlum,
                                    kind = kind,
                                    rotationDeg = rng.nextFloat() * 360f,
                                    rotationSpeedDeg = (rng.nextFloat() - 0.5f) * 480f,
                                    tiltPhase = rng.nextFloat() * 6.28f,
                                    tiltSpeed = 7f + rng.nextFloat() * 9f,
                                    gravity = 640f,
                                    drag = 0.992f,
                                    maxLifeSec = 1.15f + rng.nextFloat() * 0.25f
                                )
                            )
                        }
                    }
                    stepParticles(particles, dt)
                }
            }
        }
        controller.clearSetEvent(event.id)
    }

    val tMs = elapsedSec * 1000f
    val bannerPop = EaseOutBack.transform((tMs / 280f).coerceIn(0f, 1f))
    val bannerAlpha = when {
        tMs < 940f -> 1f
        else -> (1f - (tMs - 940f) / 360f).coerceIn(0f, 1f)
    }
    val bannerScale = when {
        tMs < 280f -> 0.25f + 0.80f * bannerPop
        tMs < 940f -> 1.05f + 0.04f * sin(tMs * 0.015f)
        else -> 1.05f + 0.25f * ((tMs - 940f) / 360f)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (canvasSize != size) canvasSize = size
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val diag = hypot(w, h)

            // Pink-and-gold radial supernova burst flash
            val flash = (1f - (tMs / 320f).coerceIn(0f, 1f))
            if (flash > 0.01f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = flash * 0.85f),
                            Color(0xFFFF99C8).copy(alpha = flash * 0.72f),
                            Color(0xFFFFD700).copy(alpha = flash * 0.48f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = diag * 0.75f
                    )
                )
            }

            // Concentric sparkling shockwave rings
            val r1 = (tMs / 620f).coerceIn(0f, 1f)
            if (r1 < 0.99f) {
                drawCircle(
                    color = Color(0xFFFF66B2).copy(alpha = (1f - r1) * 0.85f),
                    radius = diag * 0.72f * r1,
                    center = Offset(cx, cy),
                    style = Stroke(12.dp.toPx() * (1f - r1 * 0.55f))
                )
            }
            val r2 = ((tMs - 110f) / 640f).coerceIn(0f, 1f)
            if (r2 in 0.001f..0.99f) {
                drawCircle(
                    color = Color(0xFFFFD700).copy(alpha = (1f - r2) * 0.9f),
                    radius = diag * 0.65f * r2,
                    center = Offset(cx, cy),
                    style = Stroke(8.dp.toPx() * (1f - r2 * 0.55f))
                )
            }

            // Giant swirling pastel ribbons sweeping across the viewport
            val ribbonAlpha = (1f - (tMs / 1150f).coerceIn(0f, 1f)) * 0.78f
            if (ribbonAlpha > 0.02f) {
                val ribbonCols = listOf(Color(0xFFFF85C0), Color(0xFFB8A4F7), Color(0xFFFFF0A6))
                ribbonCols.forEachIndexed { idx, col ->
                    val path = Path().apply {
                        val yBase = h * (0.24f + idx * 0.26f)
                        moveTo(-20f, yBase)
                        val steps = 8
                        for (s in 1..steps) {
                            val x = w * (s.toFloat() / steps)
                            val wave = sin(s * 1.15f + elapsedSec * 9f + idx * 1.8f) * 38.dp.toPx()
                            lineTo(x, yBase + wave)
                        }
                    }
                    drawPath(path, col.copy(alpha = ribbonAlpha), style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
                }
            }

            // Huge flashing starbursts in corners
            if (tMs < 900f) {
                val sbAlpha = sin(((tMs / 900f) * PI).toFloat()).coerceIn(0f, 1f) * 0.95f
                val spots = listOf(
                    Offset(w * 0.16f, h * 0.22f),
                    Offset(w * 0.84f, h * 0.25f),
                    Offset(w * 0.18f, h * 0.78f),
                    Offset(w * 0.82f, h * 0.75f)
                )
                spots.forEachIndexed { idx, pt ->
                    drawSparkleBurst(pt, (28f + (idx % 2) * 14f).dp.toPx(), if (idx % 2 == 0) Color(0xFFFFD700) else Color(0xFFFF66B2), sbAlpha)
                }
            }

            drawParticles(particles)
        }

        // Bubbly 'SET COMPLETED! 💖' retro-pop banner
        if (bannerAlpha > 0.01f) {
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                color = CyberColors.PastelCream,
                border = BorderStroke(3.dp, CyberColors.PastelPlum),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        scaleX = bannerScale
                        scaleY = bannerScale
                        alpha = bannerAlpha
                    }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFFFD6EB), Color(0xFFFFF9F2), Color(0xFFFFF0A6))
                            )
                        )
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = if (event.isWorkoutComplete) "WORKOUT COMPLETED! 💖" else "SET COMPLETED! 💖",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Black,
                        fontSize = 24.sp,
                        color = CyberColors.PastelPlum
                    )
                    Text(
                        text = "✦ PINK SUPERNOVA ✦",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.6.sp,
                        color = Color(0xFFD94A8C)
                    )
                }
            }
        }
    }
}

// =================================================================================================
// 6B. ANIME CHEER CELEBRATION (1.20s — Full-Screen Celebratory Anime Takeover)
// - Anime girl in striped blue-and-white cropped pajama set with both arms raised cheering
// - Bouncy squash-and-stretch entrance (0.9x -> 1.05x -> 1.0x) + dynamic anime secondary sway
// - 48 popping pastel pink/magenta hearts & glowing golden 5-point stars bursting radially from
//   her center & raised hands with springy pop scale-in, twinkle/shimmer, streaming glitter trails,
//   buoyant upward drift, 46 tiny twinkling sparks, and 6 spiraling pastel confetti ribbons
// - Bouncy glowing 'SET COMPLETE! 💖' top banner with soft drop shadow
// - Strictly non-touch-blocking (pointer-events: none), 60fps Canvas, unmounts cleanly at 1.20s
// =================================================================================================
private class AnimeBurstItem(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val baseSizePx: Float,
    val isHeart: Boolean,
    val fillColor: Color,
    val glowColor: Color,
    val outlineColor: Color,
    var rotationDeg: Float,
    val rotationSpeedDeg: Float,
    val shimmerFreq: Float,
    val shimmerPhase: Float,
    val delaySec: Float,
    val maxLifeSec: Float,
    var ageSec: Float = 0f,
    val trail: ArrayDeque<Offset> = ArrayDeque(6)
)

private class AnimeTwinkleSpark(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radiusPx: Float,
    val color: Color,
    val twinkleFreq: Float,
    val twinklePhase: Float,
    val maxLifeSec: Float,
    var ageSec: Float = 0f
)

@Composable
private fun AnimeCheerOverlay(
    event: SetCompleteAnimationEvent,
    controller: FullScreenEffectController,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    var elapsedSec by remember(event.id) { mutableFloatStateOf(0f) }
    var canvasSize by remember(event.id) { mutableStateOf(Size.Zero) }
    val burstItems = remember(event.id) { mutableListOf<AnimeBurstItem>() }
    val twinkleSparks = remember(event.id) { mutableListOf<AnimeTwinkleSpark>() }
    var spawned by remember(event.id) { mutableStateOf(false) }

    LaunchedEffect(event.id) {
        val totalDuration = 1.20f
        val rng = Random(event.id)
        var lastNanos = 0L
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)

        while (elapsedSec < totalDuration) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = frameNanos
                elapsedSec += dt

                val w = canvasSize.width
                val h = canvasSize.height
                if (w > 0f && h > 0f) {
                    if (!spawned) {
                        spawned = true
                        val heartPalette = listOf(
                            Color(0xFFFF6EB4),
                            Color(0xFFFF409A),
                            Color(0xFFFF99CC),
                            Color(0xFFE84393),
                            Color(0xFFFF85C2)
                        )
                        val starPalette = listOf(
                            Color(0xFFFFD700),
                            Color(0xFFFFE65C),
                            Color(0xFFFFC107),
                            Color(0xFFFFF099)
                        )
                        val sparkPalette = listOf(
                            Color.White,
                            Color(0xFFFFE66D),
                            Color(0xFFFF85C2),
                            Color(0xFFB8A4F7),
                            Color(0xFF7AD7F0)
                        )

                        // Three emitters aligned to her full-screen cheering pose: torso center + both raised hands
                        val centerOrigin = Offset(w * 0.50f, h * 0.48f)
                        val leftHandOrigin = Offset(w * 0.14f, h * 0.15f)
                        val rightHandOrigin = Offset(w * 0.86f, h * 0.15f)

                        // 48 vibrant popping hearts & glowing 5-point stars
                        repeat(48) { idx ->
                            val emitter = when {
                                idx < 20 -> centerOrigin
                                idx < 34 -> leftHandOrigin
                                else -> rightHandOrigin
                            }
                            val angle = when {
                                idx < 20 -> {
                                    // Full radial fountain biased slightly upward across the viewport
                                    val base = (idx / 20f) * (2f * PI.toFloat())
                                    base + (rng.nextFloat() - 0.5f) * 0.28f
                                }
                                idx < 34 -> {
                                    // Upward-left & radial burst from raised left hand
                                    (-PI.toFloat() * 0.95f) + rng.nextFloat() * (PI.toFloat() * 1.15f)
                                }
                                else -> {
                                    // Upward-right & radial burst from raised right hand
                                    (-PI.toFloat() * 0.20f) - rng.nextFloat() * (PI.toFloat() * 1.15f)
                                }
                            }
                            val speed = (360f + rng.nextFloat() * 780f) * (density / 2.6f).coerceIn(0.85f, 1.45f)
                            val isHeart = idx % 2 == 0 || idx % 5 == 0
                            val fill = if (isHeart) {
                                heartPalette[idx % heartPalette.size]
                            } else {
                                starPalette[idx % starPalette.size]
                            }
                            val glow = if (isHeart) Color(0xFFFF99D6) else Color(0xFFFFEA70)
                            val outline = if (isHeart) Color(0xFF7A1C4D) else Color(0xFFB87400)

                            burstItems.add(
                                AnimeBurstItem(
                                    x = emitter.x + (rng.nextFloat() - 0.5f) * 26f,
                                    y = emitter.y + (rng.nextFloat() - 0.5f) * 26f,
                                    vx = cos(angle) * speed,
                                    vy = sin(angle) * speed - 190f,
                                    baseSizePx = (14f + rng.nextFloat() * 16f) * density * 0.68f,
                                    isHeart = isHeart,
                                    fillColor = fill,
                                    glowColor = glow,
                                    outlineColor = outline,
                                    rotationDeg = (rng.nextFloat() - 0.5f) * 44f,
                                    rotationSpeedDeg = (rng.nextFloat() - 0.5f) * 190f,
                                    shimmerFreq = 16f + rng.nextFloat() * 12f,
                                    shimmerPhase = rng.nextFloat() * 6.28f,
                                    delaySec = rng.nextFloat() * 0.11f,
                                    maxLifeSec = 0.92f + rng.nextFloat() * 0.24f
                                )
                            )
                        }

                        // 46 tiny twinkling spark particles
                        repeat(46) { idx ->
                            val emitter = when (idx % 3) {
                                0 -> centerOrigin
                                1 -> leftHandOrigin
                                else -> rightHandOrigin
                            }
                            val angle = rng.nextFloat() * 2f * PI.toFloat()
                            val speed = (220f + rng.nextFloat() * 720f) * (density / 2.6f).coerceIn(0.85f, 1.4f)
                            twinkleSparks.add(
                                AnimeTwinkleSpark(
                                    x = emitter.x + (rng.nextFloat() - 0.5f) * 56f,
                                    y = emitter.y + (rng.nextFloat() - 0.5f) * 56f,
                                    vx = cos(angle) * speed,
                                    vy = sin(angle) * speed - 140f,
                                    radiusPx = (4.5f + rng.nextFloat() * 7.5f) * density * 0.72f,
                                    color = sparkPalette[idx % sparkPalette.size],
                                    twinkleFreq = 22f + rng.nextFloat() * 18f,
                                    twinklePhase = rng.nextFloat() * 6.28f,
                                    maxLifeSec = 0.85f + rng.nextFloat() * 0.30f
                                )
                            )
                        }
                    }

                    // Step hearts & stars (radial fountain -> buoyant upward drift)
                    val burstIter = burstItems.iterator()
                    while (burstIter.hasNext()) {
                        val item = burstIter.next()
                        item.ageSec += dt
                        val activeAge = item.ageSec - item.delaySec
                        if (activeAge > 0f) {
                            if (item.trail.size >= 5) item.trail.removeFirst()
                            item.trail.addLast(Offset(item.x, item.y))
                            // Air drag softens initial radial fountain velocity, then gentle upward float takes over
                            val dragFactor = 0.945f.pow(dt * 60f)
                            item.vx *= dragFactor
                            item.vy = item.vy * dragFactor - 240f * dt
                            item.x += item.vx * dt
                            item.y += item.vy * dt
                            item.rotationDeg += item.rotationSpeedDeg * dt
                        }
                        if (activeAge >= item.maxLifeSec) {
                            burstIter.remove()
                        }
                    }

                    // Step tiny twinkling sparks
                    val sparkIter = twinkleSparks.iterator()
                    while (sparkIter.hasNext()) {
                        val sp = sparkIter.next()
                        sp.ageSec += dt
                        val dragFactor = 0.955f.pow(dt * 60f)
                        sp.vx *= dragFactor
                        sp.vy = sp.vy * dragFactor - 170f * dt
                        sp.x += sp.vx * dt
                        sp.y += sp.vy * dt
                        if (sp.ageSec >= sp.maxLifeSec) {
                            sparkIter.remove()
                        }
                    }
                }
            }
        }
        controller.clearSetEvent(event.id)
    }

    val tMs = elapsedSec * 1000f

    // Global gentle exit fade (920ms..1200ms)
    val globalFade = if (tMs < 920f) 1f else (1f - (tMs - 920f) / 280f).coerceIn(0f, 1f)

    // Subject bouncy squash-and-stretch entrance (0.9x -> 1.05x -> 1.0x) as her arms thrust upward
    val girlScaleX: Float
    val girlScaleY: Float
    val girlThrustYDp: Float
    when {
        tMs < 95f -> {
            // Quick pre-squash & spring launch from 0.9x
            val u = (tMs / 95f).coerceIn(0f, 1f)
            girlScaleX = 0.94f + 0.04f * u
            girlScaleY = 0.88f + 0.19f * u
            girlThrustYDp = 36f * (1f - u)
        }
        tMs < 230f -> {
            // Peak joyous overshoot at ~1.05x with subtle vertical stretch settling into cheerful bounce
            val u = ((tMs - 95f) / 135f).coerceIn(0f, 1f)
            girlScaleX = 0.98f + 0.07f * sin(u * PI.toFloat() * 0.5f)
            girlScaleY = 1.07f - 0.02f * u
            girlThrustYDp = -10f * sin(u * PI.toFloat() * 0.5f)
        }
        tMs < 400f -> {
            // Elastic settle from 1.05x -> 1.0x
            val u = ((tMs - 230f) / 170f).coerceIn(0f, 1f)
            val ease = 1f - (1f - u).pow(3)
            girlScaleX = 1.05f - 0.05f * ease
            girlScaleY = 1.05f - 0.05f * ease
            girlThrustYDp = -10f * (1f - ease)
        }
        else -> {
            // Subtle celebratory joy breathing at 1.0x
            val pulse = sin((elapsedSec - 0.40f) * 14f) * 0.015f * globalFade
            girlScaleX = 1f - pulse
            girlScaleY = 1f + pulse
            girlThrustYDp = -16f * (1f - globalFade)
        }
    }

    // Dynamic anime secondary motion: swaying hair & joyful cheering body tilt
    val swayDecay = (1f - (elapsedSec / 1.20f) * 0.55f).coerceIn(0.35f, 1f)
    val girlSwayDeg = sin(elapsedSec * 15.5f) * 2.9f * swayDecay
    val girlBobDp = sin(elapsedSec * 18.5f) * 3.5f * swayDecay * globalFade
    val girlAlpha = ((tMs / 75f).coerceIn(0f, 1f) * globalFade).coerceIn(0f, 1f)

    // Bouncy glowing top banner ('SET COMPLETE! 💖') sliding in with overshoot & fading with particles
    val bannerSlideProgress = EaseOutBack.transform((tMs / 270f).coerceIn(0f, 1f))
    val bannerOffsetYDp = (-104f * (1f - bannerSlideProgress)) - (18f * (1f - globalFade))
    val bannerScale = when {
        tMs < 240f -> 0.84f + 0.21f * EaseOutBack.transform((tMs / 240f).coerceIn(0f, 1f))
        tMs < 380f -> 1.05f - 0.05f * ((tMs - 240f) / 140f).coerceIn(0f, 1f)
        else -> 1f
    }
    val bannerAlpha = ((tMs / 100f).coerceIn(0f, 1f) * globalFade).coerceIn(0f, 1f)

    Box(modifier = modifier.fillMaxSize()) {
        // LAYER 1 (Behind Subject): Full-bleed pastel anime celebration backdrop + sunbeams + spiraling ribbons
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (canvasSize != size) canvasSize = size
            val w = size.width
            val h = size.height
            val cx = w * 0.50f
            val cy = h * 0.48f
            val diag = hypot(w, h)

            // Full-viewport vibrant pastel pink/gold anime celebration wash covering 100% of screen
            val backdropAlpha = ((tMs / 100f).coerceIn(0f, 1f) * globalFade * 0.84f).coerceIn(0f, 0.84f)
            if (backdropAlpha > 0.01f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFFFFF6C2).copy(alpha = backdropAlpha),
                            0.46f to Color(0xFFFFAED7).copy(alpha = backdropAlpha * 0.94f),
                            0.85f to Color(0xFFD6B8FF).copy(alpha = backdropAlpha * 0.88f),
                            1.0f to Color(0xFFFF8EC6).copy(alpha = backdropAlpha * 0.85f)
                        ),
                        center = Offset(cx, cy),
                        radius = diag * 0.68f
                    )
                )
            }

            // Rotating pastel anime sunbeam rays filling the full screen behind her
            val rayAlpha = ((tMs / 120f).coerceIn(0f, 1f) * globalFade * 0.34f).coerceIn(0f, 0.34f)
            if (rayAlpha > 0.005f) {
                val rayCount = 14
                val spinDeg = elapsedSec * 30f
                for (i in 0 until rayCount) {
                    val deg = i * (360f / rayCount) + spinDeg
                    val a1 = ((deg - 6.5f) * PI / 180.0).toFloat()
                    val a2 = ((deg + 6.5f) * PI / 180.0).toFloat()
                    val r = diag * 0.78f
                    val rayPath = Path().apply {
                        moveTo(cx, cy)
                        lineTo(cx + cos(a1) * r, cy + sin(a1) * r)
                        lineTo(cx + cos(a2) * r, cy + sin(a2) * r)
                        close()
                    }
                    val col = if (i % 2 == 0) Color(0xFFFFF099) else Color.White
                    drawPath(
                        path = rayPath,
                        brush = Brush.radialGradient(
                            colors = listOf(col.copy(alpha = rayAlpha), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = r
                        )
                    )
                }
            }

            // 6 spiraling pastel confetti ribbons radiating outward across the viewport
            val ribbonAlpha = ((tMs / 130f).coerceIn(0f, 1f) * globalFade * 0.88f).coerceIn(0f, 0.88f)
            if (ribbonAlpha > 0.01f) {
                val ribbonColors = listOf(
                    Color(0xFFFF7EB6),
                    Color(0xFFFFE066),
                    Color(0xFFB8A4F7),
                    Color(0xFF7AD7F0),
                    Color(0xFFFF5E9C),
                    Color(0xFFFFF5BA)
                )
                val progress = (elapsedSec / 0.92f).coerceIn(0.05f, 1.15f)
                ribbonColors.forEachIndexed { idx, col ->
                    val baseAngle = (idx * 60f - 90f) * (PI.toFloat() / 180f)
                    val spiralDir = if (idx % 2 == 0) 1f else -1f
                    val maxDist = diag * 0.58f * progress
                    val startDist = maxDist * 0.16f
                    val path = Path()
                    val steps = 16
                    for (s in 0..steps) {
                        val f = s.toFloat() / steps
                        val dist = startDist + (maxDist - startDist) * f
                        val theta = baseAngle + spiralDir * (f * 1.45f + elapsedSec * 1.6f)
                        val wave = sin(f * 10f - elapsedSec * 16f + idx) * 10.dp.toPx() * f
                        val px = cx + cos(theta) * dist - sin(theta) * wave
                        val py = cy + sin(theta) * dist + cos(theta) * wave - elapsedSec * 40.dp.toPx()
                        if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    drawPath(
                        path = path,
                        color = col.copy(alpha = ribbonAlpha),
                        style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }

        // LAYER 2 (Full-Screen Subject): Cheering anime girl covering the entire screen edge-to-edge
        if (girlAlpha > 0.01f) {
            Image(
                painter = painterResource(id = R.drawable.rpe11_anime_cheer),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 0.72f)
                        scaleX = girlScaleX
                        scaleY = girlScaleY
                        rotationZ = girlSwayDeg
                        translationY = (girlThrustYDp + girlBobDp) * density
                        alpha = girlAlpha
                    }
            )
        }

        // LAYER 3 (Foreground Full-Screen Canvas): Streaming glitter trails, 48 popping hearts & stars, 46 twinkling sparks
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read elapsedSec so Compose invalidates every frame cleanly at 60fps
            val nowSec = elapsedSec

            // 1. Streaming glitter trails + popping pastel hearts & golden 5-point stars
            for (item in burstItems) {
                val activeAge = item.ageSec - item.delaySec
                if (activeAge <= 0f) continue
                val life = (activeAge / item.maxLifeSec).coerceIn(0f, 1f)

                // Instant springy pop scale-in (0 -> 1.38 -> 1.0 over 135ms)
                val popScale = when {
                    activeAge < 0.075f -> {
                        val u = (activeAge / 0.075f).coerceIn(0f, 1f)
                        1.38f * (1f - (1f - u).pow(2))
                    }
                    activeAge < 0.145f -> {
                        val u = ((activeAge - 0.075f) / 0.070f).coerceIn(0f, 1f)
                        1.38f - 0.38f * u
                    }
                    else -> 1f
                }

                // Gentle fade out (1 -> 0) over the final 38% of life + global fade
                val lifeFade = if (life < 0.60f) 1f else ((1f - life) / 0.40f).coerceIn(0f, 1f)
                val shimmer = 0.78f + 0.22f * sin(nowSec * item.shimmerFreq + item.shimmerPhase)
                val alpha = (lifeFade * globalFade).coerceIn(0f, 1f)
                if (alpha <= 0.01f) continue

                // Streaming glitter trail behind each flying heart / star
                val trailCount = item.trail.size
                if (trailCount > 1) {
                    item.trail.forEachIndexed { tIdx, pt ->
                        val frac = (tIdx + 1).toFloat() / (trailCount + 1)
                        val dotRadius = item.baseSizePx * 0.14f * frac * popScale
                        drawCircle(
                            color = item.glowColor.copy(alpha = alpha * frac * 0.55f * shimmer),
                            radius = dotRadius * 1.8f,
                            center = pt
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = alpha * frac * 0.85f * shimmer),
                            radius = dotRadius,
                            center = pt
                        )
                    }
                }

                val s = item.baseSizePx * popScale
                // Soft twinkling glow halo around each popping heart / star
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            item.glowColor.copy(alpha = alpha * 0.55f * shimmer),
                            Color.Transparent
                        ),
                        center = Offset(item.x, item.y),
                        radius = s * 1.15f
                    ),
                    radius = s * 1.15f,
                    center = Offset(item.x, item.y)
                )

                withTransform({
                    translate(item.x, item.y)
                    rotate(item.rotationDeg, Offset.Zero)
                }) {
                    if (item.isHeart) {
                        val r = s * 0.58f
                        val heartPath = Path().apply {
                            moveTo(0f, r * 0.86f)
                            cubicTo(-r * 1.32f, r * 0.10f, -r * 1.12f, -r * 0.96f, 0f, -r * 0.24f)
                            cubicTo(r * 1.12f, -r * 0.96f, r * 1.32f, r * 0.10f, 0f, r * 0.86f)
                            close()
                        }
                        drawPath(heartPath, item.fillColor.copy(alpha = alpha))
                        drawPath(heartPath, item.outlineColor.copy(alpha = alpha * 0.70f), style = Stroke(1.6f))
                        // Cute glossy anime highlight dot on upper-left lobe
                        drawCircle(
                            color = Color.White.copy(alpha = alpha * 0.82f * shimmer),
                            radius = r * 0.19f,
                            center = Offset(-r * 0.36f, -r * 0.28f)
                        )
                    } else {
                        val outer = s * 0.68f
                        val inner = s * 0.28f
                        val starPath = Path()
                        for (i in 0 until 10) {
                            val rad = if (i % 2 == 0) outer else inner
                            val a = (-PI / 2.0 + i * PI / 5.0).toFloat()
                            val px = cos(a) * rad
                            val py = sin(a) * rad
                            if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                        }
                        starPath.close()
                        drawPath(starPath, item.fillColor.copy(alpha = alpha))
                        drawPath(starPath, item.outlineColor.copy(alpha = alpha * 0.75f), style = Stroke(1.5f))
                        // Twinkling white-gold star center core
                        drawCircle(
                            color = Color.White.copy(alpha = alpha * 0.90f * shimmer),
                            radius = inner * 0.55f,
                            center = Offset.Zero
                        )
                    }
                }
            }

            // 2. Tiny twinkling 4-point spark particles
            for (sp in twinkleSparks) {
                val life = (sp.ageSec / sp.maxLifeSec).coerceIn(0f, 1f)
                val fade = if (life < 0.55f) 1f else ((1f - life) / 0.45f).coerceIn(0f, 1f)
                val twinkle = 0.35f + 0.65f * abs(sin(nowSec * sp.twinkleFreq + sp.twinklePhase))
                val alpha = (fade * globalFade * twinkle).coerceIn(0f, 1f)
                if (alpha > 0.02f) {
                    drawSparkleBurst(
                        center = Offset(sp.x, sp.y),
                        radius = sp.radiusPx * (0.75f + 0.45f * twinkle),
                        color = sp.color,
                        alpha = alpha
                    )
                }
            }
        }

        // LAYER 4 (Top Overlay): Bouncy, glowing 'SET COMPLETE! 💖' banner with soft drop shadow
        if (bannerAlpha > 0.01f) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 22.dp, start = 20.dp, end = 20.dp)
                    .graphicsLayer {
                        translationY = bannerOffsetYDp * density
                        scaleX = bannerScale
                        scaleY = bannerScale
                        alpha = bannerAlpha
                    }
            ) {
                // Soft radiant pink/gold glow behind banner
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                ) {
                    val glowR = size.width * 0.56f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFF85C2).copy(alpha = 0.52f),
                                Color(0xFFFFE66D).copy(alpha = 0.28f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                            radius = glowR
                        ),
                        radius = glowR,
                        center = Offset(size.width * 0.5f, size.height * 0.5f)
                    )
                }

                Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                    color = CyberColors.PastelCream,
                    border = BorderStroke(2.5.dp, CyberColors.PastelPlum),
                    shadowElevation = 14.dp
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFFFFD6EB),
                                        Color(0xFFFFF9F2),
                                        Color(0xFFFFF0A6)
                                    )
                                )
                            )
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = if (event.isWorkoutComplete) "WORKOUT COMPLETE! 💖" else "SET COMPLETE! 💖",
                            style = TextStyle(
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Black,
                                fontSize = 22.sp,
                                letterSpacing = 0.8.sp,
                                color = CyberColors.PastelPlum,
                                shadow = Shadow(
                                    color = Color(0x55D94A8C),
                                    offset = Offset(0f, 3f),
                                    blurRadius = 10f
                                )
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 7. BLAST DOOR CONTAINMENT / HYDRAULIC MECH LOCK (1.35s — Full-Screen Hydraulic Seal)
// 0–250ms: Heavy industrial armored steel doors with hazard stripes slam shut from left & right edges
// 250ms: Mechanical clamp + 7px recoil shake + pressurized white steam plumes bursting from seams
// 250–620ms: Riveted locking latch illuminates amber 'SET COMPLETE // SECURED' (holds ~350ms)
// 620–1350ms: Unlocks and smoothly retracts off-screen while steam dissipates!
// =================================================================================================
@Composable
private fun BlastDoorContainmentOverlay(
    event: SetCompleteAnimationEvent,
    controller: FullScreenEffectController,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    var elapsedSec by remember(event.id) { mutableFloatStateOf(0f) }
    var canvasSize by remember(event.id) { mutableStateOf(Size.Zero) }
    val particles = remember(event.id) { mutableListOf<FxParticle>() }
    var lockedFired by remember(event.id) { mutableStateOf(false) }

    LaunchedEffect(event.id) {
        val total = 1.35f
        val rng = Random(event.id)
        var lastNanos = 0L

        while (elapsedSec < total) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = frameNanos
                elapsedSec += dt
                val tMs = elapsedSec * 1000f

                val w = canvasSize.width
                val h = canvasSize.height
                if (w > 0f && h > 0f) {
                    // 250ms: Doors slam shut! Emit pressurized white steam plumes from top, bottom & center seam!
                    if (tMs >= 250f && !lockedFired) {
                        lockedFired = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        repeat(54) { idx ->
                            val seamY = when (idx % 3) {
                                0 -> h * (0.05f + rng.nextFloat() * 0.22f)
                                1 -> h * (0.73f + rng.nextFloat() * 0.22f)
                                else -> h * (0.28f + rng.nextFloat() * 0.44f)
                            }
                            val dirX = if (idx % 2 == 0) 1f else -1f
                            particles.add(
                                FxParticle(
                                    x = w * 0.5f + (rng.nextFloat() - 0.5f) * 18f,
                                    y = seamY,
                                    vx = dirX * (160f + rng.nextFloat() * 520f),
                                    vy = (rng.nextFloat() - 0.5f) * 320f,
                                    sizePx = 28f + rng.nextFloat() * 44f,
                                    color = Color(0xFFEAF2FA).copy(alpha = 0.58f),
                                    kind = FxParticleKind.STEAM,
                                    gravity = -90f,
                                    drag = 0.94f,
                                    maxLifeSec = 0.65f + rng.nextFloat() * 0.4f
                                )
                            )
                        }
                    }
                    stepParticles(particles, dt)
                }

                // Heavy 7px mechanical recoil shake on lock (250–450ms)
                if (tMs in 250f..450f) {
                    val decay = 1f - ((tMs - 250f) / 200f).coerceIn(0f, 1f)
                    controller.viewportShakeX = sin(tMs * 0.22f) * 7f * density * decay
                    controller.viewportShakeY = cos(tMs * 0.16f) * 3.5f * density * decay
                    controller.viewportScale = 1f - 0.02f * decay
                } else {
                    controller.resetViewport()
                }
            }
        }
        controller.clearSetEvent(event.id)
    }

    val tMs = elapsedSec * 1000f
    // Door closure 0..1 (0 = off-screen, 1 = slammed shut at center)
    val doorClose = when {
        tMs < 250f -> {
            val u = (tMs / 250f).coerceIn(0f, 1f)
            // Sharp deceleration cubic-out
            1f - (1f - u).pow(3)
        }
        tMs < 310f -> {
            // Brief 2-4px mechanical recoil bounce
            val u = ((tMs - 250f) / 60f).coerceIn(0f, 1f)
            1f - 0.018f * sin(u * PI.toFloat())
        }
        tMs < 650f -> 1f
        else -> {
            val u = ((tMs - 650f) / 420f).coerceIn(0f, 1f)
            (1f - u * u).coerceIn(0f, 1f)
        }
    }
    val latchAlpha = when {
        tMs < 240f -> 0f
        tMs < 310f -> ((tMs - 240f) / 70f).coerceIn(0f, 1f)
        tMs < 650f -> 1f
        else -> (1f - (tMs - 650f) / 180f).coerceIn(0f, 1f)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (canvasSize != size) canvasSize = size
            val w = size.width
            val h = size.height
            val halfW = w * 0.5f
            val leftRightEdge = halfW * doorClose
            val rightLeftEdge = w - halfW * doorClose

            if (doorClose > 0.01f) {
                // LEFT ARMORED BLAST DOOR
                clipRect(left = 0f, top = 0f, right = leftRightEdge, bottom = h) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFF1A1D24), Color(0xFF2B303A), Color(0xFF39404D)),
                            startX = 0f,
                            endX = leftRightEdge.coerceAtLeast(1f)
                        ),
                        topLeft = Offset.Zero,
                        size = Size(leftRightEdge, h)
                    )
                    // Recessed armor ribs & industrial rivets
                    for (r in 1..5) {
                        val y = h * (r / 6f)
                        drawLine(Color(0xFF101318), Offset(0f, y), Offset(leftRightEdge, y), 3.dp.toPx())
                        drawCircle(Color(0xFF6B7385), 4.dp.toPx(), Offset(leftRightEdge - 28.dp.toPx(), y - 14.dp.toPx()))
                    }
                    // Yellow/black diagonal hazard stripe strip along leading clamp edge
                    val stripW = 20.dp.toPx()
                    val sx = (leftRightEdge - stripW).coerceAtLeast(0f)
                    drawRect(Color(0xFFFFB300), topLeft = Offset(sx, 0f), size = Size(stripW, h))
                    val stripeStep = 28.dp.toPx()
                    var sy = -stripeStep
                    while (sy < h + stripeStep) {
                        drawLine(
                            Color(0xFF121216),
                            Offset(sx, sy),
                            Offset(sx + stripW, sy + stripW),
                            strokeWidth = 9.dp.toPx()
                        )
                        sy += stripeStep
                    }
                    // Heavy steel seam bevel
                    drawLine(Color(0xFF8C96A8), Offset(leftRightEdge - 2.dp.toPx(), 0f), Offset(leftRightEdge - 2.dp.toPx(), h), 4.dp.toPx())
                }

                // RIGHT ARMORED BLAST DOOR
                clipRect(left = rightLeftEdge, top = 0f, right = w, bottom = h) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFF39404D), Color(0xFF2B303A), Color(0xFF1A1D24)),
                            startX = rightLeftEdge,
                            endX = w.coerceAtLeast(rightLeftEdge + 1f)
                        ),
                        topLeft = Offset(rightLeftEdge, 0f),
                        size = Size(w - rightLeftEdge, h)
                    )
                    for (r in 1..5) {
                        val y = h * (r / 6f)
                        drawLine(Color(0xFF101318), Offset(rightLeftEdge, y), Offset(w, y), 3.dp.toPx())
                        drawCircle(Color(0xFF6B7385), 4.dp.toPx(), Offset(rightLeftEdge + 28.dp.toPx(), y - 14.dp.toPx()))
                    }
                    val stripW = 20.dp.toPx()
                    drawRect(Color(0xFFFFB300), topLeft = Offset(rightLeftEdge, 0f), size = Size(stripW, h))
                    val stripeStep = 28.dp.toPx()
                    var sy = -stripeStep
                    while (sy < h + stripeStep) {
                        drawLine(
                            Color(0xFF121216),
                            Offset(rightLeftEdge, sy),
                            Offset(rightLeftEdge + stripW, sy + stripW),
                            strokeWidth = 9.dp.toPx()
                        )
                        sy += stripeStep
                    }
                    drawLine(Color(0xFF8C96A8), Offset(rightLeftEdge + 2.dp.toPx(), 0f), Offset(rightLeftEdge + 2.dp.toPx(), h), 4.dp.toPx())
                }

                // Amber warning beacon glow along top & bottom seams
                val beaconPulse = (0.5f + 0.5f * sin(tMs * 0.03f)).coerceIn(0f, 1f)
                if (tMs >= 220f && tMs <= 720f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0xFFFFB300).copy(alpha = 0.75f * beaconPulse), Color.Transparent),
                            center = Offset(w * 0.5f, 44.dp.toPx()),
                            radius = 95.dp.toPx()
                        ),
                        radius = 95.dp.toPx(),
                        center = Offset(w * 0.5f, 44.dp.toPx())
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0xFFFFB300).copy(alpha = 0.75f * beaconPulse), Color.Transparent),
                            center = Offset(w * 0.5f, h - 44.dp.toPx()),
                            radius = 95.dp.toPx()
                        ),
                        radius = 95.dp.toPx(),
                        center = Offset(w * 0.5f, h - 44.dp.toPx())
                    )
                }
            }

            // Pressurized white steam plumes blasting out of the seams!
            drawParticles(particles)
        }

        // Riveted Amber Mechanical Locking Latch: 'SET COMPLETE // SECURED'
        if (latchAlpha > 0.01f) {
            Surface(
                shape = CyberButtonShape,
                color = Color(0xF514171E),
                border = BorderStroke(3.dp, Color(0xFFFFB300)),
                shadowElevation = 22.dp,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .graphicsLayer { alpha = latchAlpha }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0x44FFB300), Color(0x18FFB300), Color(0x44FFB300))
                            )
                        )
                        .padding(horizontal = 22.dp, vertical = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color(0xFFFFB300),
                        modifier = Modifier.size(34.dp)
                    )
                    Column {
                        Text(
                            text = if (event.isWorkoutComplete) "WORKOUT COMPLETE" else "SET COMPLETE",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 20.sp,
                            letterSpacing = 2.0.sp,
                            color = Color.White
                        )
                        Text(
                            text = "// HYDRAULIC LOCK SECURED",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.6.sp,
                            color = Color(0xFFFFB300)
                        )
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 8. GAMIFIED OVERDRIVE HUD TOAST (1.35s — Cyberpunk Default)
// Full-screen electric border surge + top sliding '+1 Set Completed' HUD with rapid neon progress bar
// flashing blinding pure white at 100% + bounce before smoothly exiting.
// =================================================================================================
@Composable
private fun GamifiedOverdriveOverlay(
    event: SetCompleteAnimationEvent,
    controller: FullScreenEffectController,
    modifier: Modifier = Modifier
) {
    val tokens = LocalRpeThemeTokens.current
    val haptic = LocalHapticFeedback.current
    var visible by remember(event.id) { mutableStateOf(false) }
    val fillProgress = remember(event.id) { Animatable(0f) }
    val whiteFlash = remember(event.id) { Animatable(0f) }
    val popScale = remember(event.id) { Animatable(0.92f) }

    LaunchedEffect(event.id) {
        visible = true
        fillProgress.snapTo(0f)
        whiteFlash.snapTo(0f)
        popScale.snapTo(0.92f)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        popScale.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
        fillProgress.animateTo(1f, tween(390, easing = FastOutSlowInEasing))
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        whiteFlash.snapTo(1f)
        val fJob = launch { whiteFlash.animateTo(0f, tween(340, easing = FastOutSlowInEasing)) }
        val pJob = launch {
            popScale.animateTo(1.07f, tween(90))
            popScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
        fJob.join()
        pJob.join()
        delay(560L)
        visible = false
        delay(240L)
        controller.clearSetEvent(event.id)
    }

    val flash = whiteFlash.value
    val accent = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    Box(modifier = modifier.fillMaxSize()) {
        // Full-screen electric edge flash when bar hits 100%
        if (flash > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = Color.White.copy(alpha = flash * 0.24f))
                drawRect(color = accent.copy(alpha = flash * 0.9f), style = Stroke(8.dp.toPx()))
            }
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(initialOffsetY = { -it - 80 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it - 80 }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
        ) {
            val borderCol = lerpColor(accent, Color.White, flash)
            val barCol = lerpColor(accent, Color.White, flash)
            Surface(
                shape = tokens.cardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(2.5.dp, borderCol),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .graphicsLayer {
                        scaleX = popScale.value
                        scaleY = popScale.value
                    }
            ) {
                Box {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        accent.copy(alpha = 0.22f + 0.35f * flash),
                                        secondary.copy(alpha = 0.14f + 0.25f * flash),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Bolt, null, tint = barCol, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (event.isWorkoutComplete) "WORKOUT COMPLETE // MAXED" else "+1 SET COMPLETED // MAXED",
                                    fontFamily = tokens.headerFontFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    letterSpacing = 0.8.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${(fillProgress.value * 100).roundToInt()}%",
                                fontFamily = tokens.numberFontFamily,
                                fontWeight = FontWeight.Black,
                                style = MaterialTheme.typography.labelMedium,
                                color = barCol
                            )
                        }
                        if (event.exerciseName.isNotBlank()) {
                            Text(
                                text = event.exerciseName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(tokens.chipShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            val prog = fillProgress.value.coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(prog)
                                    .height(10.dp)
                                    .background(Brush.horizontalGradient(listOf(secondary, barCol, Color.White)))
                            )
                        }
                    }
                    if (flash > 0.02f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.White.copy(alpha = flash * 0.72f))
                        )
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 9. LASER X-OUT FULL-SCREEN (1.15s — Full-Viewport Molten Plasma X-Slash)
// =================================================================================================
@Composable
private fun LaserXOutFullScreenOverlay(
    event: SetCompleteAnimationEvent,
    controller: FullScreenEffectController,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    var elapsedSec by remember(event.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(event.id) {
        val total = 1.15f
        var lastNanos = 0L
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        while (elapsedSec < total) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = frameNanos
                elapsedSec += dt
                val tMs = elapsedSec * 1000f
                if (tMs < 420f) {
                    val decay = 1f - (tMs / 420f)
                    controller.viewportShakeX = sin(tMs * 0.19f) * 12f * density * decay
                    controller.viewportShakeY = cos(tMs * 0.14f) * 6f * density * decay
                } else {
                    controller.resetViewport()
                }
            }
        }
        controller.clearSetEvent(event.id)
    }

    val accent = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val p = (elapsedSec / 0.50f).coerceIn(0f, 1f)
    val p2 = ((elapsedSec - 0.16f) / 0.72f).coerceIn(0f, 1f)
    val fadeOut = if (elapsedSec < 0.75f) 1f else (1f - (elapsedSec - 0.75f) / 0.40f).coerceIn(0f, 1f)

    Canvas(modifier = modifier.fillMaxSize().graphicsLayer { alpha = fadeOut }) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val diag = hypot(w, h)

        val flash = ((1f - p) * 0.52f).coerceIn(0f, 0.52f)
        if (flash > 0.01f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = flash), accent.copy(alpha = flash * 0.85f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = diag * (0.3f + 0.6f * p)
                )
            )
        }

        val p1 = (p * 1.7f).coerceIn(0f, 1f)
        val s1Start = Offset(w * 0.04f, h * 0.12f)
        val s1End = Offset(w * (0.04f + 0.92f * p1), h * (0.12f + 0.76f * p1))
        drawLine(secondary.copy(alpha = 0.45f), s1Start, s1End, 34.dp.toPx(), StrokeCap.Square)
        drawLine(accent, s1Start, s1End, 14.dp.toPx(), StrokeCap.Square)
        drawLine(Color.White, s1Start, s1End, 4.5.dp.toPx(), StrokeCap.Round)

        val s2p = ((p - 0.2f) * 1.7f).coerceIn(0f, 1f)
        if (s2p > 0f) {
            val s2Start = Offset(w * 0.96f, h * 0.12f)
            val s2End = Offset(w * (0.96f - 0.92f * s2p), h * (0.12f + 0.76f * s2p))
            drawLine(secondary.copy(alpha = 0.45f), s2Start, s2End, 34.dp.toPx(), StrokeCap.Square)
            drawLine(accent, s2Start, s2End, 14.dp.toPx(), StrokeCap.Square)
            drawLine(Color.White, s2Start, s2End, 4.5.dp.toPx(), StrokeCap.Round)
        }

        if (p2 > 0f && p2 < 0.99f) {
            val ra = (1f - p2) * 0.95f
            drawCircle(accent.copy(alpha = ra), diag * 0.58f * p2, Offset(cx, cy), style = Stroke(10.dp.toPx() * (1f - p2 * 0.6f)))
            drawCircle(Color.White.copy(alpha = ra * 0.85f), diag * 0.38f * p2, Offset(cx, cy), style = Stroke(4.dp.toPx() * (1f - p2 * 0.6f)))
            for (i in 0 until 32) {
                val ang = (i * 2.0 * PI / 32).toFloat()
                val r0 = diag * 0.12f * p2
                val r1 = diag * (0.24f + 0.42f * p2)
                drawLine(
                    color = if (i % 3 == 0) Color.White.copy(alpha = ra) else accent.copy(alpha = ra),
                    start = Offset(cx + cos(ang) * r0, cy + sin(ang) * r0),
                    end = Offset(cx + cos(ang) * r1, cy + sin(ang) * r1),
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

// =================================================================================================
// SHARED 60FPS PARTICLE ENGINE HELPERS
// =================================================================================================
private fun stepParticles(particles: MutableList<FxParticle>, dt: Float) {
    val iter = particles.iterator()
    while (iter.hasNext()) {
        val pt = iter.next()
        pt.ageSec += dt
        pt.vx *= pt.drag
        pt.vy = pt.vy * pt.drag + pt.gravity * dt
        pt.x += pt.vx * dt
        pt.y += pt.vy * dt
        pt.rotationDeg += pt.rotationSpeedDeg * dt
        pt.tiltPhase += pt.tiltSpeed * dt
        if (pt.ageSec >= pt.maxLifeSec) {
            iter.remove()
        }
    }
}

private fun DrawScope.drawParticles(particles: List<FxParticle>) {
    for (pt in particles) {
        val life = (pt.ageSec / pt.maxLifeSec).coerceIn(0f, 1f)
        val alpha = if (life < 0.62f) 1f else ((1f - life) / 0.38f).coerceIn(0f, 1f)
        val s = pt.sizePx
        when (pt.kind) {
            FxParticleKind.STEAM -> {
                val expand = 1f + life * 1.4f
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(pt.color.copy(alpha = pt.color.alpha * alpha), Color.Transparent),
                        center = Offset(pt.x, pt.y),
                        radius = s * expand
                    ),
                    radius = s * expand,
                    center = Offset(pt.x, pt.y)
                )
            }
            FxParticleKind.EMBER, FxParticleKind.SPARK -> {
                withTransform({
                    translate(pt.x, pt.y)
                    rotate(pt.rotationDeg, Offset.Zero)
                }) {
                    drawRect(
                        color = pt.color.copy(alpha = alpha),
                        topLeft = Offset(-s * 0.7f, -s * 0.24f),
                        size = Size(s * 1.4f, s * 0.48f)
                    )
                }
            }
            FxParticleKind.SHARD, FxParticleKind.GLITTER -> {
                val sy = if (pt.tiltSpeed > 0f) cos(pt.tiltPhase).let { if (abs(it) < 0.16f) 0.16f else it } else 1f
                withTransform({
                    translate(pt.x, pt.y)
                    rotate(pt.rotationDeg, Offset.Zero)
                    scale(1f, sy, Offset.Zero)
                }) {
                    val path = Path().apply {
                        moveTo(0f, -s * 0.75f)
                        lineTo(s * 0.48f, 0f)
                        lineTo(0f, s * 0.75f)
                        lineTo(-s * 0.48f, 0f)
                        close()
                    }
                    drawPath(path, pt.color.copy(alpha = alpha))
                }
            }
            FxParticleKind.ROCK -> {
                withTransform({
                    translate(pt.x, pt.y)
                    rotate(pt.rotationDeg, Offset.Zero)
                }) {
                    val path = Path().apply {
                        moveTo(-s * 0.5f, -s * 0.4f)
                        lineTo(s * 0.45f, -s * 0.55f)
                        lineTo(s * 0.6f, s * 0.35f)
                        lineTo(-s * 0.25f, s * 0.55f)
                        lineTo(-s * 0.6f, s * 0.1f)
                        close()
                    }
                    drawPath(path, pt.color.copy(alpha = alpha))
                }
            }
            FxParticleKind.TRIANGLE -> {
                withTransform({
                    translate(pt.x, pt.y)
                    rotate(pt.rotationDeg, Offset.Zero)
                }) {
                    val path = Path().apply {
                        moveTo(0f, -s * 0.7f)
                        lineTo(s * 0.62f, s * 0.5f)
                        lineTo(-s * 0.62f, s * 0.5f)
                        close()
                    }
                    drawPath(path, pt.color.copy(alpha = alpha))
                }
            }
            FxParticleKind.HEART -> {
                val sy = cos(pt.tiltPhase).let { if (abs(it) < 0.16f) 0.16f else it }
                withTransform({
                    translate(pt.x, pt.y)
                    rotate(pt.rotationDeg, Offset.Zero)
                    scale(1f, sy, Offset.Zero)
                }) {
                    val r = s * 0.55f
                    val path = Path().apply {
                        moveTo(0f, r * 0.85f)
                        cubicTo(-r * 1.3f, r * 0.1f, -r * 1.1f, -r * 0.95f, 0f, -r * 0.25f)
                        cubicTo(r * 1.1f, -r * 0.95f, r * 1.3f, r * 0.1f, 0f, r * 0.85f)
                        close()
                    }
                    drawPath(path, pt.color.copy(alpha = alpha))
                    pt.outlineColor?.let {
                        drawPath(path, it.copy(alpha = alpha * 0.75f), style = Stroke(1.5f))
                    }
                }
            }
            FxParticleKind.STAR -> {
                val sy = cos(pt.tiltPhase).let { if (abs(it) < 0.16f) 0.16f else it }
                withTransform({
                    translate(pt.x, pt.y)
                    rotate(pt.rotationDeg, Offset.Zero)
                    scale(1f, sy, Offset.Zero)
                }) {
                    val outer = s * 0.64f
                    val inner = s * 0.27f
                    val path = Path()
                    for (i in 0 until 10) {
                        val rad = if (i % 2 == 0) outer else inner
                        val a = (-PI / 2.0 + i * PI / 5.0).toFloat()
                        val px = cos(a) * rad
                        val py = sin(a) * rad
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    drawPath(path, pt.color.copy(alpha = alpha))
                    pt.outlineColor?.let {
                        drawPath(path, it.copy(alpha = alpha * 0.75f), style = Stroke(1.5f))
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawSparkleBurst(center: Offset, radius: Float, color: Color, alpha: Float) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius * 0.22f, center.y - radius * 0.22f)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + radius * 0.22f, center.y + radius * 0.22f)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius * 0.22f, center.y + radius * 0.22f)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - radius * 0.22f, center.y - radius * 0.22f)
        close()
    }
    drawPath(path, color.copy(alpha = alpha))
    drawCircle(Color.White.copy(alpha = alpha), radius * 0.18f, center)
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

// =================================================================================================
// FULL-SCREEN NUCLEAR PR BLAST OVERLAY (New Personal Record!)
// =================================================================================================
@Composable
fun PrCelebrationOverlay(
    event: PrCelebrationEvent?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalRpeThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val highlight = scheme.primary
    val prAccent = scheme.secondary
    val subtitle = when (tokens.mode) {
        ThemeMode.CYBERPUNK -> "LIMIT BREAK"
        ThemeMode.PASTEL_POP -> "STAR POWER"
        ThemeMode.ABYSSAL_METAL -> "RECORD SHATTERED"
        ThemeMode.FORGE -> "FORGED IN FIRE"
    }
    val haptic = LocalHapticFeedback.current
    val blastProgress = remember(event?.id) { Animatable(0f) }
    val slamScale = remember(event?.id) { Animatable(1.9f) }
    val screenFlash = remember(event?.id) { Animatable(0f) }
    val shakeAnim = remember(event?.id) { Animatable(0f) }
    val haloSpin = remember(event?.id) { Animatable(0f) }

    var canvasSize by remember(event?.id) { mutableStateOf(Size.Zero) }
    var sparkFrameTick by remember(event?.id) { mutableLongStateOf(0L) }
    val sparks = remember(event?.id) { mutableListOf<FxParticle>() }
    var sparksInitialized by remember(event?.id) { mutableStateOf(false) }

    LaunchedEffect(event?.id) {
        if (event != null) {
            blastProgress.snapTo(0f)
            slamScale.snapTo(1.95f)
            screenFlash.snapTo(1f)
            shakeAnim.snapTo(1f)
            haloSpin.snapTo(0f)

            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            val flashJob = launch { screenFlash.animateTo(0f, tween(480, easing = FastOutSlowInEasing)) }
            val slamJob = launch { slamScale.animateTo(1f, tween(340, easing = EaseOutBack)) }
            val blastJob = launch { blastProgress.animateTo(1f, tween(980, easing = FastOutSlowInEasing)) }
            val shakeJob = launch {
                delay(90L)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                delay(110L)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                shakeAnim.animateTo(0f, tween(380, easing = LinearEasing))
            }
            val spinJob = launch { haloSpin.animateTo(110f, tween(3000, easing = LinearEasing)) }

            flashJob.join()
            slamJob.join()
            blastJob.join()
            shakeJob.join()
            delay(1850L)
            spinJob.cancel()
            onDismiss()
        }
    }

    LaunchedEffect(event?.id, canvasSize) {
        if (event == null || canvasSize.width <= 0f || canvasSize.height <= 0f) return@LaunchedEffect
        if (!sparksInitialized) {
            sparksInitialized = true
            sparks.clear()
            val rng = Random(event.id)
            val cx = canvasSize.width * 0.5f
            val cy = canvasSize.height * 0.5f
            val prPalette = when (tokens.mode) {
                ThemeMode.PASTEL_POP -> listOf(highlight, Color(0xFFFF66B2), CyberColors.PastelLavender, Color.White, CyberColors.PastelButter)
                ThemeMode.FORGE -> listOf(Color(0xFFFFB45C), Color(0xFFFF7338), Color(0xFFC9D8E0))
                ThemeMode.ABYSSAL_METAL -> listOf(highlight, CyberColors.BloodGlow, CyberColors.CrimsonRed, Color.White, Color(0xFFFF8800))
                ThemeMode.CYBERPUNK -> tokens.confettiColors
            }
            repeat(96) { idx ->
                val angle = (rng.nextDouble() * 2.0 * PI).toFloat()
                val speed = 420f + rng.nextFloat() * 1450f
                sparks.add(
                    FxParticle(
                        x = cx + (rng.nextFloat() - 0.5f) * 28f,
                        y = cy + (rng.nextFloat() - 0.5f) * 28f,
                        vx = cos(angle) * speed,
                        vy = if (tokens.mode == ThemeMode.FORGE) -speed else sin(angle) * speed,
                        sizePx = 9f + rng.nextFloat() * 16f,
                        color = prPalette[idx % prPalette.size],
                        kind = when (tokens.mode) {
                            ThemeMode.CYBERPUNK -> FxParticleKind.TRIANGLE
                            ThemeMode.PASTEL_POP -> if (idx % 2 == 0) FxParticleKind.HEART else FxParticleKind.STAR
                            ThemeMode.FORGE -> if (idx % 3 == 0) FxParticleKind.SPARK else FxParticleKind.EMBER
                            ThemeMode.ABYSSAL_METAL -> if (idx % 2 == 0) FxParticleKind.SHARD else FxParticleKind.ROCK
                        },
                        rotationDeg = rng.nextFloat() * 360f,
                        rotationSpeedDeg = (rng.nextFloat() - 0.5f) * 900f,
                        gravity = if (tokens.mode == ThemeMode.FORGE) 1450f else 560f,
                        drag = 0.975f,
                        maxLifeSec = 1.1f + rng.nextFloat() * 1.0f
                    )
                )
            }
        }
        var lastNanos = 0L
        while (sparks.isNotEmpty()) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = frameNanos
                stepParticles(sparks, dt)
                sparkFrameTick = frameNanos
            }
        }
    }

    AnimatedVisibility(
        visible = event != null,
        enter = fadeIn(tween(90)),
        exit = fadeOut(tween(260)) + scaleOut(targetScale = 1.08f),
        modifier = modifier.fillMaxSize()
    ) {
        event?.let { pr ->
            val p = blastProgress.value
            val flash = screenFlash.value
            val shake = shakeAnim.value
            val spin = haloSpin.value
            val shakeX = sin(shake * PI * 14).toFloat() * 14f * shake
            val shakeY = cos(shake * PI * 11).toFloat() * 10f * shake

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB8030306))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onDismiss
                    )
                    .graphicsLayer {
                        translationX = shakeX
                        translationY = shakeY
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (canvasSize != size) canvasSize = size
                    @Suppress("UNUSED_VARIABLE")
                    val tick = sparkFrameTick

                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val diag = hypot(size.width, size.height)

                    // 1. Massive rotating 24-ray starburst halo
                    val rayCount = if (tokens.mode == ThemeMode.PASTEL_POP) 12 else 24
                    val haloAlpha = (0.38f * (1f - p * 0.35f)).coerceIn(0.14f, 0.42f)
                    for (i in 0 until rayCount) {
                        val deg = i * (360f / rayCount) + if (tokens.mode == ThemeMode.FORGE) 0f else spin
                        val a1 = ((deg - 4.5f) * PI / 180.0).toFloat()
                        val a2 = ((deg + 4.5f) * PI / 180.0).toFloat()
                        val r = diag * 0.72f
                        val rayPath = Path().apply {
                            moveTo(cx, cy)
                            lineTo(cx + cos(a1) * r, cy + sin(a1) * r)
                            lineTo(cx + cos(a2) * r, cy + sin(a2) * r)
                            close()
                        }
                        val col = if (i % 2 == 0) highlight else prAccent
                        drawPath(
                            path = rayPath,
                            brush = Brush.radialGradient(
                                colors = listOf(col.copy(alpha = haloAlpha), Color.Transparent),
                                center = Offset(cx, cy),
                                radius = r
                            )
                        )
                    }

                    // 2. Triple viewport shockwaves
                    if (p > 0f && p < 0.99f) {
                        drawCircle(highlight.copy(alpha = (1f - p) * 0.95f), diag * 0.72f * p, Offset(cx, cy), style = Stroke((16.dp.toPx() * (1f - p * 0.65f)).coerceAtLeast(2f)))
                        val pMid = ((p - 0.08f) * 1.15f).coerceIn(0f, 1f)
                        if (pMid > 0f) drawCircle(prAccent.copy(alpha = (1f - pMid) * 0.92f), diag * 0.62f * pMid, Offset(cx, cy), style = Stroke((10.dp.toPx() * (1f - pMid * 0.6f)).coerceAtLeast(2f)))
                        val pInner = ((p - 0.16f) * 1.25f).coerceIn(0f, 1f)
                        if (pInner > 0f) drawCircle(Color.White.copy(alpha = (1f - pInner) * 0.95f), diag * 0.50f * pInner, Offset(cx, cy), style = Stroke((5.dp.toPx() * (1f - pInner * 0.6f)).coerceAtLeast(1.5f)))
                    }

                    // 3. Six jagged lightning bolts
                    if (tokens.mode == ThemeMode.ABYSSAL_METAL && p < 0.68f) {
                        val boltAlpha = ((1f - p / 0.68f) * 0.95f).coerceIn(0f, 0.95f)
                        for (b in 0 until 6) {
                            val baseAngle = (b * 60.0 * PI / 180.0 + 0.35).toFloat()
                            val path = Path().apply { moveTo(cx, cy) }
                            val steps = 7
                            val maxR = diag * 0.58f * (p * 2.2f).coerceIn(0.2f, 1f)
                            for (s in 1..steps) {
                                val frac = s.toFloat() / steps
                                val jitter = (if ((s + b) % 2 == 0) 1f else -1f) * 24.dp.toPx() * (1f - frac * 0.3f)
                                val perp = baseAngle + (PI / 2.0).toFloat()
                                path.lineTo(cx + cos(baseAngle) * (maxR * frac) + cos(perp) * jitter, cy + sin(baseAngle) * (maxR * frac) + sin(perp) * jitter)
                            }
                            drawPath(path, prAccent.copy(alpha = boltAlpha * 0.55f), style = Stroke(10.dp.toPx(), cap = StrokeCap.Square))
                            drawPath(path, highlight.copy(alpha = boltAlpha), style = Stroke(4.dp.toPx(), cap = StrokeCap.Square))
                            drawPath(path, Color.White.copy(alpha = boltAlpha), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
                        }
                    }

                    // 4. 96 exploding sparks
                    drawParticles(sparks)

                    // 5. Blinding full-screen detonation flash
                    if (flash > 0.01f) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = (flash * 0.92f).coerceIn(0f, 0.92f)),
                                    highlight.copy(alpha = (flash * 0.72f).coerceIn(0f, 0.72f)),
                                    prAccent.copy(alpha = (flash * 0.45f).coerceIn(0f, 0.45f))
                                ),
                                center = Offset(cx, cy),
                                radius = diag * 0.75f
                            )
                        )
                    }
                }

                // Slamming Hero PR Trophy Card
                Surface(
                    shape = tokens.cardShape,
                    color = scheme.surface,
                    border = BorderStroke(3.5.dp, highlight),
                    shadowElevation = 24.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .graphicsLayer {
                            when (tokens.mode) {
                                ThemeMode.CYBERPUNK -> translationX = sin(p * 65f) * 55f * (1f - p)
                                ThemeMode.PASTEL_POP -> rotationZ = sin(p * 12f) * 12f * (1f - p)
                                ThemeMode.FORGE -> translationY = -300f * (1f - p) * (1f - p)
                                ThemeMode.ABYSSAL_METAL -> rotationZ = shakeX * 0.4f
                            }
                            scaleX = slamScale.value
                            scaleY = slamScale.value
                        }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(highlight.copy(alpha = 0.28f), prAccent.copy(alpha = 0.16f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 22.dp, vertical = 26.dp)
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, "New PR", tint = highlight, modifier = Modifier.size(72.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("NEW PERSONAL RECORD", fontFamily = tokens.headerFontFamily, fontWeight = FontWeight.Black, fontSize = 23.sp, letterSpacing = 2.0.sp, textAlign = TextAlign.Center, color = highlight)
                        Text(if (pr.exerciseDone) "EXERCISE CRUSHED" else subtitle, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp, letterSpacing = 3.0.sp, color = scheme.onSurfaceVariant)
                        Spacer(Modifier.height(14.dp))
                        Text(pr.exerciseName.uppercase(), fontFamily = tokens.headerFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, textAlign = TextAlign.Center, color = scheme.onSurface)
                        Spacer(Modifier.height(4.dp))
                        Text(pr.setLabel, textAlign = TextAlign.Center, fontFamily = tokens.numberFontFamily, fontWeight = FontWeight.Black, fontSize = 19.sp, color = scheme.onSurface)
                        if (pr.est1RmLabel.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                shape = tokens.chipShape,
                                color = highlight.copy(alpha = 0.18f),
                                border = BorderStroke(1.5.dp, highlight)
                            ) {
                                Text("EST. 1RM // ${pr.est1RmLabel}", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 12.sp, color = scheme.onSurface, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("TAP ANYWHERE TO CONTINUE", fontFamily = FontFamily.Monospace, fontSize = 10.sp, letterSpacing = 1.4.sp, color = scheme.onSurface.copy(alpha = 0.65f))
                    }
                }
            }
        }
    }
}
