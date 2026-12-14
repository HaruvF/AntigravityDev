package com.antigravity.ironlog.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.antigravity.ironlog.data.model.ThemeMode

object CyberColors {
    val NeonCyan = Color(0xFF00F0FF)
    val NeonMagenta = Color(0xFFFF2A85)
    val CyberVolt = Color(0xFFFCEE0A)
    val AcidMint = Color(0xFF00FF9D)
    val CrimsonRed = Color(0xFFD90429)
    val BloodGlow = Color(0xFFFF1E27)
    val PastelPinkBg = Color(0xFFFFD6EB)
    val PastelCream = Color(0xFFFFF9F2)
    val PastelLavender = Color(0xFFB8A4F7)
    val PastelButter = Color(0xFFFFF0A6)
    val PastelPlum = Color(0xFF4A1936)
    val BronzeTrophy = Color(0xFFCD7F32)
    val SilverTrophy = Color(0xFFD0D8E4)
    val GoldTrophy = Color(0xFFFFD700)
    val PlatinumTrophy = Color(0xFF8BE9FD)
}

/**
 * Centralized theme design tokens (Compose equivalent of root CSS custom properties
 * scoped to data-theme="cyberpunk" | "pastel-pop" | "abyssal-metal").
 */
@Immutable
data class RpeThemeTokens(
    val mode: ThemeMode,
    val isLight: Boolean,
    val cardShape: Shape,
    val buttonShape: Shape,
    val chipShape: Shape,
    val navItemShape: Shape,
    val cardBorderWidth: Dp,
    val buttonBorderWidth: Dp,
    val hardShadowOffset: Dp,
    val hardShadowColor: Color,
    val defaultCardBorderColor: Color,
    val useAccentForCardBorder: Boolean,
    val showRetroWindowDots: Boolean,
    val showForgedMetalRidge: Boolean,
    val useStarHeartAccents: Boolean,
    val headerFontFamily: FontFamily,
    val numberFontFamily: FontFamily,
    val brandSeparator: String,
    val brandSubtitle: String,
    val positiveAccent: Color,
    val confettiColors: List<Color>
)

private val CyberpunkTokens = RpeThemeTokens(
    mode = ThemeMode.CYBERPUNK,
    isLight = false,
    cardShape = CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp, topStart = 4.dp, bottomEnd = 4.dp),
    buttonShape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp, topStart = 2.dp, bottomEnd = 2.dp),
    chipShape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp, topStart = 2.dp, bottomEnd = 2.dp),
    navItemShape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp, topStart = 3.dp, bottomEnd = 3.dp),
    cardBorderWidth = 1.dp,
    buttonBorderWidth = 1.dp,
    hardShadowOffset = 0.dp,
    hardShadowColor = Color.Transparent,
    defaultCardBorderColor = Color(0xFF00F0FF).copy(alpha = 0.45f),
    useAccentForCardBorder = true,
    showRetroWindowDots = false,
    showForgedMetalRidge = false,
    useStarHeartAccents = false,
    headerFontFamily = FontFamily.Monospace,
    numberFontFamily = FontFamily.Monospace,
    brandSeparator = " // ",
    brandSubtitle = "NO LIMITS // CYBER OS",
    positiveAccent = Color(0xFF00FF9D),
    confettiColors = listOf(Color(0xFF00F0FF), Color(0xFFFF2A85), Color(0xFFFCEE0A), Color(0xFF00FF9D))
)

private val PastelPopTokens = RpeThemeTokens(
    mode = ThemeMode.PASTEL_POP,
    isLight = true,
    cardShape = RoundedCornerShape(18.dp),
    buttonShape = RoundedCornerShape(50),
    chipShape = RoundedCornerShape(12.dp),
    navItemShape = RoundedCornerShape(50),
    cardBorderWidth = 2.dp,
    buttonBorderWidth = 2.dp,
    hardShadowOffset = 4.dp,
    hardShadowColor = Color(0xFF4A1936),
    defaultCardBorderColor = Color(0xFF4A1936),
    useAccentForCardBorder = false,
    showRetroWindowDots = true,
    showForgedMetalRidge = false,
    useStarHeartAccents = true,
    headerFontFamily = FontFamily.SansSerif,
    numberFontFamily = FontFamily.SansSerif,
    brandSeparator = " ✦ ",
    brandSubtitle = "PASTEL POP ✦ TRAINING",
    positiveAccent = Color(0xFF2E8B57),
    confettiColors = listOf(Color(0xFFFF99C8), Color(0xFFB8A4F7), Color(0xFFFFF0A6), Color(0xFFFFF9F2))
)

