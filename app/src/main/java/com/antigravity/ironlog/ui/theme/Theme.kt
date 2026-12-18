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
import com.antigravity.ironlog.R
import com.antigravity.ironlog.data.model.ThemeMode

object CyberColors {
    val NeonCyan = Color(0xFF00F0FF)
    val NeonMagenta = Color(0xFFFF2A85)
    val CyberVolt = Color(0xFFFCEE0A)
    val AcidMint = Color(0xFF00FF9D)
    val CrimsonRed = Color(0xFFD90429)
    val BloodGlow = Color(0xFFFF2400)
    val MagmaCrimsonHalo = Color(0x73B41400)   // rgba(180, 20, 0, 0.45)
    val MagmaOrangeGlow = Color(0x99FF5500)    // rgba(255, 85, 0, 0.60)
    val MoltenOrange = Color(0xFFFF5500)
    val LavaCore = Color(0xFFFFB703)
    val InsetRimLight = Color(0x38FF8232)      // rgba(255, 130, 50, 0.22)
    val ForgedSteel = Color(0xFF4A3128)
    val CharredObsidian = Color(0xFF0A0606)
    val ScorchedTop = Color(0xFF1C1311)
    val ScorchedBottom = Color(0xFF0E0908)
    val ScorchedRecessed = Color(0xFF110B0A)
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

// Shallow chips along each edge keep the content area and touch targets intact.
private fun forgedShape(corner: Dp) = object : Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) = with(density) {
        androidx.compose.ui.graphics.Outline.Generic(androidx.compose.ui.graphics.Path().apply {
            val c = minOf(corner.toPx(), size.minDimension / 5f)
            val d = minOf(2.dp.toPx(), c * 0.4f)
            val w = size.width
            val h = size.height
            moveTo(c, 0f)
            fun edge(length: Float, seed: Int, point: (Float, Float) -> Unit) {
                val count = (length / 17.dp.toPx()).toInt().coerceIn(2, 60)
                for (i in 1 until count) {
                    val x = c + (length - 2 * c) * i / count
                    val depth = d * ((i * 13 + seed) % 7 + 1) / 8f
                    point(x - minOf(d * 2, length / count / 3), 0f)
                    point(x, depth)
                    point(x + minOf(d, length / count / 4), 0f)
                }
                point(length - c, 0f)
            }
            edge(w, 1) { x, y -> lineTo(x, y) }
            lineTo(w - c * .25f, c * .35f)
            lineTo(w, c)
            edge(h, 2) { x, y -> lineTo(w - y, x) }
            lineTo(w - c, h)
            edge(w, 3) { x, y -> lineTo(w - x, h - y) }
            lineTo(c * .35f, h - c * .6f)
            lineTo(0f, h - c)
            edge(h, 4) { x, y -> lineTo(y, h - x) }
            close()
        })
    }
}

val JaggedMetalCardShape: Shape = forgedShape(8.dp)
val JaggedMetalButtonShape: Shape = forgedShape(5.dp)
val JaggedMetalChipShape: Shape = forgedShape(3.dp)

fun logoResForTheme(mode: ThemeMode): Int = when (mode) {
    ThemeMode.CYBERPUNK -> R.drawable.rpe11_logo_cyberpunk
    ThemeMode.PASTEL_POP -> R.drawable.rpe11_logo_pastel
    ThemeMode.FORGE, ThemeMode.ABYSSAL_METAL -> R.drawable.rpe11_logo_metal
}

/**
 * Centralized theme design tokens (Compose equivalent of root CSS custom properties
 * scoped to data-theme="cyberpunk" | "pastel-pop" | "abyssal-metal").
 */
