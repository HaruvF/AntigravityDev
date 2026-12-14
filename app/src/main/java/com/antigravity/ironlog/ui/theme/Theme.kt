package com.antigravity.ironlog.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.ironlog.data.model.ThemeMode

object CyberColors {
    val NeonCyan = Color(0xFF00F0FF)
    val NeonMagenta = Color(0xFFFF2A85)
    val CyberVolt = Color(0xFFFCEE0A)
    val AcidMint = Color(0xFF00FF9D)
    val CrimsonRed = Color(0xFFFF1E3C)
    val BronzeTrophy = Color(0xFFCD7F32)
    val SilverTrophy = Color(0xFFD0D8E4)
    val GoldTrophy = Color(0xFFFFD700)
    val PlatinumTrophy = Color(0xFF8BE9FD)
}

private fun cyberDarkPalette(
    primary: Color,
    onPrimary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondary: Color,
    tertiary: Color,
    bg: Color = Color(0xFF07080D),
    surfaceLow: Color = Color(0xFF0D1018),
    surfaceMed: Color = Color(0xFF141824),
    surfaceHigh: Color = Color(0xFF1C2233)
): ColorScheme = darkColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    onSecondary = Color(0xFF14070D),
    secondaryContainer = secondary.copy(alpha = 0.22f),
    onSecondaryContainer = secondary.copy(alpha = 0.95f),
    tertiary = tertiary,
    onTertiary = Color(0xFF1F1B00),
    tertiaryContainer = tertiary.copy(alpha = 0.22f),
    onTertiaryContainer = tertiary.copy(alpha = 0.95f),
    background = bg,
    onBackground = Color(0xFFEDF2F7),
    surface = bg,
    onSurface = Color(0xFFEDF2F7),
    surfaceVariant = surfaceMed,
    onSurfaceVariant = Color(0xFF96A5BC),
    surfaceContainerLow = surfaceLow,
    surfaceContainer = surfaceMed,
    surfaceContainerHigh = surfaceHigh,
    outline = Color(0xFF2D384F),
    outlineVariant = Color(0xFF1D2638),
    error = Color(0xFFFF4D6D),
    onError = Color(0xFF2C000B)
)

private val BloodRedScheme = cyberDarkPalette(
    primary = Color(0xFFFF1E3C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF420A14),
    onPrimaryContainer = Color(0xFFFFB8C2),
    secondary = Color(0xFFFF6B00),
    tertiary = Color(0xFFFCEE0A),
    bg = Color(0xFF070709),
    surfaceLow = Color(0xFF0F0D10),
    surfaceMed = Color(0xFF171319),
    surfaceHigh = Color(0xFF231C26)
)

private val CyberCyanScheme = cyberDarkPalette(
    primary = Color(0xFF00F0FF),
    onPrimary = Color(0xFF001B20),
    primaryContainer = Color(0xFF082E3A),
    onPrimaryContainer = Color(0xFF9DF8FF),
    secondary = Color(0xFFFF2A85),
    tertiary = Color(0xFFFCEE0A),
    bg = Color(0xFF06080F),
    surfaceLow = Color(0xFF0C1120),
    surfaceMed = Color(0xFF131A30),
    surfaceHigh = Color(0xFF1B2542)
)

private val ToxicGreenScheme = cyberDarkPalette(
    primary = Color(0xFF00FF66),
    onPrimary = Color(0xFF00240E),
    primaryContainer = Color(0xFF08351B),
    onPrimaryContainer = Color(0xFFA7FFCA),
    secondary = Color(0xFFB4FF00),
    tertiary = Color(0xFF00E5FF),
    bg = Color(0xFF050A07),
    surfaceLow = Color(0xFF0A140E),
    surfaceMed = Color(0xFF102017),
    surfaceHigh = Color(0xFF182E21)
)

private val NeonPurpleScheme = cyberDarkPalette(
    primary = Color(0xFFA855F7),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF2E124A),
    onPrimaryContainer = Color(0xFFE9D5FF),
    secondary = Color(0xFFEC4899),
    tertiary = Color(0xFF38BDF8),
    bg = Color(0xFF090612),
    surfaceLow = Color(0xFF110C20),
    surfaceMed = Color(0xFF1A1330),
    surfaceHigh = Color(0xFF251B44)
)

private val SolarGoldScheme = cyberDarkPalette(
    primary = Color(0xFFFFB800),
    onPrimary = Color(0xFF261A00),
    primaryContainer = Color(0xFF3F2D00),
    onPrimaryContainer = Color(0xFFFFE699),
    secondary = Color(0xFFFF5722),
    tertiary = Color(0xFF00E5FF),
    bg = Color(0xFF0B0905),
    surfaceLow = Color(0xFF14110B),
    surfaceMed = Color(0xFF1E1910),
    surfaceHigh = Color(0xFF2B2418)
)

