package com.antigravity.ironlog.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import kotlin.math.cos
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
 * sleek rounded Pastel Pop windows/pills, and charred forged Abyssal Metal jagged iron slabs.
 */
val CyberCardShape: Shape
    @Composable get() = LocalRpeThemeTokens.current.cardShape

val CyberButtonShape: Shape
    @Composable get() = LocalRpeThemeTokens.current.buttonShape

val CyberChipShape: Shape
    @Composable get() = LocalRpeThemeTokens.current.chipShape

/**
 * Draws a crisp, zero-blur hard-offset drop shadow (Pastel Pop retro windows & Abyssal Metal scorched forge depth).
 */
fun Modifier.hardOffsetShadow(
    shape: Shape,
    offset: Dp,
    color: Color
): Modifier = if (offset <= 0.dp || color.alpha <= 0.01f) {
    this
} else {
    this.drawBehind {
        val px = offset.toPx()
        val outline = shape.createOutline(size, layoutDirection, this)
        drawContext.canvas.save()
        drawContext.canvas.translate(px, px)
        drawOutline(outline = outline, color = color)
        drawContext.canvas.restore()
    }
}

/**
 * Ambient living-hellfire backdrop rendered behind screens when Abyssal Metal is active:
 * dark charred obsidian base, pulsing furnace glow at bottom edge, and slow-drifting molten embers.
 */
@Composable
fun AbyssalHellfireBackdrop(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "hellfireBackdrop")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "emberDrift"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Reverse),
        label = "furnacePulse"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        // Deep volcanic obsidian base with charred vignette
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF090606), Color(0xFF0E0908), Color(0xFF170B08))
            )
        )
        // Pulsing bottom furnace magma underglow
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFF6B1100).copy(alpha = 0.16f * pulse),
                    Color(0xFFFF3B00).copy(alpha = 0.24f * pulse)
                ),
                startY = h * 0.62f,
                endY = h
            )
        )
        // Subtle top forge heat haze
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFF2400).copy(alpha = 0.10f * pulse), Color.Transparent),
                startY = 0f,
                endY = h * 0.22f
            )
        )
        // 22 slow-drifting glowing embers rising from the abyss
        for (i in 0 until 22) {
            val phase = (drift + i * 0.047f) % 1f
            val baseX = ((i * 173 + 37) % 100) / 100f * w
            val x = baseX + sin(phase * PI * 4 + i).toFloat() * 14.dp.toPx()
            val y = h * (1.04f - phase * 1.12f)
            val alpha = sin(phase * PI).toFloat().coerceIn(0f, 1f) * 0.55f
            val r = (1.4f + (i % 3) * 1.1f).dp.toPx()
            val col = when (i % 3) {
                0 -> CyberColors.LavaCore
                1 -> CyberColors.MoltenOrange
                else -> CyberColors.BloodGlow
            }
            drawCircle(col.copy(alpha = alpha * 0.35f), r * 2.6f, Offset(x, y))
            drawCircle(col.copy(alpha = alpha), r, Offset(x, y))
        }
    }
}

/**
 * Draws charred iron corner bolts, glowing molten lava veins & subtle occult rune etchings
 * directly inspired by forged hellfire metal plates.
 */