@Immutable
data class RpeThemeTokens(
    val mode: ThemeMode,
    val isLight: Boolean,
    val logoResId: Int,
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
    logoResId = R.drawable.rpe11_logo_cyberpunk,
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
    logoResId = R.drawable.rpe11_logo_pastel,
    cardShape = RoundedCornerShape(16.dp),
    buttonShape = RoundedCornerShape(50),
    chipShape = RoundedCornerShape(10.dp),
    navItemShape = RoundedCornerShape(50),
    cardBorderWidth = 2.dp,
    buttonBorderWidth = 2.dp,
    hardShadowOffset = 3.dp,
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
    logoResId = R.drawable.rpe11_logo_metal,
    cardShape = JaggedMetalCardShape,
    buttonShape = JaggedMetalButtonShape,
    chipShape = JaggedMetalChipShape,
    navItemShape = JaggedMetalButtonShape,
    cardBorderWidth = 1.6.dp,
    buttonBorderWidth = 1.6.dp,
    hardShadowOffset = 0.dp, // Abyssal Metal uses soft layered molten halo & deep ambient elevation instead of flat block offset
    hardShadowColor = Color.Transparent,
    defaultCardBorderColor = Color(0xFF4A2E24),
    useAccentForCardBorder = false,
    showRetroWindowDots = false,
    showForgedMetalRidge = true,
    useStarHeartAccents = false,
    headerFontFamily = FontFamily.Serif,
    numberFontFamily = FontFamily.SansSerif,
    brandSeparator = " ⛧ ",
    brandSubtitle = "ABYSSAL IRON ⛧ ENTER THE FORGE",
    positiveAccent = Color(0xFFFF7A00),
    confettiColors = listOf(Color(0xFFFF2400), Color(0xFFFF5500), Color(0xFFFFB703), Color(0xFFF5EFEA))
)

val LocalRpeThemeTokens = staticCompositionLocalOf { CyberpunkTokens }

fun tokensForTheme(mode: ThemeMode): RpeThemeTokens = when (mode) {
    ThemeMode.FORGE -> CyberpunkTokens.copy(
        mode = mode, logoResId = logoResForTheme(mode),
        cardShape = CutCornerShape(8.dp), buttonShape = CutCornerShape(5.dp),
        chipShape = CutCornerShape(3.dp), navItemShape = CutCornerShape(5.dp),
        defaultCardBorderColor = Color(0xFFA56D46), useAccentForCardBorder = false,
        brandSeparator = " ◆ ", brandSubtitle = "FORGED IN STEEL",
        positiveAccent = Color(0xFF92DBB5),
        confettiColors = listOf(Color(0xFFFFB45C), Color(0xFFFF7338), Color(0xFFC9D8E0))
    )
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

private val ForgeColorScheme = darkColorScheme(
    primary = Color(0xFFFFB45C), onPrimary = Color(0xFF241305),
    primaryContainer = Color(0xFF533016), onPrimaryContainer = Color(0xFFFFDFB8),
    secondary = Color(0xFFFF8956), onSecondary = Color(0xFF2C1004),
    secondaryContainer = Color(0xFF552712), onSecondaryContainer = Color(0xFFFFDCCC),
    tertiary = Color(0xFFB7CFDF), onTertiary = Color(0xFF101F28),
    tertiaryContainer = Color(0xFF2E424F), onTertiaryContainer = Color(0xFFD8EDFA),
    background = Color(0xFF0D1115), onBackground = Color(0xFFF2F4F5),
    surface = Color(0xFF0D1115), onSurface = Color(0xFFF2F4F5),
    surfaceVariant = Color(0xFF27313A), onSurfaceVariant = Color(0xFFB4C0CA),
    surfaceContainerLow = Color(0xFF171E24), surfaceContainer = Color(0xFF202830),
    surfaceContainerHigh = Color(0xFF303A43), outline = Color(0xFFA56D46),
    outlineVariant = Color(0xFF555E65), error = Color(0xFFFF8675)
)

private val PastelPopColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF7B5CE0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB8A4F7),
    onPrimaryContainer = Color(0xFF4A1936),
    secondary = Color(0xFFD94A8C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFF0A6),
    onSecondaryContainer = Color(0xFF4A1936),
    tertiary = Color(0xFF9B5DE5),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE5F2),
    onTertiaryContainer = Color(0xFF4A1936),
    background = Color(0xFFFFD6EB),
    onBackground = Color(0xFF4A1936),
    surface = Color(0xFFFFD6EB),
    onSurface = Color(0xFF4A1936),
    surfaceVariant = Color(0xFFFFEBF4),
    onSurfaceVariant = Color(0xFF7A4463),
    surfaceContainerLow = Color(0xFFFFF5FA),
    surfaceContainer = Color(0xFFFFF9F2),
    surfaceContainerHigh = Color(0xFFFFF6E5),
    surfaceContainerHighest = Color(0xFFFFF0D4),
    outline = Color(0xFF4A1936),
    outlineVariant = Color(0xFFE5B3CE),
    error = Color(0xFFC81D4E),
    onError = Color(0xFFFFFFFF)
)