private val HellfireDemonScheme = darkColorScheme(
    primary = Color(0xFFFF1726),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF4A040A),
    onPrimaryContainer = Color(0xFFFFC2C7),
    secondary = Color(0xFFFF6A00),
    onSecondary = Color(0xFF1A0700),
    secondaryContainer = Color(0xFF3E1800),
    onSecondaryContainer = Color(0xFFFFCFA8),
    tertiary = Color(0xFFEBD2B0),
    onTertiary = Color(0xFF1F160D),
    tertiaryContainer = Color(0xFF34251A),
    onTertiaryContainer = Color(0xFFF6E7D1),
    background = Color(0xFF040203),
    onBackground = Color(0xFFF6EAEA),
    surface = Color(0xFF040203),
    onSurface = Color(0xFFF6EAEA),
    surfaceVariant = Color(0xFF16080B),
    onSurfaceVariant = Color(0xFFB7999E),
    surfaceContainerLow = Color(0xFF0B0406),
    surfaceContainer = Color(0xFF13070A),
    surfaceContainerHigh = Color(0xFF210C11),
    outline = Color(0xFF5A1822),
    outlineVariant = Color(0xFF320E14),
    error = Color(0xFFFF3D57),
    onError = Color(0xFF2B0007)
)

private val SoftBlushScheme = lightColorScheme(
    primary = Color(0xFFDB2777),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFCE7F3),
    onPrimaryContainer = Color(0xFF500724),
    secondary = Color(0xFFA855F7),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF3E8FF),
    onSecondaryContainer = Color(0xFF3B0764),
    tertiary = Color(0xFFE8798E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE4EC),
    onTertiaryContainer = Color(0xFF4C0F21),
    background = Color(0xFFFFF7FA),
    onBackground = Color(0xFF2D1924),
    surface = Color(0xFFFFF7FA),
    onSurface = Color(0xFF2D1924),
    surfaceVariant = Color(0xFFFCEEF4),
    onSurfaceVariant = Color(0xFF7B576A),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFCEBF2),
    outline = Color(0xFFF2BFD4),
    outlineVariant = Color(0xFFF7D7E5),
    error = Color(0xFFE11D48),
    onError = Color(0xFFFFFFFF)
)

private val CyberLightScheme = lightColorScheme(
    primary = Color(0xFFC8102E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD9DF),
    onPrimaryContainer = Color(0xFF3D000B),
    secondary = Color(0xFF007A8C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFF8FF),
    onSecondaryContainer = Color(0xFF002026),
    tertiary = Color(0xFFB58900),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFF2B2),
    onTertiaryContainer = Color(0xFF261C00),
    background = Color(0xFFF3F5F9),
    onBackground = Color(0xFF0B1120),
    surface = Color(0xFFF3F5F9),
    onSurface = Color(0xFF0B1120),
    surfaceVariant = Color(0xFFE2E8F2),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEAF0F8),
    outline = Color(0xFFBBC7D9),
    outlineVariant = Color(0xFFD6E0EE),
    error = Color(0xFFD91E48),
    onError = Color(0xFFFFFFFF)
)

private val CyberTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.6.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.4.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.3.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.5.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.6.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp
    )
)

private val CyberShapes = androidx.compose.material3.Shapes(
    extraSmall = androidx.compose.foundation.shape.CutCornerShape(topEnd = 4.dp, bottomStart = 4.dp, topStart = 1.dp, bottomEnd = 1.dp),
    small = androidx.compose.foundation.shape.CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp, topStart = 2.dp, bottomEnd = 2.dp),
    medium = androidx.compose.foundation.shape.CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp, topStart = 3.dp, bottomEnd = 3.dp),
    large = androidx.compose.foundation.shape.CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp, topStart = 4.dp, bottomEnd = 4.dp),
    extraLarge = androidx.compose.foundation.shape.CutCornerShape(topEnd = 18.dp, bottomStart = 18.dp, topStart = 4.dp, bottomEnd = 4.dp)
)

@Composable
fun IronLogTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        ThemeMode.BLOOD_RED -> BloodRedScheme
        ThemeMode.HELLFIRE_DEMON -> HellfireDemonScheme
        ThemeMode.SOFT_BLUSH -> SoftBlushScheme
        ThemeMode.CYBER_CYAN -> CyberCyanScheme
        ThemeMode.TOXIC_GREEN -> ToxicGreenScheme
        ThemeMode.NEON_PURPLE -> NeonPurpleScheme
        ThemeMode.SOLAR_GOLD -> SolarGoldScheme
        ThemeMode.LIGHT -> CyberLightScheme
        ThemeMode.SYSTEM -> if (isSystemInDarkTheme()) BloodRedScheme else CyberLightScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CyberTypography,
        shapes = CyberShapes,
        content = content
    )
}
