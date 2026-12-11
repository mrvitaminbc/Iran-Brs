package com.example.ui.theme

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
    val roseAccent: Color = CrimsonRoseDark,
    val roseSurface: Color = RoseSurfaceDark,
    val roseSurfaceEnd: Color = RoseSurfaceEndDark,
    val roseBorder: Color = RoseBorderDark,
    val indigoSurface: Color = IndigoSurfaceDark,
    val indigoSurfaceEnd: Color = IndigoSurfaceEndDark,
    val indigoBorder: Color = IndigoBorderDark,
    val yellowAccent: Color = WarmYellowDark,
    val yellowSurface: Color = YellowSurfaceDark,
    val yellowSurfaceEnd: Color = YellowSurfaceEndDark,
    val yellowBorder: Color = YellowBorderDark,
    val violetSurface: Color = VioletSurfaceDark,
    val violetSurfaceEnd: Color = VioletSurfaceEndDark,
    val violetBorder: Color = VioletBorderDark,
    val tealSurface: Color = TealSurfaceDark,
    val tealSurfaceEnd: Color = TealSurfaceEndDark,
    val tealBorder: Color = TealBorderDark,
    val brandHeader: Color = MofidNavyHeaderDark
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
        roseAccent = CrimsonRoseDark,
        roseSurface = RoseSurfaceDark,
        roseSurfaceEnd = RoseSurfaceEndDark,
        roseBorder = RoseBorderDark,
        indigoSurface = IndigoSurfaceDark,
        indigoSurfaceEnd = IndigoSurfaceEndDark,
        indigoBorder = IndigoBorderDark,
        yellowAccent = WarmYellowDark,
        yellowSurface = YellowSurfaceDark,
        yellowSurfaceEnd = YellowSurfaceEndDark,
        yellowBorder = YellowBorderDark,
        violetSurface = VioletSurfaceDark,
        violetSurfaceEnd = VioletSurfaceEndDark,
        violetBorder = VioletBorderDark,
        tealSurface = TealSurfaceDark,
        tealSurfaceEnd = TealSurfaceEndDark,
        tealBorder = TealBorderDark,
        brandHeader = MofidNavyHeaderDark
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = BourseBluePrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF172C4F),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = MintTeal,
    onSecondary = Color(0xFF06201D),
    secondaryContainer = BullishContainerDark,
    onSecondaryContainer = BullishNeon,
    tertiary = ElectricIndigo,
    onTertiary = Color.White,
    tertiaryContainer = IndigoSurfaceDark,
    onTertiaryContainer = Color(0xFFE0E7FF),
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
    surfaceContainerLow = Color(0xFF121A26),
    surfaceContainer = Color(0xFF16202F),
    surfaceContainerHigh = TerminalSurfaceHighDark,
    surfaceContainerHighest = TerminalSurfaceHighestDark,
    outline = TerminalBorderDark,
    outlineVariant = Color(0xFF223044)
)

private val LightColorScheme = lightColorScheme(
    primary = BourseBlueLightTheme,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF00897B),
    onSecondary = Color.White,
    secondaryContainer = BullishContainerLight,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = Color(0xFF4338CA),
    onTertiary = Color.White,
    tertiaryContainer = IndigoSurfaceLight,
    onTertiaryContainer = Color(0xFF312E81),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = BearishContainerLight,
    onErrorContainer = Color(0xFF991B1B),
    background = TerminalBgLight,
    onBackground = TextPrimaryLight,
    surface = TerminalSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = TerminalSurfaceElevatedLight,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = TerminalSurfaceLowLight,
    surfaceContainer = Color(0xFFF0F4FA),
    surfaceContainerHigh = TerminalSurfaceElevatedLight,
    surfaceContainerHighest = TerminalSurfaceHighLight,
    outline = TerminalBorderLight,
    outlineVariant = Color(0xFFD5DFED)
)

val TerminalShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun TseSignalTheme(
    darkTheme: Boolean = false,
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
            cyanAccent = BourseBlueBright,
            indigoAccent = ElectricIndigo,
            violetAccent = ElectricViolet,
            mintAccent = MintTeal,
            blueAccent = CobaltBlueDark,
            blueSurface = BlueSurfaceDark,
            blueSurfaceEnd = BlueSurfaceEndDark,
            blueBorder = BlueBorderDark,
            roseAccent = CrimsonRoseDark,
            roseSurface = RoseSurfaceDark,
            roseSurfaceEnd = RoseSurfaceEndDark,
            roseBorder = RoseBorderDark,
            indigoSurface = IndigoSurfaceDark,
            indigoSurfaceEnd = IndigoSurfaceEndDark,
            indigoBorder = IndigoBorderDark,
            yellowAccent = WarmYellowDark,
            yellowSurface = YellowSurfaceDark,
            yellowSurfaceEnd = YellowSurfaceEndDark,
            yellowBorder = YellowBorderDark,
            violetSurface = VioletSurfaceDark,
            violetSurfaceEnd = VioletSurfaceEndDark,
            violetBorder = VioletBorderDark,
            tealSurface = TealSurfaceDark,
            tealSurfaceEnd = TealSurfaceEndDark,
            tealBorder = TealBorderDark,
            brandHeader = MofidNavyHeaderDark
        )
    } else {
        FinancialColors(
            bullish = Color(0xFF16A34A),
            bullishContainer = BullishContainerLight,
            bearish = Color(0xFFDC2626),
            bearishContainer = BearishContainerLight,
            warning = WarmYellowLight,
            warningContainer = AmberContainerLight,
            border = TerminalBorderLight,
            cardElevated = TerminalSurfaceElevatedLight,
            cyanAccent = CobaltBlueLight,
            indigoAccent = Color(0xFF3949AB),
            violetAccent = Color(0xFF5E35B1),
            mintAccent = Color(0xFF00897B),
            blueAccent = CobaltBlueLight,
            blueSurface = BlueSurfaceLight,
            blueSurfaceEnd = BlueSurfaceEndLight,
            blueBorder = BlueBorderLight,
            roseAccent = CrimsonRoseLight,
            roseSurface = RoseSurfaceLight,
            roseSurfaceEnd = RoseSurfaceEndLight,
            roseBorder = RoseBorderLight,
            indigoSurface = IndigoSurfaceLight,
            indigoSurfaceEnd = IndigoSurfaceEndLight,
            indigoBorder = IndigoBorderLight,
            yellowAccent = WarmYellowLight,
            yellowSurface = YellowSurfaceLight,
            yellowSurfaceEnd = YellowSurfaceEndLight,
            yellowBorder = YellowBorderLight,
            violetSurface = VioletSurfaceLight,
            violetSurfaceEnd = VioletSurfaceEndLight,
            violetBorder = VioletBorderLight,
            tealSurface = TealSurfaceLight,
            tealSurfaceEnd = TealSurfaceEndLight,
            tealBorder = TealBorderLight,
            brandHeader = MofidNavyHeaderLight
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
