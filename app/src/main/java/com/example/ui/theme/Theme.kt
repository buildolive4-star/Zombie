package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DeadZoneDarkScheme = darkColorScheme(
    primary = DzHazardAmber,
    onPrimary = DzObsidian,
    primaryContainer = DzCrimsonDark,
    onPrimaryContainer = DzTextPrimary,
    secondary = DzCrimson,
    onSecondary = DzTextPrimary,
    secondaryContainer = DzSlateElevated,
    onSecondaryContainer = DzAmberSoft,
    tertiary = DzBioGreen,
    onTertiary = DzObsidian,
    background = DzObsidian,
    onBackground = DzTextPrimary,
    surface = DzCharcoal,
    onSurface = DzTextPrimary,
    surfaceVariant = DzSlatePanel,
    onSurfaceVariant = DzTextSecondary,
    outline = DzSteelBorder,
    error = DzCrimson,
    onError = DzTextPrimary
)

private val DeadZoneShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@Composable
fun DeadZoneTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DeadZoneDarkScheme,
        typography = DeadZoneTypography,
        shapes = DeadZoneShapes,
        content = content
    )
}
