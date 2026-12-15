package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Shapes
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.AetherLanguage
import com.example.ui.i18n.AetherTranslations
import com.example.ui.i18n.LocalAetherStrings

// Original Aether Midnight-Indigo / Electric-Indigo / Cyan color scheme
private val AetherIndigoColorScheme = darkColorScheme(
    primary = AetherIndigo,
    onPrimary = AetherWhite,
    primaryContainer = Color(0xFF282266),
    onPrimaryContainer = Color(0xFFE4E0FF),
    inversePrimary = AetherIndigoLight,
    secondary = AetherTeal,
    onSecondary = AetherOnTeal,
    secondaryContainer = AetherSurfaceElevated,
    onSecondaryContainer = AetherWhite,
    tertiary = AetherTeal,
    onTertiary = AetherOnTeal,
    tertiaryContainer = AetherSurface,
    onTertiaryContainer = AetherWhite,
    background = AetherVoid,
    onBackground = AetherTextPrimary,
    surface = AetherVoid,
    onSurface = AetherTextPrimary,
    surfaceVariant = AetherSurface,
    onSurfaceVariant = AetherTextSecondary,
    surfaceContainerLowest = Color(0xFF0A081D),
    surfaceContainerLow = AetherNight,
    surfaceContainer = AetherSurface,
    surfaceContainerHigh = AetherSurfaceElevated,
    surfaceContainerHighest = Color(0xFF332E78),
    inverseSurface = AetherWhite,
    inverseOnSurface = AetherVoid,
    outline = AetherGlassBorder,
    outlineVariant = AetherGlassBorderSubtle,
    error = AetherError,
    onError = Color.Black
)

// Crisp Flat iOS Continuous Corner Radius Scale
val AetherShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun aetherTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = AetherTextPrimary,
    unfocusedTextColor = AetherTextPrimary,
    disabledTextColor = AetherTextSecondary,
    focusedLabelColor = AetherTeal,
    unfocusedLabelColor = AetherTextSecondary,
    focusedPlaceholderColor = AetherTextMuted,
    unfocusedPlaceholderColor = AetherTextMuted,
    focusedLeadingIconColor = AetherTeal,
    unfocusedLeadingIconColor = AetherTextMuted,
    focusedTrailingIconColor = AetherTextPrimary,
    unfocusedTrailingIconColor = AetherTextSecondary,
    cursorColor = AetherTeal,
    focusedBorderColor = AetherTeal,
    unfocusedBorderColor = AetherGlassBorderSubtle,
    focusedContainerColor = AetherSurfaceElevated,
    unfocusedContainerColor = AetherSurface
)

@Composable
fun AetherTheme(
    languageTag: String? = null,
    content: @Composable () -> Unit
) {
    val effectiveLanguage = remember(languageTag) {
        if (languageTag == null) {
            AetherLanguage.ITALIAN
        } else {
            AetherLanguage.fromTag(languageTag).resolveEffective()
        }
    }
    val strings = remember(effectiveLanguage) {
        AetherTranslations.forLanguage(effectiveLanguage)
    }
    val layoutDirection = if (effectiveLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    MaterialTheme(
        colorScheme = AetherIndigoColorScheme,
        typography = AetherTypography,
        shapes = AetherShapes
    ) {
        CompositionLocalProvider(
            LocalContentColor provides AetherTextPrimary,
            LocalTextStyle provides AetherTypography.bodyLarge,
            LocalAetherStrings provides strings,
            LocalLayoutDirection provides layoutDirection
        ) {
            content()
        }
    }
}