private val AbyssalMetalColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFFF5500),          // Molten fiery magma orange
    onPrimary = Color(0xFFFFF6EC),
    primaryContainer = Color(0xFF3E1005),
    onPrimaryContainer = Color(0xFFFFD6A5),
    secondary = Color(0xFFFFB703),        // White-hot amber core
    onSecondary = Color(0xFF180802),
    secondaryContainer = Color(0xFF2A1109),
    onSecondaryContainer = Color(0xFFFFDDA8),
    tertiary = Color(0xFFB41400),         // Deep volcanic crimson
    onTertiary = Color(0xFFFFF6EC),
    tertiaryContainer = Color(0xFF2E0705),
    onTertiaryContainer = Color(0xFFFFC2C8),
    background = Color(0xFF0A0606),       // Deep charred volcanic obsidian
    onBackground = Color(0xFFF5EFEA),     // Crisp warm bone-white
    surface = Color(0xFF0A0606),
    onSurface = Color(0xFFF5EFEA),
    surfaceVariant = Color(0xFF140D0B),   // Recessed dark slag
    onSurfaceVariant = Color(0xFFB4A49C), // Warm ash-gray
    surfaceContainerLow = Color(0xFF0E0908),
    surfaceContainer = Color(0xFF160F0D), // Scorched obsidian card interior
    surfaceContainerHigh = Color(0xFF1F1613),
    outline = Color(0xFF4E3026),          // Smoldering forged iron border
    outlineVariant = Color(0xFF2C1B16),
    error = Color(0xFFFF2400),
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
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = 1.6.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = 1.3.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = 1.0.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.3.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 1.2.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.8.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.7.sp)
)

private fun shapesForTokens(tokens: RpeThemeTokens): Shapes = when (tokens.mode) {
    ThemeMode.FORGE, ThemeMode.CYBERPUNK -> Shapes(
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
        extraSmall = CutCornerShape(2.dp),
        small = CutCornerShape(3.dp),
        medium = CutCornerShape(4.dp),
        large = CutCornerShape(6.dp),
        extraLarge = CutCornerShape(8.dp)
    )
}

val cyberAccents = mapOf(
    "Cyan" to CyberColors.NeonCyan, "Pink" to Color(0xFFFF69B4),
    "Yellow" to CyberColors.CyberVolt, "Purple" to Color(0xFFC391FF), "White" to Color.White
)

private val CyberWhite = lightColorScheme(
    primary = Color(0xFF152333), onPrimary = Color.White,
    primaryContainer = Color(0xFFDFE8F2), onPrimaryContainer = Color(0xFF102234),
    secondary = Color(0xFF175880), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8ECFA), onSecondaryContainer = Color(0xFF083553),
    tertiary = Color(0xFF006758), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC9F0E7), onTertiaryContainer = Color(0xFF003E35),
    background = Color(0xFFF2F5F8), onBackground = Color(0xFF101923),
    surface = Color.White, onSurface = Color(0xFF101923),
    surfaceDim = Color(0xFFDCE2E9), surfaceBright = Color.White, surfaceTint = Color(0xFF52687B),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFAFCFF),
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFE9EFF5),
    surfaceContainerHighest = Color(0xFFDCE5EE), surfaceVariant = Color(0xFFE3EAF1),
    onSurfaceVariant = Color(0xFF435365), outline = Color(0xFF657689), outlineVariant = Color(0xFFAFBDCB),
    inversePrimary = Color(0xFFB2DFFF), inverseSurface = Color(0xFF152333), inverseOnSurface = Color.White,
    error = Color(0xFFAC182D), onError = Color.White
)

