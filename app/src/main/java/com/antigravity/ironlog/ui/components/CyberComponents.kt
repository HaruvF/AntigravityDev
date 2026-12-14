package com.antigravity.ironlog.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.ironlog.R
import com.antigravity.ironlog.data.model.ThemeMode
import com.antigravity.ironlog.ui.theme.CyberColors
import com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens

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
 * sleek rounded Pastel Pop windows/pills, and forged Abyssal Metal chamfers app-wide.
 */
val CyberCardShape: Shape
    @Composable get() = LocalRpeThemeTokens.current.cardShape

val CyberButtonShape: Shape
    @Composable get() = LocalRpeThemeTokens.current.buttonShape

val CyberChipShape: Shape
    @Composable get() = LocalRpeThemeTokens.current.chipShape

/**
 * Draws a crisp, zero-blur hard-offset drop shadow (used by Pastel Pop retro windows & buttons,
 * and subtle forged depth on Abyssal Metal).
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
    val effectiveContainer = if (tokens.mode == ThemeMode.PASTEL_POP && containerColor == MaterialTheme.colorScheme.primary) {
        CyberColors.PastelLavender
    } else {
        containerColor
    }
    val effectiveContent = if (tokens.mode == ThemeMode.PASTEL_POP && containerColor == MaterialTheme.colorScheme.primary) {
        CyberColors.PastelPlum
    } else {
        contentColor
    }
    val borderColor = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum.copy(alpha = if (enabled) 1f else 0.4f)
        ThemeMode.ABYSSAL_METAL -> Color(0xFFFF1E27).copy(alpha = if (enabled) 0.85f else 0.3f)
        ThemeMode.CYBERPUNK -> containerColor.copy(alpha = if (enabled) 0.9f else 0.3f)
    }

    val shadowMod = if (tokens.hardShadowOffset > 0.dp && enabled) {
        val btnShadow = (tokens.hardShadowOffset - 1.dp).coerceAtLeast(2.dp)
        Modifier
            .padding(end = btnShadow, bottom = btnShadow)
            .hardOffsetShadow(shape = shape, offset = btnShadow, color = tokens.hardShadowColor)
    } else {
        Modifier
    }

    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = effectiveContainer,
            contentColor = effectiveContent
        ),
        border = BorderStroke(tokens.buttonBorderWidth, borderColor),
        contentPadding = contentPadding,
        modifier = modifier.then(shadowMod),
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
    content: @Composable RowScope.() -> Unit
) {
    val tokens = LocalRpeThemeTokens.current
    val shape = tokens.buttonShape
    val container = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelButter
        ThemeMode.ABYSSAL_METAL -> MaterialTheme.colorScheme.surfaceContainerHigh
        ThemeMode.CYBERPUNK -> accentColor.copy(alpha = 0.16f)
    }
    val contentCol = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        ThemeMode.ABYSSAL_METAL -> if (accentColor == MaterialTheme.colorScheme.primary) Color(0xFFE2E2E6) else accentColor
        ThemeMode.CYBERPUNK -> accentColor
    }
    val borderCol = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum.copy(alpha = if (enabled) 1f else 0.4f)
        ThemeMode.ABYSSAL_METAL -> accentColor.copy(alpha = if (enabled) 0.65f else 0.25f)
        ThemeMode.CYBERPUNK -> accentColor.copy(alpha = if (enabled) 0.5f else 0.2f)
    }
    val shadowMod = if (tokens.mode == ThemeMode.PASTEL_POP && enabled) {
        Modifier
            .padding(end = 2.dp, bottom = 2.dp)
            .hardOffsetShadow(shape = shape, offset = 2.dp, color = tokens.hardShadowColor)
    } else {
        Modifier
    }

    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = container,
            contentColor = contentCol
        ),
        border = BorderStroke(tokens.buttonBorderWidth, borderCol),
        contentPadding = contentPadding,
        modifier = modifier.then(shadowMod),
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
    val shape = tokens.buttonShape
    val borderCol = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum.copy(alpha = if (enabled) 1f else 0.4f)
        ThemeMode.ABYSSAL_METAL -> Color(0xFF4A4A56).copy(alpha = if (enabled) 0.9f else 0.35f)
        ThemeMode.CYBERPUNK -> accentColor.copy(alpha = if (enabled) 0.65f else 0.25f)
    }
    val textCol = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        else -> accentColor
    }
    val bgCol = if (tokens.mode == ThemeMode.PASTEL_POP) CyberColors.PastelCream else Color.Transparent

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = bgCol,
            contentColor = textCol
        ),
        border = BorderStroke(tokens.buttonBorderWidth, borderCol),
        contentPadding = contentPadding,
        modifier = modifier,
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
    val borderColor = if (tokens.useAccentForCardBorder) {
        accentColor.copy(alpha = 0.45f)
    } else {
        tokens.defaultCardBorderColor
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
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(tokens.cardBorderWidth, borderColor),
        modifier = cardModifier
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            when {
                tokens.showRetroWindowDots -> {
                    // Pastel Pop retro window top header bar with cute dots
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CyberColors.PastelButter.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFF99C8)).border(1.dp, CyberColors.PastelPlum, CircleShape))
                        Box(Modifier.size(8.dp).clip(CircleShape).background(CyberColors.PastelLavender).border(1.dp, CyberColors.PastelPlum, CircleShape))
                        Box(Modifier.size(8.dp).clip(CircleShape).background(CyberColors.PastelButter).border(1.dp, CyberColors.PastelPlum, CircleShape))
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "✦",
                            fontSize = 10.sp,
                            color = CyberColors.PastelPlum
                        )
                    }
                    HorizontalDivider(thickness = 1.5.dp, color = CyberColors.PastelPlum)
                }

                tokens.showForgedMetalRidge -> {
                    // Abyssal Metal forged crimson-on-gunmetal ridge
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFF3A3A44),
                                        accentColor.copy(alpha = 0.92f),
                                        Color(0xFF3A3A44)
                                    )
                                )
                            )
                    )
                }

                else -> {
                    // Cyberpunk neon top accent stripe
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
    val topBarBg = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelCream
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val topBarBorder = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        ThemeMode.ABYSSAL_METAL -> Color(0xFF3A3A44)
        ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .background(topBarBg)
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                val shape = tokens.buttonShape
                val menuBg = when (tokens.mode) {
                    ThemeMode.PASTEL_POP -> CyberColors.PastelButter
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                }
                val menuBorder = when (tokens.mode) {
                    ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
                    ThemeMode.ABYSSAL_METAL -> Color(0xFF4A4A56)
                    ThemeMode.CYBERPUNK -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                }
                val menuTint = when (tokens.mode) {
                    ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
                    else -> MaterialTheme.colorScheme.primary
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(shape)
                        .background(menuBg)
                        .border(tokens.buttonBorderWidth, menuBorder, shape)
                        .clickable(onClick = onOpenMenu)
                ) {
                    if (hasActiveWorkout && currentTab != SidebarTab.TEMPLATES) {
                        BadgedBox(badge = { Badge(containerColor = MaterialTheme.colorScheme.secondary) }) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "Open menu",
                                tint = menuTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "Open menu",
                            tint = menuTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                Image(
                    painter = painterResource(id = R.drawable.rpe11_logo),
                    contentDescription = "RPE 11",
                    modifier = Modifier
                        .size(26.dp)
                        .clip(tokens.chipShape)
                        .then(
                            if (tokens.mode == ThemeMode.PASTEL_POP) {
                                Modifier.border(1.5.dp, CyberColors.PastelPlum, tokens.chipShape)
                            } else {
                                Modifier
                            }
                        )
                )

                Spacer(Modifier.width(8.dp))

                Text(
                    text = "RPE 11",
                    fontFamily = tokens.headerFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    letterSpacing = if (tokens.mode == ThemeMode.PASTEL_POP) 0.4.sp else 1.6.sp,
                    color = if (tokens.mode == ThemeMode.PASTEL_POP) CyberColors.PastelPlum else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${tokens.brandSeparator}${currentTab.label.uppercase()}",
                    fontFamily = tokens.headerFontFamily,
                    fontWeight = if (tokens.mode == ThemeMode.PASTEL_POP) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        HorizontalDivider(
            thickness = if (tokens.mode == ThemeMode.PASTEL_POP) 2.dp else 1.dp,
            color = topBarBorder
        )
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
    val primaryTabs = listOf(
        SidebarTab.PROFILE,
        SidebarTab.TEMPLATES,
        SidebarTab.COACH_CHAT,
        SidebarTab.HISTORY_CHARTS,
        SidebarTab.BODY_OVERVIEW,
        SidebarTab.EXERCISES,
        SidebarTab.ACHIEVEMENTS
    )
    val drawerBg = if (tokens.mode == ThemeMode.PASTEL_POP) CyberColors.PastelCream else MaterialTheme.colorScheme.surfaceContainerLow
    val drawerBorder = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        ThemeMode.ABYSSAL_METAL -> Color(0xFF3A3A44)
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
                        painter = painterResource(id = R.drawable.rpe11_logo),
                        contentDescription = "RPE 11 Logo",
                        modifier = Modifier
                            .size(40.dp)
                            .clip(tokens.chipShape)
                            .border(tokens.buttonBorderWidth, drawerBorder, tokens.chipShape)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "RPE 11",
                            fontFamily = tokens.headerFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            letterSpacing = if (tokens.mode == ThemeMode.PASTEL_POP) 0.5.sp else 2.0.sp,
                            color = if (tokens.mode == ThemeMode.PASTEL_POP) CyberColors.PastelPlum else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = tokens.brandSubtitle,
                            fontFamily = tokens.headerFontFamily,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(tokens.buttonShape)
                        .background(if (tokens.mode == ThemeMode.PASTEL_POP) CyberColors.PastelPinkBg else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .then(
                            if (tokens.mode == ThemeMode.PASTEL_POP) {
                                Modifier.border(1.5.dp, CyberColors.PastelPlum, tokens.buttonShape)
                            } else {
                                Modifier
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
                color = drawerBorder.copy(alpha = if (tokens.mode == ThemeMode.PASTEL_POP) 1f else 0.4f),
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
                    onClick = { onSelectTab(tab) }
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
                onClick = { onSelectTab(SidebarTab.SETTINGS) }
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
            tokens.mode == ThemeMode.ABYSSAL_METAL -> Color(0xFFD90429).copy(alpha = 0.22f)
            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        },
        label = "drawerBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            selected && tokens.mode == ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "drawerContent"
    )
    val shape = tokens.navItemShape
    val selectedBorderColor = when (tokens.mode) {
        ThemeMode.PASTEL_POP -> CyberColors.PastelPlum
        ThemeMode.ABYSSAL_METAL -> Color(0xFFFF1E27).copy(alpha = 0.8f)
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
                if (tokens.useStarHeartAccents) {
                    Text(
                        text = "♥",
                        fontSize = 12.sp,
                        color = CyberColors.PastelPlum
                    )
                    Spacer(Modifier.width(6.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(22.dp)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(Modifier.width(8.dp))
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
