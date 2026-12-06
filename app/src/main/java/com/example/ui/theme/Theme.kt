package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class FinancialColors(
    val bullish: Color,
    val bullishContainer: Color,
    val bearish: Color,
    val bearishContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val border: Color,
    val cardElevated: Color,
    val cyanAccent: Color = ElectricCyan,
    val indigoAccent: Color = ElectricIndigo,
    val violetAccent: Color = ElectricViolet,
    val mintAccent: Color = MintTeal
)

val LocalFinancialColors = staticCompositionLocalOf {
    FinancialColors(
        bullish = BullishNeon,
        bullishContainer = BullishContainerDark,
        bearish = BearishNeon,
        bearishContainer = BearishContainerDark,
        warning = AmberGold,
        warningContainer = AmberContainerDark,
        border = TerminalBorderDark,
        cardElevated = TerminalSurfaceElevatedDark,
        cyanAccent = ElectricCyan,
        indigoAccent = ElectricIndigo,
        violetAccent = ElectricViolet,
        mintAccent = MintTeal
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = TerminalBgDark,
    primaryContainer = Color(0xFF0E3052),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = MintTeal,
    onSecondary = TerminalBgDark,
    secondaryContainer = BullishContainerDark,
    onSecondaryContainer = BullishNeon,
    tertiary = ElectricViolet,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF2E1650),
    onTertiaryContainer = Color(0xFFE9D5FF),
    error = BearishCrimson,
    onError = Color.White,
    errorContainer = BearishContainerDark,
    onErrorContainer = BearishNeon,
    background = TerminalBgDark,
    onBackground = TextPrimaryDark,
    surface = TerminalSurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = TerminalSurfaceElevatedDark,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = TerminalBgDark,
    surfaceContainerLow = Color(0xFF0B1222),
    surfaceContainer = TerminalSurfaceDark,
    surfaceContainerHigh = TerminalSurfaceHighDark,
    surfaceContainerHighest = TerminalSurfaceHighestDark,
    outline = TerminalBorderDark,
    outlineVariant = Color(0xFF1D2C4D)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9F1FF),
    onPrimaryContainer = Color(0xFF075985),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = BullishContainerLight,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = Color(0xFF7C3AED),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = Color(0xFF5B21B6),
    error = BearishCrimson,
    onError = Color.White,
    errorContainer = BearishContainerLight,
    onErrorContainer = Color(0xFF9F1239),
    background = TerminalBgLight,
    onBackground = TextPrimaryLight,
    surface = TerminalSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = TerminalSurfaceElevatedLight,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = TerminalSurfaceLowLight,
    surfaceContainer = Color(0xFFF0F6FE),
    surfaceContainerHigh = TerminalSurfaceElevatedLight,
    surfaceContainerHighest = TerminalSurfaceHighLight,
    outline = TerminalBorderLight,
    outlineVariant = Color(0xFFDCE6F4)
)

val TerminalShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun TseSignalTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val financialColors = if (darkTheme) {
        FinancialColors(
            bullish = BullishNeon,
            bullishContainer = BullishContainerDark,
            bearish = BearishNeon,
            bearishContainer = BearishContainerDark,
            warning = AmberGold,
            warningContainer = AmberContainerDark,
            border = TerminalBorderDark,
            cardElevated = TerminalSurfaceElevatedDark,
            cyanAccent = ElectricCyan,
            indigoAccent = ElectricIndigo,
            violetAccent = ElectricViolet,
            mintAccent = MintTeal
        )
    } else {
        FinancialColors(
            bullish = Color(0xFF059669),
            bullishContainer = BullishContainerLight,
            bearish = Color(0xFFE11D48),
            bearishContainer = BearishContainerLight,
            warning = Color(0xFFD97706),
            warningContainer = AmberContainerLight,
            border = TerminalBorderLight,
            cardElevated = TerminalSurfaceElevatedLight,
            cyanAccent = Color(0xFF0284C7),
            indigoAccent = Color(0xFF4F46E5),
            violetAccent = Color(0xFF7C3AED),
            mintAccent = Color(0xFF0D9488)
        )
    }

    CompositionLocalProvider(LocalFinancialColors provides financialColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TerminalTypography,
            shapes = TerminalShapes,
            content = content
        )
    }
}
