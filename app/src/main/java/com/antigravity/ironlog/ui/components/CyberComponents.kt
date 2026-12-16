package com.antigravity.ironlog.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.ironlog.data.model.ThemeMode
import com.antigravity.ironlog.ui.theme.CyberColors
import com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens
import com.antigravity.ironlog.util.SoundCue
import com.antigravity.ironlog.util.ThemeSoundEngine
import kotlin.math.PI
import kotlin.math.sin

enum class SidebarTab(val label: String, val icon: ImageVector) {
    PROFILE("Profile", Icons.Rounded.Person),
    TEMPLATES("Workout", Icons.Rounded.FitnessCenter),
    COACH_CHAT("Coach Chat", Icons.Rounded.Forum),
    HISTORY_CHARTS("History", Icons.Rounded.History),
    BODY_OVERVIEW("Body Overview", Icons.Rounded.AccessibilityNew),
    EXERCISES("Exercises", Icons.AutoMirrored.Rounded.MenuBook),
    ACHIEVEMENTS("Achievements", Icons.Rounded.EmojiEvents),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

/**
 * Dynamic theme-aware shapes — automatically switch between sharp Cyberpunk cuts,
 * sleek rounded Pastel Pop windows/pills, and melted heat-forged Abyssal Metal slabs.
 */
val CyberCardShape: Shape
    @Composable get() = LocalRpeThemeTokens.current.cardShape

val CyberButtonShape: Shape
    @Composable get() = LocalRpeThemeTokens.current.buttonShape

val CyberChipShape: Shape
    @Composable get() = LocalRpeThemeTokens.current.chipShape

/**
 * Draws a crisp, zero-blur hard-offset drop shadow (used by Pastel Pop retro windows & preview cards).
 */
fun Modifier.hardOffsetShadow(
    shape: Shape,
    offset: Dp,
    color: Color
): Modifier = hardOffsetShadow(shape, offset, offset, color)

fun Modifier.hardOffsetShadow(
    shape: Shape,
    offsetX: Dp,
    offsetY: Dp,
    color: Color
): Modifier = if ((offsetX <= 0.dp && offsetY <= 0.dp) || color.alpha <= 0.01f) {
    this
} else {
    this.drawWithCache {
        val px = offsetX.toPx()
        val py = offsetY.toPx()
        val outline = shape.createOutline(size, layoutDirection, this)
        onDrawBehind {
            drawContext.canvas.save()
            drawContext.canvas.translate(px, py)
            drawOutline(outline = outline, color = color)
            drawContext.canvas.restore()
        }
    }
}

/**
 * Ambient low-opacity living-heat backdrop rendered behind screens when Abyssal Metal is active:
 * deep scorched obsidian base, slow-breathing furnace underglow, and drifting glowing ash embers.
 * Uses drawWithCache + deferred State reads so ZERO recompositions or Brush allocations occur at 60fps!
 */
@Composable
fun AbyssalHellfireBackdrop(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "hellfireBackdrop")
    val driftState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing), RepeatMode.Restart),
        label = "emberDrift"
    )
    val pulseState = infinite.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "furnacePulse"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val baseBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A0606), Color(0xFF0F0908), Color(0xFF160B09))
                )
                val magmaBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF7A1200).copy(alpha = 0.14f),
                        Color(0xFFB41400).copy(alpha = 0.22f)
                    ),
                    startY = h * 0.58f,
                    endY = h
                )
                val emberCount = 16
                val baseXs = FloatArray(emberCount) { i -> ((i * 173 + 29) % 100) / 100f * w }
                val radii = FloatArray(emberCount) { i -> (1.2f + (i % 3) * 0.85f).dp.toPx() }
                val swayAmp = 14.dp.toPx()
                val palette = arrayOf(CyberColors.LavaCore, CyberColors.MoltenOrange, Color(0xFFD62800))

                onDrawBehind {
                    val drift = driftState.value
                    val pulse = pulseState.value
                    drawRect(brush = baseBrush)
                    drawRect(brush = magmaBrush, alpha = pulse)
                    for (i in 0 until emberCount) {
                        val phase = (drift + i * 0.0625f) % 1f
                        val sway = sin(phase * PI * 3.2 + i * 1.1).toFloat() * swayAmp
                        val x = baseXs[i] + sway
                        val y = h * (1.05f - phase * 1.14f)
                        val alpha = sin(phase * PI).toFloat().coerceIn(0f, 1f) * 0.42f
                        val r = radii[i]
                        val col = palette[i % 3]
                        drawCircle(col.copy(alpha = alpha * 0.26f), r * 2.6f, Offset(x, y))
                        drawCircle(col.copy(alpha = alpha), r, Offset(x, y))
                    }
                }
            }
    )
}

/**
 * Builds a subtly heat-warped organic rounded perimeter path (simulating feTurbulence + feDisplacementMap
 * strictly on the forged-iron frame stroke, never on inner text).
 */