private val AbyssalMetalTokens = RpeThemeTokens(
    mode = ThemeMode.ABYSSAL_METAL,
    isLight = false,
    cardShape = CutCornerShape(topStart = 12.dp, topEnd = 3.dp, bottomEnd = 12.dp, bottomStart = 3.dp),
    buttonShape = CutCornerShape(topStart = 9.dp, topEnd = 2.dp, bottomEnd = 9.dp, bottomStart = 2.dp),
    chipShape = CutCornerShape(4.dp),
    navItemShape = CutCornerShape(topStart = 8.dp, topEnd = 2.dp, bottomEnd = 8.dp, bottomStart = 2.dp),
    cardBorderWidth = 1.5.dp,
    buttonBorderWidth = 1.5.dp,
    hardShadowOffset = 2.dp,
    hardShadowColor = Color(0xFF020203),
    defaultCardBorderColor = Color(0xFF3A3A44),
    useAccentForCardBorder = false,
    showRetroWindowDots = false,
    showForgedMetalRidge = true,
    useStarHeartAccents = false,
    headerFontFamily = FontFamily.Serif,
    numberFontFamily = FontFamily.SansSerif,
    brandSeparator = " † ",
    brandSubtitle = "FORGED IN IRON // RPE 11",
    positiveAccent = Color(0xFFFF4D4D),
    confettiColors = listOf(Color(0xFFD90429), Color(0xFFFF1E27), Color(0xFFE2E2E6), Color(0xFF4A4A55))
)

val LocalRpeThemeTokens = staticCompositionLocalOf { CyberpunkTokens }

fun tokensForTheme(mode: ThemeMode): RpeThemeTokens = when (mode) {
    ThemeMode.CYBERPUNK -> CyberpunkTokens
    ThemeMode.PASTEL_POP -> PastelPopTokens
    ThemeMode.ABYSSAL_METAL -> AbyssalMetalTokens
}

private val CyberpunkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF00F0FF),
    onPrimary = Color(0xFF001B20),
    primaryContainer = Color(0xFF082E3A),
    onPrimaryContainer = Color(0xFF9DF8FF),
    secondary = Color(0xFFFF2A85),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF3D0C24),
    onSecondaryContainer = Color(0xFFFFB8D6),
    tertiary = Color(0xFFFCEE0A),
    onTertiary = Color(0xFF1F1B00),
    tertiaryContainer = Color(0xFF3A3504),
    onTertiaryContainer = Color(0xFFFFFA9C),
    background = Color(0xFF06080F),
    onBackground = Color(0xFFEDF6FF),
    surface = Color(0xFF06080F),
    onSurface = Color(0xFFEDF6FF),
    surfaceVariant = Color(0xFF131A30),
    onSurfaceVariant = Color(0xFF96A7C4),
    surfaceContainerLow = Color(0xFF0C1120),
    surfaceContainer = Color(0xFF12192D),
    surfaceContainerHigh = Color(0xFF1B2542),
    outline = Color(0xFF2B3A5E),
    outlineVariant = Color(0xFF1C2640),
    error = Color(0xFFFF3860),
    onError = Color(0xFFFFFFFF)
)

private val PastelPopColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF7B5CE0),          // Deep legible lavender-violet for text/icons on cream
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB8A4F7), // Signature Pastel Lavender fill
    onPrimaryContainer = Color(0xFF4A1936),
    secondary = Color(0xFFD94A8C),        // Crisp rose accent
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFF0A6), // Butter Yellow fill
    onSecondaryContainer = Color(0xFF4A1936),
    tertiary = Color(0xFF9B5DE5),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE5F2),
    onTertiaryContainer = Color(0xFF4A1936),
    background = Color(0xFFFFD6EB),       // Soft pastel pink background
    onBackground = Color(0xFF4A1936),     // Deep plum/maroon text
    surface = Color(0xFFFFD6EB),
    onSurface = Color(0xFF4A1936),
    surfaceVariant = Color(0xFFFFEBF4),
    onSurfaceVariant = Color(0xFF7A4463),
    surfaceContainerLow = Color(0xFFFFF2F8),
    surfaceContainer = Color(0xFFFFF9F2), // Crisp cream/off-white card interiors
    surfaceContainerHigh = Color(0xFFFFF0A6).copy(alpha = 0.45f), // Soft butter highlight
    outline = Color(0xFF4A1936),          // Solid deep plum borders
    outlineVariant = Color(0xFFE5B3CE),
    error = Color(0xFFC81D4E),
    onError = Color(0xFFFFFFFF)
)