private fun DrawScope.drawAbyssalCharredPlateDetails(
    accentColor: Color,
    intenseLavaBorder: Boolean = false
) {
    val w = size.width
    val h = size.height
    val inset = 8.dp.toPx()

    // 1. Subtle scorched edge shading (burnt vignette inside the iron plate)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color(0x66040202)),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = maxOf(w, h) * 0.75f
        )
    )

    // 2. Molten lava crack veins seeping in from top-right, bottom-left & edges
    val crackAlpha = if (intenseLavaBorder) 0.96f else 0.78f
    val lavaCracks = listOf(
        // Top-left crack vein
        listOf(Offset(w * 0.14f, 0f), Offset(w * 0.17f, h * 0.12f), Offset(w * 0.22f, h * 0.16f)),
        // Top-right molten fissure
        listOf(Offset(w * 0.78f, 0f), Offset(w * 0.81f, h * 0.14f), Offset(w * 0.87f, h * 0.22f), Offset(w, h * 0.26f)),
        // Bottom-left lava crack
        listOf(Offset(0f, h * 0.74f), Offset(w * 0.08f, h * 0.80f), Offset(w * 0.15f, h * 0.88f), Offset(w * 0.19f, h)),
        // Bottom-right fissure
        listOf(Offset(w * 0.72f, h), Offset(w * 0.77f, h * 0.86f), Offset(w * 0.84f, h * 0.81f), Offset(w, h * 0.75f))
    )
    lavaCracks.forEach { pts ->
        val path = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (k in 1 until pts.size) lineTo(pts[k].x, pts[k].y)
        }
        // Wide red-orange heat glow
        drawPath(path, CyberColors.BloodGlow.copy(alpha = crackAlpha * 0.40f), style = Stroke(if (intenseLavaBorder) 7.dp.toPx() else 4.5.dp.toPx(), cap = StrokeCap.Round))
        // Molten magma orange mid-vein
        drawPath(path, CyberColors.MoltenOrange.copy(alpha = crackAlpha * 0.85f), style = Stroke(if (intenseLavaBorder) 3.dp.toPx() else 1.8.dp.toPx(), cap = StrokeCap.Round))
        // White-hot lava core hairline
        drawPath(path, CyberColors.LavaCore.copy(alpha = crackAlpha), style = Stroke(if (intenseLavaBorder) 1.3.dp.toPx() else 0.9.dp.toPx(), cap = StrokeCap.Round))
    }

    // 3. Intense molten bottom ember underglow on CTA buttons or subtle ember glow on cards
    val glowH = if (intenseLavaBorder) h * 0.45f else 18.dp.toPx().coerceAtMost(h * 0.35f)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, CyberColors.MoltenOrange.copy(alpha = if (intenseLavaBorder) 0.28f else 0.12f)),
            startY = h - glowH,
            endY = h
        ),
        topLeft = Offset(0f, h - glowH),
        size = Size(w, glowH)
    )

    // 4. Subtle occult inverted pentagram + glowing runes etched into far-right forged iron margin (only on taller cards)
    if (!intenseLavaBorder && h >= 88.dp.toPx() && w >= 180.dp.toPx()) {
        val sigilCx = w - 26.dp.toPx()
        val sigilCy = h * 0.56f
        val sigilR = 16.dp.toPx()
        // Faint etched inverted pentagram
        val pts = (0 until 5).map { i ->
            val a = ((90.0 + i * 72.0) * PI / 180.0).toFloat()
            Offset(sigilCx + cos(a) * sigilR, sigilCy + sin(a) * sigilR)
        }
        val order = listOf(0, 2, 4, 1, 3, 0)
        val p = Path().apply {
            moveTo(pts[order[0]].x, pts[order[0]].y)
            for (k in 1 until order.size) lineTo(pts[order[k]].x, pts[order[k]].y)
        }
        drawCircle(CyberColors.BloodGlow.copy(alpha = 0.15f), sigilR, Offset(sigilCx, sigilCy), style = Stroke(1.dp.toPx()))
        drawPath(p, CyberColors.MoltenOrange.copy(alpha = 0.18f), style = Stroke(1.1.dp.toPx()))

        // Tiny glowing runic marks along right edge (inspired by reference image)
        val rx = w - 11.dp.toPx()
        val ry = 22.dp.toPx()
        drawLine(CyberColors.MoltenOrange.copy(alpha = 0.55f), Offset(rx, ry), Offset(rx, ry + 10.dp.toPx()), 1.3.dp.toPx())
        drawLine(CyberColors.LavaCore.copy(alpha = 0.55f), Offset(rx - 3.dp.toPx(), ry + 3.dp.toPx()), Offset(rx + 3.dp.toPx(), ry + 6.dp.toPx()), 1.1.dp.toPx())
    }

    // 5. Four forged corner iron rivets (bolted metal corners like reference image)
    val rivetOffsets = listOf(
        Offset(inset, inset),
        Offset(w - inset, inset),
        Offset(inset, h - inset),
        Offset(w - inset, h - inset)
    )
    rivetOffsets.forEach { pos ->
        drawCircle(Color(0xFF090606), 3.3.dp.toPx(), pos)
        drawCircle(Color(0xFF59443B), 2.2.dp.toPx(), pos)
        drawCircle(accentColor.copy(alpha = if (intenseLavaBorder) 0.85f else 0.32f), 1.0.dp.toPx(), pos - Offset(0.5f, 0.5f))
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
    val shape = tokens.buttonShape
    val isAbyssal = tokens.mode == ThemeMode.ABYSSAL_METAL
    val effectiveContainer = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)
        tokens.mode == ThemeMode.PASTEL_POP && containerColor == MaterialTheme.colorScheme.primary -> CyberColors.PastelLavender
        isAbyssal && containerColor == MaterialTheme.colorScheme.primary -> Color(0xFF23110A)
        else -> containerColor
    }
    val effectiveContent = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        tokens.mode == ThemeMode.PASTEL_POP && containerColor == MaterialTheme.colorScheme.primary -> CyberColors.PastelPlum
        isAbyssal && containerColor == MaterialTheme.colorScheme.primary -> Color(0xFFFFD89B)
        else -> contentColor
    }
    val borderColor = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum.copy(alpha = if (enabled) 1f else 0.4f)
        ThemeMode.ABYSSAL_METAL -> CyberColors.MoltenOrange.copy(alpha = if (enabled) 0.96f else 0.35f)
        ThemeMode.CYBERPUNK -> containerColor.copy(alpha = if (enabled) 0.9f else 0.3f)
    }

    val shadowMod = if (tokens.hardShadowOffset > 0.dp && enabled) {
        val btnShadow = 2.5.dp
        Modifier
            .padding(end = btnShadow, bottom = btnShadow)
            .hardOffsetShadow(shape = shape, offset = btnShadow, color = tokens.hardShadowColor)
    } else {
        Modifier
    }

    val abyssalLavaMod = if (isAbyssal && enabled) {
        Modifier.drawWithContent {
            drawContent()
            drawAbyssalCharredPlateDetails(accentColor = CyberColors.LavaCore, intenseLavaBorder = true)
        }
    } else {
        Modifier
    }

    Surface(
        onClick = {
            ThemeSoundEngine.play(SoundCue.UI_TAP)
            onClick()
        },
        enabled = enabled,
        shape = shape,
        color = effectiveContainer,
        contentColor = effectiveContent,
        border = BorderStroke(tokens.buttonBorderWidth, borderColor),
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .then(shadowMod)
            .then(abyssalLavaMod)
    ) {
        CompositionLocalProvider(LocalContentColor provides effectiveContent) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(contentPadding),
                    content = content
                )
            }
        }
    }
}