private fun buildHeatWarpedPerimeterPath(
    w: Float,
    h: Float,
    inset: Float,
    cornerR: Float,
    amplitudePx: Float
): Path {
    val l = inset
    val t = inset
    val r = (w - inset).coerceAtLeast(l + 4f)
    val b = (h - inset).coerceAtLeast(t + 4f)
    val cr = cornerR.coerceAtMost(minOf(r - l, b - t) * 0.35f)

    fun warp(u: Float, seed: Float): Float =
        (sin(u * PI * 4.0 + seed).toFloat() * 0.6f + sin(u * PI * 9.0 + seed * 1.7).toFloat() * 0.4f) * amplitudePx

    return Path().apply {
        moveTo(l + cr, t)
        val topSegs = 10
        for (i in 1..topSegs) {
            val u = i.toFloat() / topSegs
            val x = l + cr + (r - l - 2f * cr) * u
            val y = t + warp(u, 0.4f)
            lineTo(x, y)
        }
        quadraticTo(r, t, r, t + cr)
        val sideSegs = 6
        for (i in 1..sideSegs) {
            val u = i.toFloat() / sideSegs
            val y = t + cr + (b - t - 2f * cr) * u
            val x = r + warp(u, 2.1f)
            lineTo(x, y)
        }
        quadraticTo(r, b, r - cr, b)
        for (i in 1..topSegs) {
            val u = i.toFloat() / topSegs
            val x = r - cr - (r - l - 2f * cr) * u
            val y = b + warp(u, 3.8f)
            lineTo(x, y)
        }
        quadraticTo(l, b, l, b - cr)
        for (i in 1..sideSegs) {
            val u = i.toFloat() / sideSegs
            val y = b - cr - (b - t - 2f * cr) * u
            val x = l + warp(u, 5.2f)
            lineTo(x, y)
        }
        quadraticTo(l, t, l + cr, t)
        close()
    }
}

/**
 * Cached scorched-obsidian & molten-magma forged-iron card/CTA surface.
 * Pre-computes ALL gradients, ash-grain coordinates, volcanic fissure paths, and the heat-warped
 * perimeter path ONCE per size in drawWithCache so scrolling stays locked at 60fps!
 */
