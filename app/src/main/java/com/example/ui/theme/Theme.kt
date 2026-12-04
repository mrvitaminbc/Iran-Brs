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
    val cardElevated: Color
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
        cardElevated = TerminalSurfaceElevatedDark
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = TerminalBgDark,
    primaryContainer = Color(0xFF0E2A47),
    onPrimaryContainer = ElectricCyan,
    secondary = BullishEmerald,
    onSecondary = TerminalBgDark,
    secondaryContainer = BullishContainerDark,
    onSecondaryContainer = BullishNeon,
    tertiary = AmberGold,
    onTertiary = TerminalBgDark,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = AmberGold,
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
    outline = TerminalBorderDark
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF075985),
    secondary = BullishEmerald,
    onSecondary = Color.White,
    secondaryContainer = BullishContainerLight,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = Color(0xFF92400E),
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
    outline = TerminalBorderLight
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
            cardElevated = TerminalSurfaceElevatedDark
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
            cardElevated = TerminalSurfaceElevatedLight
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
