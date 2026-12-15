package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Prominent display/title typeface: Archivo SemiBold (600) bundled locally as a static TTF.
 * Mapped across SemiBold/Bold/ExtraBold so every display heading, title, section header,
 * and prominent button/tab label renders consistently in true Archivo SemiBold.
 */
val ArchivoDisplayFontFamily = FontFamily(
    Font(R.font.archivo, FontWeight.Light),
    Font(R.font.archivo, FontWeight.Normal),
    Font(R.font.archivo_600, FontWeight.Medium),
    Font(R.font.archivo_600, FontWeight.SemiBold),
    Font(R.font.archivo_600, FontWeight.Bold),
    Font(R.font.archivo_600, FontWeight.ExtraBold),
    Font(R.font.archivo_600, FontWeight.Black)
)

/**
 * Body & UI secondary typeface: Schibsted Grotesk Regular (400) bundled locally as a static TTF
 * (with true Medium 500 and SemiBold 600 weights available when explicitly requested).
 */
val SchibstedGroteskBodyFontFamily = FontFamily(
    Font(R.font.schibsted_grotesk, FontWeight.Light),
    Font(R.font.schibsted_grotesk, FontWeight.Normal),
    Font(R.font.schibsted_grotesk_500, FontWeight.Medium),
    Font(R.font.schibsted_grotesk_600, FontWeight.SemiBold),
    Font(R.font.schibsted_grotesk_600, FontWeight.Bold),
    Font(R.font.schibsted_grotesk_600, FontWeight.ExtraBold),
    Font(R.font.schibsted_grotesk_600, FontWeight.Black)
)

/**
 * Aether Dual-Font Typography Hierarchy:
 * - Titles, display headings, section headers, and primary action labels (`display*`, `headline*`,
 *   `title*`, `labelLarge`) use **Archivo SemiBold**.
 * - Body copy, descriptions, metadata, and secondary labels (`body*`, `labelMedium`, `labelSmall`)
 *   use **Schibsted Grotesk Regular**.
 */
val AetherTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = ArchivoDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 38.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = ArchivoDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.4).sp
    ),
    displaySmall = TextStyle(
        fontFamily = ArchivoDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = ArchivoDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.35).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = ArchivoDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = ArchivoDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = ArchivoDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.1).sp
    ),
    titleMedium = TextStyle(
        fontFamily = ArchivoDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.sp
    ),
    titleSmall = TextStyle(
        fontFamily = ArchivoDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.05.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = SchibstedGroteskBodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = SchibstedGroteskBodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = SchibstedGroteskBodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = ArchivoDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = SchibstedGroteskBodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.15.sp
    ),
    labelSmall = TextStyle(
        fontFamily = SchibstedGroteskBodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.15.sp
    )
)