@Composable
fun CyberTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val tokens = LocalRpeThemeTokens.current
    val shape = tokens.buttonShape
    val container = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
        tokens.mode == ThemeMode.PASTEL_POP -> CyberColors.PastelButter
        tokens.mode == ThemeMode.ABYSSAL_METAL -> Color(0xFF211714)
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
        ThemeMode.ABYSSAL_METAL -> CyberColors.MoltenOrange.copy(alpha = if (enabled) 0.78f else 0.25f)
        ThemeMode.CYBERPUNK -> accentColor.copy(alpha = if (enabled) 0.5f else 0.2f)
    }
    val shadowMod = if ((tokens.mode == ThemeMode.PASTEL_POP || tokens.mode == ThemeMode.ABYSSAL_METAL) && enabled) {
        Modifier
            .padding(end = 2.5.dp, bottom = 2.5.dp)
            .hardOffsetShadow(shape = shape, offset = 2.5.dp, color = tokens.hardShadowColor)
    } else {
        Modifier
    }

    Surface(
        onClick = {
            ThemeSoundEngine.play(SoundCue.UI_TAP)
            onClick()
        },
        enabled = enabled,
        shape = shape,
        color = container,
        contentColor = contentCol,
        border = BorderStroke(tokens.buttonBorderWidth, borderCol),
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .then(shadowMod)
    ) {
        CompositionLocalProvider(LocalContentColor provides contentCol) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(contentPadding),
                    content = content
                )
            }
        }
    }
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
    val shape = tokens.buttonShape
    val borderCol = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum.copy(alpha = if (enabled) 1f else 0.4f)
        ThemeMode.ABYSSAL_METAL -> Color(0xFF7D4B34).copy(alpha = if (enabled) 0.95f else 0.35f)
        ThemeMode.CYBERPUNK -> accentColor.copy(alpha = if (enabled) 0.65f else 0.25f)
    }
    val textCol = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        tokens.mode == ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        else -> accentColor
    }
    val bgCol = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelCream
        ThemeMode.ABYSSAL_METAL -> Color(0xFF140E0C)
        ThemeMode.CYBERPUNK -> Color.Transparent
    }
    val shadowMod = if (tokens.mode == ThemeMode.PASTEL_POP && enabled) {
        Modifier
            .padding(end = 2.dp, bottom = 2.dp)
            .hardOffsetShadow(shape = shape, offset = 2.dp, color = tokens.hardShadowColor)
    } else {
        Modifier
    }

    Surface(
        onClick = {
            ThemeSoundEngine.play(SoundCue.UI_TAP)
            onClick()
        },
        enabled = enabled,
        shape = shape,
        color = bgCol,
        contentColor = textCol,
        border = BorderStroke(tokens.buttonBorderWidth, borderCol),
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .then(shadowMod)
    ) {
        CompositionLocalProvider(LocalContentColor provides textCol) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(contentPadding),
                    content = content
                )
            }
        }
    }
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
    val borderColor = when {
        tokens.useAccentForCardBorder -> accentColor.copy(alpha = 0.45f)
        isAbyssal -> Color(0xFF754A36)
        else -> tokens.defaultCardBorderColor
    }
    val shadowMod = if (tokens.hardShadowOffset > 0.dp) {
        Modifier
            .padding(end = tokens.hardShadowOffset, bottom = tokens.hardShadowOffset)
            .hardOffsetShadow(shape = shape, offset = tokens.hardShadowOffset, color = tokens.hardShadowColor)
    } else {
        Modifier
    }
    val cardModifier = modifier
        .then(shadowMod)
        .let {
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
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(tokens.cardBorderWidth, borderColor),
        modifier = cardModifier
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Charred volcanic iron base + molten cracks + bolted rivets + occult sigils behind card content
            if (isAbyssal) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF261D19), containerColor, Color(0xFF100B0A))
                        )
                    )
                    drawAbyssalCharredPlateDetails(accentColor = accentColor, intenseLavaBorder = false)
                }
            }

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
                        // Molten lava-cracked hellfire top seam ridge
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        ) {
                            val w = size.width
                            val h = size.height
                            val jagged = Path().apply {
                                moveTo(0f, h * 0.55f)
                                val teeth = 16
                                val step = w / teeth
                                for (i in 0 until teeth) {
                                    val xMid = i * step + step * 0.5f
                                    val xNext = (i + 1) * step
                                    val peakY = if (i % 2 == 0) 0.5f else h * 0.85f
                                    lineTo(xMid, peakY)
                                    lineTo(xNext, h * 0.5f)
                                }
                            }
                            drawPath(
                                path = jagged,
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFF47271A),
                                        CyberColors.BloodGlow,
                                        CyberColors.MoltenOrange,
                                        CyberColors.LavaCore,
                                        CyberColors.MoltenOrange,
                                        CyberColors.BloodGlow,
                                        Color(0xFF47271A)
                                    )
                                ),
                                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Square)
                            )
                        }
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
                        .padding(14.dp),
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
    val topBarBg = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelCream
        ThemeMode.ABYSSAL_METAL -> Color(0xFF16100E)
        ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val topBarBorder = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        ThemeMode.ABYSSAL_METAL -> CyberColors.MoltenOrange
        ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().background(topBarBg)) {
            if (isAbyssal) {
                // Scorched iron banner gradient + corner rivets + molten edge glow
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF231814), Color(0xFF140D0B))
                        )
                    )
                    // Subtle lava glow behind logo
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(CyberColors.MoltenOrange.copy(alpha = 0.34f), Color.Transparent),
                            center = Offset(72.dp.toPx(), size.height * 0.5f),
                            radius = 48.dp.toPx()
                        ),
                        radius = 48.dp.toPx(),
                        center = Offset(72.dp.toPx(), size.height * 0.5f)
                    )
                    // Top-bar molten vein accents
                    drawLine(CyberColors.BloodGlow.copy(alpha = 0.65f), Offset(size.width * 0.72f, 0f), Offset(size.width * 0.77f, size.height * 0.45f), 2.dp.toPx())
                    drawLine(CyberColors.LavaCore.copy(alpha = 0.75f), Offset(size.width * 0.77f, size.height * 0.45f), Offset(size.width * 0.80f, size.height), 1.2.dp.toPx())
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    val shape = if (tokens.mode == ThemeMode.PASTEL_POP) tokens.chipShape else tokens.buttonShape
                    val menuBg = when (tokens.mode) {
                        ThemeMode.PASTEL_POP -> CyberColors.PastelButter
                        ThemeMode.ABYSSAL_METAL -> Color(0xFF241713)
                        ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val menuBorder = when (tokens.mode) {
                        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
                        ThemeMode.ABYSSAL_METAL -> CyberColors.MoltenOrange
                        ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    }
                    val menuTint = when (tokens.mode) {
                        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
                        ThemeMode.ABYSSAL_METAL -> CyberColors.LavaCore
                        ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .then(
                                if (tokens.mode == ThemeMode.PASTEL_POP) {
                                    Modifier
                                        .padding(end = 2.dp, bottom = 2.dp)
                                        .hardOffsetShadow(shape, 2.dp, CyberColors.PastelPlum)
                                } else {
                                    Modifier
                                }
                            )
                            .size(36.dp)
                            .clip(shape)
                            .background(menuBg)
                            .border(tokens.buttonBorderWidth, menuBorder, shape)
                            .clickable {
                                ThemeSoundEngine.play(SoundCue.UI_TAP)
                                onOpenMenu()
                            }
                    ) {
                        if (hasActiveWorkout && currentTab != SidebarTab.TEMPLATES) {
                            BadgedBox(badge = { Badge(containerColor = MaterialTheme.colorScheme.secondary) }) {
                                Icon(Icons.Rounded.Menu, "Open menu", tint = menuTint, modifier = Modifier.size(20.dp))
                            }
                        } else {
                            Icon(Icons.Rounded.Menu, "Open menu", tint = menuTint, modifier = Modifier.size(20.dp))
                        }
                    }

                    Spacer(Modifier.width(10.dp))

                    Image(
                        painter = painterResource(id = tokens.logoResId),
                        contentDescription = "RPE 11",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(tokens.chipShape)
                            .border(
                                width = if (tokens.mode == ThemeMode.CYBERPUNK) 1.dp else 1.5.dp,
                                color = when (tokens.mode) {
                                    ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
                                    ThemeMode.ABYSSAL_METAL -> CyberColors.MoltenOrange
                                    ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                },
                                shape = tokens.chipShape
                            )
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        text = if (isAbyssal) "ᛟ RPE 11" else "RPE 11",
                        fontFamily = tokens.headerFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        letterSpacing = if (tokens.mode == ThemeMode.PASTEL_POP) 0.4.sp else 1.6.sp,
                        color = when (tokens.mode) {
                            ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
                            ThemeMode.ABYSSAL_METAL -> Color(0xFFFFD89B)
                            ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary
                        }
                    )
                    Text(
                        text = "${tokens.brandSeparator}${currentTab.label.uppercase()}",
                        fontFamily = tokens.headerFontFamily,
                        fontWeight = if (tokens.mode == ThemeMode.PASTEL_POP) FontWeight.Bold else FontWeight.Medium,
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
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(Color(0xFF090606))
            ) {
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(0f, h * 0.5f)
                    val segs = 26
                    val step = w / segs
                    for (i in 0 until segs) {
                        val xMid = i * step + step * 0.5f
                        val xNext = (i + 1) * step
                        lineTo(xMid, if (i % 2 == 0) 0f else h)
                        lineTo(xNext, h * 0.5f)
                    }
                }
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFF5C3828), CyberColors.BloodGlow, CyberColors.MoltenOrange, CyberColors.LavaCore, CyberColors.BloodGlow, Color(0xFF5C3828))
                    ),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        } else {
            HorizontalDivider(
                thickness = if (tokens.mode == ThemeMode.PASTEL_POP) 2.dp else 1.dp,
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
        ThemeMode.ABYSSAL_METAL -> Color(0xFF120C0A)
        ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val drawerBorder = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        ThemeMode.ABYSSAL_METAL -> Color(0xFF754A36)
        ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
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
                    Image(
                        painter = painterResource(id = tokens.logoResId),
                        contentDescription = "RPE 11 Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(tokens.chipShape)
                            .border(
                                tokens.buttonBorderWidth,
                                if (isAbyssal) CyberColors.MoltenOrange else drawerBorder,
                                tokens.chipShape
                            )
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "RPE 11",
                            fontFamily = tokens.headerFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            letterSpacing = if (tokens.mode == ThemeMode.PASTEL_POP) 0.5.sp else 2.0.sp,
                            color = when (tokens.mode) {
                                ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
                                ThemeMode.ABYSSAL_METAL -> Color(0xFFFFD89B)
                                ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary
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
                        .clip(tokens.buttonShape)
                        .background(if (tokens.mode == ThemeMode.PASTEL_POP) CyberColors.PastelPinkBg else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .then(
                            when (tokens.mode) {
                                ThemeMode.PASTEL_POP -> Modifier.border(1.5.dp, CyberColors.PastelPlum, tokens.buttonShape)
                                ThemeMode.ABYSSAL_METAL -> Modifier.border(1.5.dp, CyberColors.MoltenOrange, tokens.buttonShape)
                                ThemeMode.CYBERPUNK -> Modifier
                            }
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close sidebar",
                        tint = if (tokens.mode == ThemeMode.PASTEL_POP) CyberColors.PastelPlum else MaterialTheme.colorScheme.primary
                    )
                }
            }

            HorizontalDivider(
                thickness = if (tokens.mode == ThemeMode.PASTEL_POP) 1.5.dp else 1.dp,
                color = if (isAbyssal) CyberColors.MoltenOrange.copy(alpha = 0.5f) else drawerBorder.copy(alpha = if (tokens.mode == ThemeMode.PASTEL_POP) 1f else 0.55f),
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
            tokens.mode == ThemeMode.ABYSSAL_METAL -> Color(0xFF3A1307)
            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        },
        label = "drawerBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            selected && tokens.mode == ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
            selected && tokens.mode == ThemeMode.ABYSSAL_METAL -> Color(0xFFFFD89B)
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "drawerContent"
    )
    val shape = tokens.navItemShape
    val selectedBorderColor = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        ThemeMode.ABYSSAL_METAL -> CyberColors.MoltenOrange
        ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .then(
                if (selected && tokens.mode == ThemeMode.PASTEL_POP) {
                    Modifier
                        .padding(end = 2.dp, bottom = 2.dp)
                        .hardOffsetShadow(shape, 2.dp, CyberColors.PastelPlum)
                } else {
                    Modifier
                }
            )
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
                            Modifier.border(1.dp, CyberColors.PastelPlum, tokens.chipShape)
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
