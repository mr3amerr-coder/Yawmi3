package com.yawmi.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Brand palette (kept in one place so the icon, the store graphics and the app match). */
object Brand {
    val Navy = Color(0xFF0E2A47)
    val Teal = Color(0xFF0F766E)
    val Mint = Color(0xFF5EEAD4)
    val Amber = Color(0xFFFFB020)
    val Coral = Color(0xFFFF6B57)
    val Good = Color(0xFF16A34A)
    val Warn = Color(0xFFD97706)
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCF5EE),
    onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFF1E3A5F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE8F7),
    onSecondaryContainer = Color(0xFF0A1B30),
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE8C2),
    onTertiaryContainer = Color(0xFF2B1700),
    background = Color(0xFFF5F8FA),
    onBackground = Color(0xFF0F1B2A),
    surface = Color(0xFFF5F8FA),
    onSurface = Color(0xFF0F1B2A),
    surfaceVariant = Color(0xFFE3EAEF),
    onSurfaceVariant = Color(0xFF47566A),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFEEF3F6),
    surfaceContainerHigh = Color(0xFFE8EEF2),
    surfaceContainerHighest = Color(0xFFE1E8ED),
    outline = Color(0xFF7B8A9A),
    outlineVariant = Color(0xFFCBD5DD),
    error = Color(0xFFD9382A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD4),
    onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5EEAD4),
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF0F4F4A),
    onPrimaryContainer = Color(0xFFCCF5EE),
    secondary = Color(0xFFA9C7EE),
    onSecondary = Color(0xFF0E2A47),
    secondaryContainer = Color(0xFF244567),
    onSecondaryContainer = Color(0xFFDCE8F7),
    tertiary = Color(0xFFFFB020),
    onTertiary = Color(0xFF3F2500),
    tertiaryContainer = Color(0xFF5C3A00),
    onTertiaryContainer = Color(0xFFFFE8C2),
    background = Color(0xFF0A1220),
    onBackground = Color(0xFFE6EDF4),
    surface = Color(0xFF0A1220),
    onSurface = Color(0xFFE6EDF4),
    surfaceVariant = Color(0xFF1E2B3F),
    onSurfaceVariant = Color(0xFFA9B6C6),
    surfaceContainerLowest = Color(0xFF070D18),
    surfaceContainerLow = Color(0xFF111B2D),
    surfaceContainer = Color(0xFF15213A),
    surfaceContainerHigh = Color(0xFF1B2944),
    surfaceContainerHighest = Color(0xFF223250),
    outline = Color(0xFF7D8DA1),
    outlineVariant = Color(0xFF2B3A52),
    error = Color(0xFFFF8A7A),
    onError = Color(0xFF540B03),
    errorContainer = Color(0xFF7A1F14),
    onErrorContainer = Color(0xFFFFDAD4),
)

/**
 * Material 3 defaults add positive letter spacing to some styles. In Arabic that breaks the letter
 * joining, so every style is reset to 0 spacing.
 */
private fun TextStyle.flat(): TextStyle = copy(letterSpacing = 0.sp)

private val base = Typography()

private val YawmiTypography = Typography(
    displayLarge = base.displayLarge.flat(),
    displayMedium = base.displayMedium.flat(),
    displaySmall = base.displaySmall.flat(),
    headlineLarge = base.headlineLarge.flat().copy(fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.flat().copy(fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.flat().copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.flat().copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.flat().copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.flat().copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.flat(),
    bodyMedium = base.bodyMedium.flat(),
    bodySmall = base.bodySmall.flat(),
    labelLarge = base.labelLarge.flat().copy(fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.flat(),
    labelSmall = base.labelSmall.flat(),
)

private val YawmiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun YawmiTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = YawmiTypography,
        shapes = YawmiShapes,
        content = content,
    )
}