private val AbyssalMetalColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFFF1E27),          // Aggressive crimson / blood-red
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF4A060E),
    onPrimaryContainer = Color(0xFFFFC5C8),
    secondary = Color(0xFFD90429),        // Deep blood crimson
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF2D1216),
    onSecondaryContainer = Color(0xFFF4B6BE),
    tertiary = Color(0xFFC4C6D0),         // Forged ash silver
    onTertiary = Color(0xFF141418),
    tertiaryContainer = Color(0xFF2A2A32),
    onTertiaryContainer = Color(0xFFE2E2E6),
    background = Color(0xFF08080A),       // Pitch-black
    onBackground = Color(0xFFE2E2E6),     // Bone-white
    surface = Color(0xFF08080A),
    onSurface = Color(0xFFE2E2E6),
    surfaceVariant = Color(0xFF141418),   // Charcoal
    onSurfaceVariant = Color(0xFF9C9CA8), // Ash-gray
    surfaceContainerLow = Color(0xFF141418),
    surfaceContainer = Color(0xFF1E1E24), // Distressed gunmetal/iron card surface
    surfaceContainerHigh = Color(0xFF282830),
    outline = Color(0xFF3A3A44),          // Dark metallic borders
    outlineVariant = Color(0xFF2A2A32),
    error = Color(0xFFFF2A3B),
    onError = Color(0xFFFFFFFF)
)

private val CyberpunkTypography = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp, lineHeight = 29.sp, letterSpacing = 0.8.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 25.sp, letterSpacing = 0.6.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = 0.4.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.6.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.6.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.5.sp)
)

private val PastelPopTypography = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = 0.1.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = 0.1.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.3.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.2.sp)
)

private val AbyssalMetalTypography = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = 1.4.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = 1.2.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = 0.9.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.3.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 1.1.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.7.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.6.sp)
)

private fun shapesForTokens(tokens: RpeThemeTokens): Shapes = when (tokens.mode) {
    ThemeMode.CYBERPUNK -> Shapes(
        extraSmall = CutCornerShape(topEnd = 4.dp, bottomStart = 4.dp, topStart = 1.dp, bottomEnd = 1.dp),
        small = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp, topStart = 2.dp, bottomEnd = 2.dp),
        medium = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp, topStart = 3.dp, bottomEnd = 3.dp),
        large = CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp, topStart = 4.dp, bottomEnd = 4.dp),
        extraLarge = CutCornerShape(topEnd = 18.dp, bottomStart = 18.dp, topStart = 4.dp, bottomEnd = 4.dp)
    )
    ThemeMode.PASTEL_POP -> Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(22.dp),
        extraLarge = RoundedCornerShape(28.dp)
    )
    ThemeMode.ABYSSAL_METAL -> Shapes(
        extraSmall = CutCornerShape(3.dp),
        small = CutCornerShape(topStart = 7.dp, topEnd = 2.dp, bottomEnd = 7.dp, bottomStart = 2.dp),
        medium = CutCornerShape(topStart = 10.dp, topEnd = 3.dp, bottomEnd = 10.dp, bottomStart = 3.dp),
        large = CutCornerShape(topStart = 12.dp, topEnd = 3.dp, bottomEnd = 12.dp, bottomStart = 3.dp),
        extraLarge = CutCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 4.dp)
    )
}

@Composable
fun IronLogTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val tokens = tokensForTheme(themeMode)
    val colorScheme = when (themeMode) {
        ThemeMode.CYBERPUNK -> CyberpunkColorScheme
        ThemeMode.PASTEL_POP -> PastelPopColorScheme
        ThemeMode.ABYSSAL_METAL -> AbyssalMetalColorScheme
    }
    val typography = when (themeMode) {
        ThemeMode.CYBERPUNK -> CyberpunkTypography
        ThemeMode.PASTEL_POP -> PastelPopTypography
        ThemeMode.ABYSSAL_METAL -> AbyssalMetalTypography
    }
    val shapes = shapesForTokens(tokens)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = tokens.isLight
                    isAppearanceLightNavigationBars = tokens.isLight
                }
            }
        }
    }

    CompositionLocalProvider(LocalRpeThemeTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