private fun Modifier.moltenForgedCardSurface(
    pulseState: State<Float>? = null,
    isCtaButton: Boolean = false
): Modifier = this.drawWithCache {
    val w = size.width
    val h = size.height

    val obsidianBrush = Brush.verticalGradient(
        colors = if (isCtaButton) {
            listOf(Color(0xFF28130C), Color(0xFF170B08), Color(0xFF100705))
        } else {
            listOf(CyberColors.ScorchedTop, Color(0xFF140D0B), CyberColors.ScorchedBottom)
        }
    )

    // Batch the pores into two paths. Larger flakes cluster along the scorched edges.
    val random = kotlin.random.Random(311)
    val slag = Path()
    val ash = Path()
    val scale = 1.dp.toPx()
    repeat(if (isCtaButton) 44 else 190) { i ->
        val x = random.nextFloat() * w
        val depth = random.nextFloat()
        val y = if (i % 2 == 0) h * depth * depth else h * (1f - depth * depth)
        val r = scale * (0.25f + random.nextFloat() * (1.5f - depth))
        with(if (i % 4 == 0) ash else slag) {
            moveTo(x - r, y)
            quadraticTo(x, y - r, x + 1.8f * r, y - r * 0.4f)
            quadraticTo(x, y + r, x - r, y)
            close()
        }
    }
    val scorch = Brush.verticalGradient(
        0f to Color(0xAA080505), 0.09f to Color(0x55320D08),
        0.28f to Color.Transparent, 0.76f to Color.Transparent, 1f to Color(0xBC050404)
    )

    data class CachedBloom(val center: Offset, val radius: Float, val brush: Brush)
    val bloomSpecs = if (isCtaButton) {
        listOf(
            Triple(Offset(w * 0.08f, h * 0.92f), maxOf(w, h) * 0.42f, 0.95f),
            Triple(Offset(w * 0.92f, h * 0.12f), maxOf(w, h) * 0.40f, 0.90f),
            Triple(Offset(w * 0.50f, h * 1.05f), w * 0.52f, 0.75f)
        )
    } else {
        listOf(
            Triple(Offset(w * 0.94f, h * 0.08f), minOf(w, h) * 0.85f, 0.78f),
            Triple(Offset(w * 0.06f, h * 0.94f), minOf(w, h) * 0.78f, 0.72f)
        )
    }
    val cachedBlooms = bloomSpecs.map { (centerPt, rad, weight) ->
        val safeRad = rad.coerceAtLeast(24f)
        CachedBloom(
            center = centerPt,
            radius = safeRad,
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to CyberColors.LavaCore.copy(alpha = (0.30f * weight).coerceIn(0f, 0.55f)),
                    0.28f to CyberColors.MagmaOrangeGlow.copy(alpha = (0.38f * weight).coerceIn(0f, 0.55f)),
                    0.62f to CyberColors.MagmaCrimsonHalo.copy(alpha = (0.35f * weight).coerceIn(0f, 0.48f)),
                    1.0f to Color.Transparent
                ),
                center = centerPt,
                radius = safeRad
            )
        )
    }

    val fissures: List<Pair<Path, Float>> = if (!isCtaButton && h >= 72.dp.toPx() && w >= 160.dp.toPx()) {
        listOf(
            Path().apply {
                moveTo(w * 0.82f, 0f)
                cubicTo(w * 0.84f, h * 0.11f, w * 0.91f, h * 0.14f, w * 0.94f, h * 0.24f)
                cubicTo(w * 0.95f, h * 0.29f, w * 0.98f, h * 0.31f, w, h * 0.35f)
            } to 1f,
            Path().apply {
                moveTo(w * 0.89f, h * 0.14f)
                cubicTo(w * 0.85f, h * 0.20f, w * 0.86f, h * 0.24f, w * 0.81f, h * 0.27f)
            } to 0.65f,
            Path().apply {
                moveTo(0f, h * 0.76f)
                cubicTo(w * 0.06f, h * 0.80f, w * 0.09f, h * 0.87f, w * 0.15f, h * 0.92f)
                cubicTo(w * 0.18f, h * 0.95f, w * 0.19f, h * 0.98f, w * 0.21f, h)
            } to 1f
        )
    } else {
        emptyList()
    }
    val fissureOuterColor = CyberColors.MagmaCrimsonHalo.copy(alpha = 0.28f)
    val fissureMidColor = CyberColors.MagmaOrangeGlow.copy(alpha = 0.46f)
    val fissureCoreColor = CyberColors.LavaCore.copy(alpha = 0.82f)
    val fissureOuterPx = 8.dp.toPx()
    val fissureMidPx = 2.dp.toPx()
    val fissureCorePx = 0.65.dp.toPx()

    val rimStart = Offset(10.dp.toPx(), 1.5.dp.toPx())
    val rimEnd = Offset((w - 10.dp.toPx()).coerceAtLeast(10f), 1.5.dp.toPx())
    val rimStrokePx = 1.4.dp.toPx()
    val rimBrush = Brush.horizontalGradient(
        listOf(Color.Transparent, CyberColors.InsetRimLight, CyberColors.LavaCore.copy(alpha = 0.26f), CyberColors.InsetRimLight, Color.Transparent)
    )

    val warpedPath = buildHeatWarpedPerimeterPath(
        w = w,
        h = h,
        inset = 1.dp.toPx(),
        cornerR = (if (isCtaButton) 15.dp else 20.dp).toPx(),
        amplitudePx = (if (isCtaButton) 0.45.dp else 0.7.dp).toPx()
    )
    val outerGlowStroke = Stroke(width = if (isCtaButton) 3.4.dp.toPx() else 2.2.dp.toPx(), join = StrokeJoin.Round)
    val innerRimStroke = Stroke(width = 1.1.dp.toPx(), join = StrokeJoin.Round)
    val outerGlowBrush = Brush.linearGradient(
        colors = listOf(
            CyberColors.MagmaCrimsonHalo.copy(alpha = if (isCtaButton) 0.82f else 0.42f),
            CyberColors.MagmaOrangeGlow.copy(alpha = if (isCtaButton) 0.95f else 0.52f),
            CyberColors.LavaCore.copy(alpha = if (isCtaButton) 0.78f else 0.36f),
            CyberColors.MagmaCrimsonHalo.copy(alpha = if (isCtaButton) 0.76f else 0.40f)
        ),
        start = Offset.Zero,
        end = Offset(w, h)
    )
    val ironRimBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF4C2B20),
            if (isCtaButton) CyberColors.MoltenOrange else Color(0xFF8C3B1A),
            Color(0xFF3E2219)
        )
    )
    val hotAmberStrokeBrush = if (isCtaButton) {
        Brush.linearGradient(listOf(CyberColors.MoltenOrange, CyberColors.LavaCore, CyberColors.MoltenOrange))
    } else null

    onDrawBehind {
        val pulse = pulseState?.value ?: 0.55f
        val bloomAlpha = if (isCtaButton) (0.72f + 0.28f * pulse).coerceIn(0f, 1f) else 0.65f

        drawRect(brush = obsidianBrush)

        for (b in cachedBlooms) {
            drawCircle(brush = b.brush, radius = b.radius, center = b.center, alpha = bloomAlpha)
        }

        drawRect(scorch)
        drawPath(slag, Color(0x65030101))
        drawPath(ash, Color(0x26FFBB82))

        for ((path, wScale) in fissures) {
            drawPath(path, fissureOuterColor, style = Stroke(fissureOuterPx * wScale, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, fissureMidColor, style = Stroke(fissureMidPx * wScale, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, fissureCoreColor, style = Stroke(fissureCorePx * wScale, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        drawLine(brush = rimBrush, start = rimStart, end = rimEnd, strokeWidth = rimStrokePx)
        drawPath(path = warpedPath, brush = outerGlowBrush, alpha = bloomAlpha, style = outerGlowStroke)
        drawPath(path = warpedPath, brush = ironRimBrush, style = innerRimStroke)
        if (hotAmberStrokeBrush != null && pulse > 0.05f) {
            drawPath(path = warpedPath, brush = hotAmberStrokeBrush, alpha = pulse * 0.65f, style = innerRimStroke)
        }
    }
}

/**
 * Core tactile button primitive:
 * - Zero Material3 minimumInteractiveComponentSize shadow mismatch!
 * - In Pastel Pop: exact-bounds sibling shadow (2dp x 3dp for pills/squares, 1.5dp x 2.5dp for circles)
 *   + genuine tactile press shift (translates onto shadow -> box-shadow: 0 0 0).
 * - In Abyssal Metal: breathing molten ember halo + cached organic heat-warped scorched iron frame.
 */
@Composable
private fun ThemedTactileButton(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    shape: Shape,
    containerColor: Color,
    contentColor: Color,
    borderWidth: Dp,
    borderColor: Color,
    contentPadding: PaddingValues,
    pastelShadowX: Dp = 2.dp,
    pastelShadowY: Dp = 3.dp,
    isAbyssalPrimaryCta: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val tokens = LocalRpeThemeTokens.current
    val isPastel = tokens.mode == ThemeMode.PASTEL_POP
    val isAbyssal = tokens.mode == ThemeMode.ABYSSAL_METAL
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    // Deferred State<Float> read inside drawWithCache -> ZERO 60fps button recompositions!
    val emberPulseState: State<Float>? = if (isAbyssal && isAbyssalPrimaryCta && enabled) {
        val inf = rememberInfiniteTransition(label = "emberBreathe")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "emberPulse"
        )
    } else {
        null
    }

    val showPastelShadow = isPastel && enabled && (pastelShadowX > 0.dp || pastelShadowY > 0.dp)
    val pressOffsetX = if (showPastelShadow && isPressed) pastelShadowX else 0.dp
    val pressOffsetY = if (showPastelShadow && isPressed) pastelShadowY else 0.dp

    val outerMod = if (showPastelShadow) {
        modifier.padding(end = pastelShadowX, bottom = pastelShadowY)
    } else if (isAbyssal && isAbyssalPrimaryCta && enabled) {
        modifier.shadow(
            elevation = 8.dp,
            shape = shape,
            ambientColor = CyberColors.MoltenOrange,
            spotColor = CyberColors.BloodGlow
        )
    } else {
        modifier
    }

    Box(
        modifier = outerMod,
        propagateMinConstraints = true
    ) {
        // 1. Exact-bounds sibling hard shadow (identical width, height & radius to face!)
        if (showPastelShadow) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = pastelShadowX, y = pastelShadowY)
                    .clip(shape)
                    .background(CyberColors.PastelPlum)
            )
        }

        // 2. Actual clickable button face (translates onto shadow when pressed!)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(x = pressOffsetX, y = pressOffsetY)
                .defaultMinSize(minHeight = 38.dp)
                .clip(shape)
                .background(containerColor)
                .then(
                    if (isAbyssal && isAbyssalPrimaryCta && enabled) {
                        Modifier.moltenForgedCardSurface(pulseState = emberPulseState, isCtaButton = true)
                    } else if (isAbyssal && enabled) {
                        Modifier
                            .background(Brush.verticalGradient(listOf(Color(0xFF1D1311), Color(0xFF110B0A))))
                            .border(borderWidth, borderColor, shape)
                    } else {
                        Modifier.border(borderWidth, borderColor, shape)
                    }
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true),
                    enabled = enabled,
                    onClick = {
                        ThemeSoundEngine.play(SoundCue.UI_TAP)
                        onClick()
                    }
                )
                .padding(contentPadding)
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                ProvideTextStyle(MaterialTheme.typography.labelLarge) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        content = content
                    )
                }
            }
        }
    }
}