internal fun cyberScheme(name: String): ColorScheme {
    if (name == "White") return CyberWhite
    val accent = cyberAccents[name] ?: CyberColors.NeonCyan
    val base = Color(0xFF08090D)
    fun tint(amount: Float) = Color(
        base.red + (accent.red - base.red) * amount,
        base.green + (accent.green - base.green) * amount,
        base.blue + (accent.blue - base.blue) * amount
    )
    val highlight = androidx.compose.ui.graphics.lerp(accent, Color.White, .38f)
    val ink = androidx.compose.ui.graphics.lerp(accent, Color.White, .92f)
    val muted = androidx.compose.ui.graphics.lerp(Color(0xFFA8ABB4), accent, .20f)
    return CyberpunkColorScheme.copy(
        primary = accent, onPrimary = base, primaryContainer = tint(.22f), onPrimaryContainer = ink,
        secondary = highlight, onSecondary = base, secondaryContainer = tint(.17f), onSecondaryContainer = ink,
        tertiary = accent, onTertiary = base, tertiaryContainer = tint(.27f), onTertiaryContainer = ink,
        background = tint(.035f), onBackground = ink, surface = tint(.035f), onSurface = ink,
        surfaceDim = tint(.025f), surfaceBright = tint(.22f), surfaceTint = accent,
        surfaceContainerLowest = tint(.015f), surfaceContainerLow = tint(.065f),
        surfaceContainer = tint(.10f), surfaceContainerHigh = tint(.14f), surfaceContainerHighest = tint(.19f),
        surfaceVariant = tint(.15f), onSurfaceVariant = muted, outline = tint(.51f), outlineVariant = tint(.28f),
        inversePrimary = tint(.35f), inverseSurface = ink, inverseOnSurface = base
    )
}

@Composable
internal fun accentInk(color: Color): Color {
    val tokens = LocalRpeThemeTokens.current
    if (tokens.mode != ThemeMode.CYBERPUNK || !tokens.isLight) return color
    return when (color) {
        CyberColors.GoldTrophy -> Color(0xFF694300)
        CyberColors.PlatinumTrophy -> Color(0xFF005369)
        CyberColors.SilverTrophy -> Color(0xFF394657)
        CyberColors.BronzeTrophy -> Color(0xFF773A10)
        else -> androidx.compose.ui.graphics.lerp(color, Color.Black, .35f)
    }
}

internal val recordInk: Color
    @Composable get() = MaterialTheme.colorScheme.primary

@Composable
internal fun liftAccent(original: Color) =
    if (LocalRpeThemeTokens.current.mode == ThemeMode.CYBERPUNK) MaterialTheme.colorScheme.primary else original

@Composable
fun IronLogTheme(
    themeMode: ThemeMode,
    cyberAccent: String = "Cyan",
    content: @Composable () -> Unit
) {
    val cyber = androidx.compose.runtime.remember(cyberAccent) { cyberScheme(cyberAccent) }
    val accent = cyber.primary
    val tokens = if (themeMode == ThemeMode.CYBERPUNK) CyberpunkTokens.copy(
        isLight = cyberAccent == "White",
        defaultCardBorderColor = accent.copy(alpha = 0.45f),
        positiveAccent = cyber.tertiary,
        confettiColors = listOf(accent, cyber.secondary, cyber.onSurface, cyber.outline)
    ) else tokensForTheme(themeMode)
    val colorScheme = when (themeMode) {
        ThemeMode.FORGE -> ForgeColorScheme
        ThemeMode.CYBERPUNK -> cyber
        ThemeMode.PASTEL_POP -> PastelPopColorScheme
        ThemeMode.ABYSSAL_METAL -> AbyssalMetalColorScheme
    }
    val typography = when (themeMode) {
        ThemeMode.FORGE, ThemeMode.CYBERPUNK -> CyberpunkTypography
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
