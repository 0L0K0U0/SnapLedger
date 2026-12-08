package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.example.R

const val TABULAR_NUMS_FEATURE = "tnum"

// Use Android system SansSerif so all scripts (Simplified/Traditional Chinese, Thai diacritics, Latin)
// resolve cleanly through system font fallback without missing glyphs or clipped marks.
val DisplayFontFamily = FontFamily.SansSerif

val MonoAmountFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

private val SafeLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

@Suppress("DEPRECATION")
private val MultiScriptPlatformStyle = PlatformTextStyle(
    includeFontPadding = true
)

val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.4).sp,
        lineHeightStyle = SafeLineHeightStyle,
        platformStyle = MultiScriptPlatformStyle
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.15).sp,
        lineHeightStyle = SafeLineHeightStyle,
        platformStyle = MultiScriptPlatformStyle
    ),
    headlineSmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 28.sp,
        lineHeightStyle = SafeLineHeightStyle,
        platformStyle = MultiScriptPlatformStyle
    ),
    titleLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 27.sp,
        lineHeightStyle = SafeLineHeightStyle,
        platformStyle = MultiScriptPlatformStyle
    ),
    titleMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        lineHeightStyle = SafeLineHeightStyle,
        platformStyle = MultiScriptPlatformStyle
    ),
    titleSmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        lineHeightStyle = SafeLineHeightStyle,
        platformStyle = MultiScriptPlatformStyle
    ),
    bodyLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        lineHeightStyle = SafeLineHeightStyle,
        platformStyle = MultiScriptPlatformStyle
    ),
    bodyMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        lineHeightStyle = SafeLineHeightStyle,
        platformStyle = MultiScriptPlatformStyle
    ),
    bodySmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        lineHeightStyle = SafeLineHeightStyle,
        platformStyle = MultiScriptPlatformStyle
    ),
    labelLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        lineHeightStyle = SafeLineHeightStyle,
        platformStyle = MultiScriptPlatformStyle
    ),
    labelMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        lineHeightStyle = SafeLineHeightStyle,
        platformStyle = MultiScriptPlatformStyle
    ),
    labelSmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 17.sp,
        lineHeightStyle = SafeLineHeightStyle,
        platformStyle = MultiScriptPlatformStyle
    )
)