@Composable
fun CyberButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val tokens = LocalRpeThemeTokens.current
    val isAbyssal = tokens.mode == ThemeMode.ABYSSAL_METAL
    val effectiveContainer = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)
        tokens.mode == ThemeMode.PASTEL_POP && containerColor == MaterialTheme.colorScheme.primary -> CyberColors.PastelLavender
        isAbyssal && containerColor == MaterialTheme.colorScheme.primary -> Color(0xFF1E0F0B)
        else -> containerColor
    }
    val effectiveContent = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        tokens.mode == ThemeMode.PASTEL_POP && containerColor == MaterialTheme.colorScheme.primary -> CyberColors.PastelPlum
        isAbyssal && containerColor == MaterialTheme.colorScheme.primary -> Color(0xFFFFE1B3)
        else -> contentColor
    }
    val borderColor = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum.copy(alpha = if (enabled) 1f else 0.4f)
        ThemeMode.ABYSSAL_METAL -> CyberColors.MoltenOrange.copy(alpha = if (enabled) 0.9f else 0.3f)
        ThemeMode.FORGE, ThemeMode.CYBERPUNK -> containerColor.copy(alpha = if (enabled) 0.9f else 0.3f)
    }

    ThemedTactileButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = tokens.buttonShape,
        containerColor = effectiveContainer,
        contentColor = effectiveContent,
        borderWidth = tokens.buttonBorderWidth,
        borderColor = borderColor,
        contentPadding = contentPadding,
        pastelShadowX = 2.dp,
        pastelShadowY = 3.dp,
        isAbyssalPrimaryCta = isAbyssal && containerColor == MaterialTheme.colorScheme.primary,
        content = content
    )
}

