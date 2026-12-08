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
    val mintAccent: Color = MintTeal,
    val blueAccent: Color = CobaltBlueDark,
    val blueSurface: Color = BlueSurfaceDark,
    val blueSurfaceEnd: Color = BlueSurfaceEndDark,
    val blueBorder: Color = BlueBorderDark,
    val orangeAccent: Color = SunsetOrangeDark,
    val orangeSurface: Color = OrangeSurfaceDark,
    val orangeSurfaceEnd: Color = OrangeSurfaceEndDark,
    val orangeBorder: Color = OrangeBorderDark,
    val yellowAccent: Color = WarmYellowDark,
    val yellowSurface: Color = YellowSurfaceDark,
    val yellowSurfaceEnd: Color = YellowSurfaceEndDark,
    val yellowBorder: Color = YellowBorderDark,
    val violetSurface: Color = VioletSurfaceDark,
    val violetSurfaceEnd: Color = VioletSurfaceEndDark,
    val violetBorder: Color = VioletBorderDark,
    val tealSurface: Color = TealSurfaceDark,
    val tealSurfaceEnd: Color = TealSurfaceEndDark,
    val tealBorder: Color = TealBorderDark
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
        mintAccent = MintTeal,
        blueAccent = CobaltBlueDark,
        blueSurface = BlueSurfaceDark,
        blueSurfaceEnd = BlueSurfaceEndDark,
        blueBorder = BlueBorderDark,
        orangeAccent = SunsetOrangeDark,
        orangeSurface = OrangeSurfaceDark,
        orangeSurfaceEnd = OrangeSurfaceEndDark,
        orangeBorder = OrangeBorderDark,
        yellowAccent = WarmYellowDark,
        yellowSurface = YellowSurfaceDark,
        yellowSurfaceEnd = YellowSurfaceEndDark,
        yellowBorder = YellowBorderDark,
        violetSurface = VioletSurfaceDark,
        violetSurfaceEnd = VioletSurfaceEndDark,
        violetBorder = VioletBorderDark,
        tealSurface = TealSurfaceDark,
        tealSurfaceEnd = TealSurfaceEndDark,
        tealBorder = TealBorderDark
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
    tertiary = SunsetOrangeDark,
    onTertiary = TerminalBgDark,
    tertiaryContainer = OrangeSurfaceDark,
    onTertiaryContainer = Color(0xFFFFEDD5),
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
    surfaceContainerLow = Color(0xFF0F1627),
    surfaceContainer = TerminalSurfaceDark,
    surfaceContainerHigh = TerminalSurfaceHighDark,
    surfaceContainerHighest = TerminalSurfaceHighestDark,
    outline = TerminalBorderDark,
    outlineVariant = Color(0xFF1D2944)
)

private val LightColorScheme = lightColorScheme(
    primary = CobaltBlueLight,
    onPrimary = Color.White,
    primaryContainer = BlueSurfaceLight,
    onPrimaryContainer = Color(0xFF075985),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = BullishContainerLight,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = SunsetOrangeLight,
    onTertiary = Color.White,
    tertiaryContainer = OrangeSurfaceLight,
    onTertiaryContainer = Color(0xFF9A3412),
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
            mintAccent = MintTeal,
            blueAccent = CobaltBlueDark,
            blueSurface = BlueSurfaceDark,
            blueSurfaceEnd = BlueSurfaceEndDark,
            blueBorder = BlueBorderDark,
            orangeAccent = SunsetOrangeDark,
            orangeSurface = OrangeSurfaceDark,
            orangeSurfaceEnd = OrangeSurfaceEndDark,
            orangeBorder = OrangeBorderDark,
            yellowAccent = WarmYellowDark,
            yellowSurface = YellowSurfaceDark,
            yellowSurfaceEnd = YellowSurfaceEndDark,
            yellowBorder = YellowBorderDark,
            violetSurface = VioletSurfaceDark,
            violetSurfaceEnd = VioletSurfaceEndDark,
            violetBorder = VioletBorderDark,
            tealSurface = TealSurfaceDark,
            tealSurfaceEnd = TealSurfaceEndDark,
            tealBorder = TealBorderDark
        )
    } else {
        FinancialColors(
            bullish = Color(0xFF047857),
            bullishContainer = BullishContainerLight,
            bearish = Color(0xFFBE123C),
            bearishContainer = BearishContainerLight,
            warning = Color(0xFFB45309),
            warningContainer = AmberContainerLight,
            border = TerminalBorderLight,
            cardElevated = TerminalSurfaceElevatedLight,
            cyanAccent = Color(0xFF0284C7),
            indigoAccent = Color(0xFF4338CA),
            violetAccent = Color(0xFF6D28D9),
            mintAccent = Color(0xFF0F766E),
            blueAccent = CobaltBlueLight,
            blueSurface = BlueSurfaceLight,
            blueSurfaceEnd = BlueSurfaceEndLight,
            blueBorder = BlueBorderLight,
            orangeAccent = SunsetOrangeLight,
            orangeSurface = OrangeSurfaceLight,
            orangeSurfaceEnd = OrangeSurfaceEndLight,
            orangeBorder = OrangeBorderLight,
            yellowAccent = WarmYellowLight,
            yellowSurface = YellowSurfaceLight,
            yellowSurfaceEnd = YellowSurfaceEndLight,
            yellowBorder = YellowBorderLight,
            violetSurface = VioletSurfaceLight,
            violetSurfaceEnd = VioletSurfaceEndLight,
            violetBorder = VioletBorderLight,
            tealSurface = TealSurfaceLight,
            tealSurfaceEnd = TealSurfaceEndLight,
            tealBorder = TealBorderLight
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
