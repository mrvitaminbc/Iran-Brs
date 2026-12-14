package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.example.R

val VazirmatnFamily = FontFamily(
    Font(R.font.vazirmatn, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

// Unified tabular Persian font alias so all numbers match native Persian UI typography
val JetBrainsMonoFamily = VazirmatnFamily

private val VazirLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

val TabularNumberStyle = TextStyle(
    fontFamily = VazirmatnFamily,
    fontFeatureSettings = "tnum",
    lineHeightStyle = VazirLineHeightStyle
)

val TerminalTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 52.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    ),
    displayMedium = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 46.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    ),
    displaySmall = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 40.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    ),
    headlineLarge = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 36.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    ),
    headlineMedium = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 34.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    ),
    headlineSmall = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 30.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    ),
    titleLarge = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    ),
    titleMedium = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 25.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    ),
    titleSmall = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    ),
    bodyLarge = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 25.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    ),
    bodyMedium = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    ),
    bodySmall = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    ),
    labelLarge = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    ),
    labelMedium = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    ),
    labelSmall = TextStyle(
        fontFamily = VazirmatnFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
        lineHeightStyle = VazirLineHeightStyle
    )
)