@Composable
fun CyberTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    shapeOverride: Shape? = null,
    pastelShadowX: Dp = 2.dp,
    pastelShadowY: Dp = 3.dp,
    breatheEmber: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val tokens = LocalRpeThemeTokens.current
    val shape = shapeOverride ?: tokens.buttonShape
    val container = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
        tokens.mode == ThemeMode.PASTEL_POP -> CyberColors.PastelButter
        tokens.mode == ThemeMode.ABYSSAL_METAL -> Color(0xFF19100E)
        else -> accentColor.copy(alpha = 0.16f)
    }
    val contentCol = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        tokens.mode == ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        tokens.mode == ThemeMode.ABYSSAL_METAL -> if (accentColor == MaterialTheme.colorScheme.primary) Color(0xFFF5EFEA) else accentColor
        else -> accentColor
    }
    val borderCol = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum.copy(alpha = if (enabled) 1f else 0.4f)
        ThemeMode.ABYSSAL_METAL -> CyberColors.MoltenOrange.copy(alpha = if (enabled) 0.65f else 0.22f)
        ThemeMode.FORGE, ThemeMode.CYBERPUNK -> accentColor.copy(alpha = if (enabled) 0.5f else 0.2f)
    }

    ThemedTactileButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        containerColor = container,
        contentColor = contentCol,
        borderWidth = tokens.buttonBorderWidth,
        borderColor = borderCol,
        contentPadding = contentPadding,
        pastelShadowX = pastelShadowX,
        pastelShadowY = pastelShadowY,
        isAbyssalPrimaryCta = breatheEmber && tokens.mode == ThemeMode.ABYSSAL_METAL,
        content = content
    )
}

@Composable
fun CyberOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val tokens = LocalRpeThemeTokens.current
    val borderCol = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum.copy(alpha = if (enabled) 1f else 0.4f)
        ThemeMode.ABYSSAL_METAL -> Color(0xFF563429).copy(alpha = if (enabled) 0.9f else 0.35f)
        ThemeMode.FORGE, ThemeMode.CYBERPUNK -> accentColor.copy(alpha = if (enabled) 0.65f else 0.25f)
    }
    val textCol = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        tokens.mode == ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        else -> accentColor
    }
    val bgCol = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelCream
        ThemeMode.ABYSSAL_METAL -> Color(0xFF110B0A)
        ThemeMode.FORGE, ThemeMode.CYBERPUNK -> Color.Transparent
    }

    ThemedTactileButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = tokens.buttonShape,
        containerColor = bgCol,
        contentColor = textCol,
        borderWidth = tokens.buttonBorderWidth,
        borderColor = borderCol,
        contentPadding = contentPadding,
        pastelShadowX = 2.dp,
        pastelShadowY = 3.dp,
        isAbyssalPrimaryCta = false,
        content = content
    )
}

@Composable
fun CyberCard(
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalRpeThemeTokens.current
    val shape = tokens.cardShape
    val isAbyssal = tokens.mode == ThemeMode.ABYSSAL_METAL
    val isPastel = tokens.mode == ThemeMode.PASTEL_POP

    val borderColor = when {
        tokens.useAccentForCardBorder -> accentColor.copy(alpha = 0.45f)
        isAbyssal -> Color.Transparent // Drawn organically by heat-warped Canvas frame!
        else -> tokens.defaultCardBorderColor
    }

    val outerMod = when {
        isPastel -> modifier
            .padding(end = 3.dp, bottom = 3.dp)
            .hardOffsetShadow(shape = shape, offsetX = 2.5.dp, offsetY = 3.dp, color = CyberColors.PastelPlum)
        isAbyssal -> modifier
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = Color(0xFF000000),
                spotColor = Color(0xCC3D0900)
            )
        else -> modifier
    }.let {
        if (onClick != null) {
            it.clickable {
                ThemeSoundEngine.play(SoundCue.UI_TAP)
                onClick()
            }
        } else {
            it
        }
    }

    Card(
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (isAbyssal) CyberColors.ScorchedBottom else containerColor
        ),
        border = if (isAbyssal) null else BorderStroke(tokens.cardBorderWidth, borderColor),
        modifier = outerMod
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (tokens.mode == ThemeMode.FORGE) {
                        Modifier.drawWithCache {
                            val finish = Brush.verticalGradient(listOf(Color(0x1FFFFFFF), Color.Transparent, Color(0x50000000)))
                            val seam = Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFFFB45C), Color.Transparent))
                            val pitch = 3.dp.toPx()
                            onDrawBehind {
                                drawRect(finish)
                                var y = pitch
                                while (y < size.height) {
                                    drawLine(Color(0x08FFFFFF), Offset(0f, y), Offset(size.width, y))
                                    y += pitch
                                }
                                drawLine(seam, Offset(0f, 1.dp.toPx()), Offset(size.width, 1.dp.toPx()), 1.dp.toPx())
                                for (x in listOf(7.dp.toPx(), size.width - 7.dp.toPx())) {
                                    drawCircle(Color(0xFFAD805B), 1.6.dp.toPx(), Offset(x, 7.dp.toPx()))
                                }
                            }
                        }
                    } else if (isAbyssal) {
                        Modifier.moltenForgedCardSurface(pulseState = null, isCtaButton = false)
                    } else {
                        Modifier
                    }
                )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                when {
                    tokens.showRetroWindowDots -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFFFFE5F2), CyberColors.PastelButter.copy(alpha = 0.85f))
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = 3.5.dp)
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFFF99C8)).border(1.dp, CyberColors.PastelPlum, CircleShape))
                            Box(Modifier.size(7.dp).clip(CircleShape).background(CyberColors.PastelLavender).border(1.dp, CyberColors.PastelPlum, CircleShape))
                            Box(Modifier.size(7.dp).clip(CircleShape).background(CyberColors.PastelButter).border(1.dp, CyberColors.PastelPlum, CircleShape))
                            Spacer(Modifier.weight(1f))
                            Text(text = "✦", fontSize = 9.sp, color = CyberColors.PastelPlum)
                        }
                        HorizontalDivider(thickness = 1.5.dp, color = CyberColors.PastelPlum)
                    }

                    tokens.showForgedMetalRidge -> {
                        // Smooth smoldering molten ember seam (NO artificial zigzags!)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            CyberColors.MagmaCrimsonHalo,
                                            CyberColors.MoltenOrange.copy(alpha = 0.85f),
                                            CyberColors.LavaCore.copy(alpha = 0.9f),
                                            CyberColors.MoltenOrange.copy(alpha = 0.85f),
                                            CyberColors.MagmaCrimsonHalo,
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                    }

                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            accentColor,
                                            accentColor.copy(alpha = 0.25f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
fun CyberSectionHeader(
    title: String,
    subtitle: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null
) {
    val tokens = LocalRpeThemeTokens.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(26.dp)
                    .background(accentColor)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = if (tokens.mode == ThemeMode.PASTEL_POP) title else title.uppercase(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun CyberCompactTopBar(
    currentTab: SidebarTab,
    hasActiveWorkout: Boolean,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val tokens = LocalRpeThemeTokens.current
    val isAbyssal = tokens.mode == ThemeMode.ABYSSAL_METAL
    val isPastel = tokens.mode == ThemeMode.PASTEL_POP
    val topBarBg = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelCream
        ThemeMode.ABYSSAL_METAL -> Color(0xFF140D0B)
        ThemeMode.FORGE, ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val topBarBorder = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        ThemeMode.ABYSSAL_METAL -> CyberColors.MoltenOrange
        ThemeMode.FORGE, ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(topBarBg)
                .then(
                    if (isAbyssal) {
                        Modifier.drawWithCache {
                            val bgBrush = Brush.verticalGradient(
                                listOf(Color(0xFF1E1411), Color(0xFF100A08))
                            )
                            val center = Offset(72.dp.toPx(), size.height * 0.6f)
                            val rad = 52.dp.toPx()
                            val bloomBrush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0.0f to CyberColors.LavaCore.copy(alpha = 0.22f),
                                    0.45f to CyberColors.MagmaOrangeGlow.copy(alpha = 0.26f),
                                    1.0f to Color.Transparent
                                ),
                                center = center,
                                radius = rad
                            )
                            onDrawBehind {
                                drawRect(brush = bgBrush)
                                drawCircle(brush = bloomBrush, radius = rad, center = center)
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        androidx.compose.foundation.layout.WindowInsets.displayCutout.only(
                            androidx.compose.foundation.layout.WindowInsetsSides.Top +
                                androidx.compose.foundation.layout.WindowInsetsSides.Horizontal
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    val menuShape = if (isPastel) tokens.chipShape else tokens.buttonShape
                    val menuBg = when (tokens.mode) {
                        ThemeMode.PASTEL_POP -> CyberColors.PastelButter
                        ThemeMode.ABYSSAL_METAL -> Color(0xFF1E1310)
                        ThemeMode.FORGE, ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val menuBorder = when (tokens.mode) {
                        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
                        ThemeMode.ABYSSAL_METAL -> CyberColors.MoltenOrange.copy(alpha = 0.78f)
                        ThemeMode.FORGE, ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    }
                    val menuTint = when (tokens.mode) {
                        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
                        ThemeMode.ABYSSAL_METAL -> CyberColors.LavaCore
                        ThemeMode.FORGE, ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary
                    }
                    val menuInteraction = remember { MutableInteractionSource() }
                    val menuPressed by menuInteraction.collectIsPressedAsState()

                    // Clean 36dp menu button optically centered on the same axis as the logo & title
                    Box(contentAlignment = Alignment.Center) {
                        if (isPastel) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .offset(x = 2.dp, y = 2.dp)
                                    .clip(menuShape)
                                    .background(CyberColors.PastelPlum)
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .offset(
                                    x = if (isPastel && menuPressed) 2.dp else 0.dp,
                                    y = if (isPastel && menuPressed) 2.dp else 0.dp
                                )
                                .clip(menuShape)
                                .background(menuBg)
                                .border(tokens.buttonBorderWidth, menuBorder, menuShape)
                                .clickable(
                                    interactionSource = menuInteraction,
                                    indication = ripple(bounded = true),
                                    onClick = {
                                        ThemeSoundEngine.play(SoundCue.UI_TAP)
                                        onOpenMenu()
                                    }
                                )
                        ) {
                            if (hasActiveWorkout && currentTab != SidebarTab.TEMPLATES) {
                                BadgedBox(badge = { Badge(containerColor = MaterialTheme.colorScheme.secondary) }) {
                                    Icon(Icons.Rounded.Menu, "Open menu", tint = menuTint, modifier = Modifier.size(20.dp))
                                }
                            } else {
                                Icon(Icons.Rounded.Menu, "Open menu", tint = menuTint, modifier = Modifier.size(20.dp))
                            }
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    val logoShape = if (isPastel) CircleShape else tokens.chipShape
                    Image(
                        painter = painterResource(id = tokens.logoResId),
                        contentDescription = "RPE 11",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(logoShape)
                            .border(
                                width = if (isPastel) 2.dp else 1.5.dp,
                                color = when (tokens.mode) {
                                    ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
                                    ThemeMode.ABYSSAL_METAL -> CyberColors.MoltenOrange.copy(alpha = 0.85f)
                                    ThemeMode.FORGE, ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                },
                                shape = logoShape
                            )
                    )

                    Spacer(Modifier.width(9.dp))

                    Text(
                        text = if (isAbyssal) "ᛟ RPE 11" else "RPE 11",
                        fontFamily = tokens.headerFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        letterSpacing = if (isPastel) 0.3.sp else 1.6.sp,
                        color = when (tokens.mode) {
                            ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
                            ThemeMode.ABYSSAL_METAL -> Color(0xFFFFE1B3)
                            ThemeMode.FORGE, ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary
                        }
                    )
                    Text(
                        text = "${tokens.brandSeparator}${currentTab.label.uppercase()}",
                        fontFamily = tokens.headerFontFamily,
                        fontWeight = if (isPastel) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp,
                        color = if (isAbyssal) CyberColors.MoltenOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (trailing != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        content = trailing
                    )
                }
            }
        }
        if (isAbyssal) {
            // Smooth smoldering molten heat-bloom divider (no sharp repetitive zigzags!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFF2B120C),
                                CyberColors.MagmaCrimsonHalo,
                                CyberColors.MoltenOrange,
                                CyberColors.LavaCore,
                                CyberColors.MoltenOrange,
                                CyberColors.MagmaCrimsonHalo,
                                Color(0xFF2B120C)
                            )
                        )
                    )
            )
        } else {
            HorizontalDivider(
                thickness = if (isPastel) 2.dp else 1.dp,
                color = topBarBorder
            )
        }
    }
}

@Composable
fun CyberDrawerContent(
    selectedTab: SidebarTab,
    hasActiveWorkout: Boolean,
    unlockedAchievementsCount: Int,
    totalAchievementsCount: Int,
    onSelectTab: (SidebarTab) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalRpeThemeTokens.current
    val isAbyssal = tokens.mode == ThemeMode.ABYSSAL_METAL
    val isPastel = tokens.mode == ThemeMode.PASTEL_POP
    val primaryTabs = listOf(
        SidebarTab.PROFILE,
        SidebarTab.TEMPLATES,
        SidebarTab.COACH_CHAT,
        SidebarTab.HISTORY_CHARTS,
        SidebarTab.BODY_OVERVIEW,
        SidebarTab.EXERCISES,
        SidebarTab.ACHIEVEMENTS
    )
    val drawerBg = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelCream
        ThemeMode.ABYSSAL_METAL -> Color(0xFF100A09)
        ThemeMode.FORGE, ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val drawerBorder = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        ThemeMode.ABYSSAL_METAL -> Color(0xFF543025)
        ThemeMode.FORGE, ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    }

    Column(
        modifier = modifier
            .width(264.dp)
            .fillMaxHeight()
            .background(drawerBg)
            .border(width = tokens.cardBorderWidth, color = drawerBorder)
            .padding(vertical = 16.dp, horizontal = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val logoShape = if (isPastel) CircleShape else tokens.chipShape
                    Image(
                        painter = painterResource(id = tokens.logoResId),
                        contentDescription = "RPE 11 Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(logoShape)
                            .border(
                                tokens.buttonBorderWidth,
                                if (isAbyssal) CyberColors.MoltenOrange else drawerBorder,
                                logoShape
                            )
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "RPE 11",
                            fontFamily = tokens.headerFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            letterSpacing = if (isPastel) 0.5.sp else 2.0.sp,
                            color = when (tokens.mode) {
                                ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
                                ThemeMode.ABYSSAL_METAL -> Color(0xFFFFE1B3)
                                ThemeMode.FORGE, ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary
                            }
                        )
                        Text(
                            text = tokens.brandSubtitle,
                            fontFamily = tokens.headerFontFamily,
                            fontSize = 9.sp,
                            color = if (isAbyssal) CyberColors.MoltenOrange else MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(
                    onClick = {
                        ThemeSoundEngine.play(SoundCue.UI_TAP)
                        onClose()
                    },
                    modifier = Modifier
                        .size(34.dp)
                        .clip(tokens.chipShape)
                        .background(if (isPastel) CyberColors.PastelPinkBg else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .then(
                            when (tokens.mode) {
                                ThemeMode.PASTEL_POP -> Modifier.border(2.dp, CyberColors.PastelPlum, tokens.chipShape)
                                ThemeMode.ABYSSAL_METAL -> Modifier.border(1.5.dp, CyberColors.MoltenOrange.copy(alpha = 0.7f), tokens.chipShape)
                                ThemeMode.FORGE, ThemeMode.CYBERPUNK -> Modifier
                            }
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close sidebar",
                        tint = if (isPastel) CyberColors.PastelPlum else MaterialTheme.colorScheme.primary
                    )
                }
            }

            HorizontalDivider(
                thickness = if (isPastel) 1.5.dp else 1.dp,
                color = if (isAbyssal) CyberColors.MoltenOrange.copy(alpha = 0.4f) else drawerBorder.copy(alpha = if (isPastel) 1f else 0.55f),
                modifier = Modifier.padding(vertical = 6.dp)
            )

            primaryTabs.forEach { tab ->
                val badgeText = when {
                    tab == SidebarTab.TEMPLATES && hasActiveWorkout -> "LIVE"
                    tab == SidebarTab.ACHIEVEMENTS && totalAchievementsCount > 0 ->
                        "$unlockedAchievementsCount/$totalAchievementsCount"
                    else -> null
                }
                DrawerNavItem(
                    tab = tab,
                    selected = selectedTab == tab,
                    badgeText = badgeText,
                    onClick = {
                        ThemeSoundEngine.play(SoundCue.UI_TAP)
                        onSelectTab(tab)
                    }
                )
            }
        }

        Column {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            DrawerNavItem(
                tab = SidebarTab.SETTINGS,
                selected = selectedTab == SidebarTab.SETTINGS,
                badgeText = null,
                onClick = {
                    ThemeSoundEngine.play(SoundCue.UI_TAP)
                    onSelectTab(SidebarTab.SETTINGS)
                }
            )
        }
    }
}

@Composable
private fun DrawerNavItem(
    tab: SidebarTab,
    selected: Boolean,
    badgeText: String?,
    onClick: () -> Unit
) {
    val tokens = LocalRpeThemeTokens.current
    val bgColor by animateColorAsState(
        targetValue = when {
            !selected -> Color.Transparent
            tokens.mode == ThemeMode.PASTEL_POP -> CyberColors.PastelLavender
            tokens.mode == ThemeMode.ABYSSAL_METAL -> Color(0xFF28120B)
            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        },
        label = "drawerBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            selected && tokens.mode == ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
            selected && tokens.mode == ThemeMode.ABYSSAL_METAL -> Color(0xFFFFE1B3)
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "drawerContent"
    )
    val shape = tokens.navItemShape
    val selectedBorderColor = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        ThemeMode.ABYSSAL_METAL -> CyberColors.MoltenOrange.copy(alpha = 0.85f)
        ThemeMode.FORGE, ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (selected && tokens.mode == ThemeMode.PASTEL_POP) Modifier.padding(end = 2.dp, bottom = 3.dp) else Modifier)
    ) {
        if (selected && tokens.mode == ThemeMode.PASTEL_POP) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = 2.dp, y = 3.dp)
                    .clip(shape)
                    .background(CyberColors.PastelPlum)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(shape)
                .background(bgColor)
                .then(
                    if (selected) {
                        Modifier.border(tokens.buttonBorderWidth, selectedBorderColor, shape)
                    } else {
                        Modifier
                    }
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (selected) {
                    when {
                        tokens.useStarHeartAccents -> {
                            Text(text = "♥", fontSize = 12.sp, color = CyberColors.PastelPlum)
                            Spacer(Modifier.width(6.dp))
                        }
                        tokens.mode == ThemeMode.ABYSSAL_METAL -> {
                            Text(text = "⛧", fontSize = 13.sp, color = CyberColors.MoltenOrange)
                            Spacer(Modifier.width(6.dp))
                        }
                        else -> {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(22.dp)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                    }
                }
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (badgeText != null) {
                val badgeBg = if (tokens.mode == ThemeMode.PASTEL_POP) CyberColors.PastelButter else MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
                val badgeFg = if (tokens.mode == ThemeMode.PASTEL_POP) CyberColors.PastelPlum else MaterialTheme.colorScheme.secondary
                Box(
                    modifier = Modifier
                        .clip(tokens.chipShape)
                        .background(badgeBg)
                        .then(
                            if (tokens.mode == ThemeMode.PASTEL_POP) {
                                Modifier.border(1.5.dp, CyberColors.PastelPlum, tokens.chipShape)
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg
                    )
                }
            }
        }
    }
}
