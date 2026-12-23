package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FrecuenciaColorScheme = darkColorScheme(
    primary = PhosphorCyan,
    onPrimary = VoidBlack,
    primaryContainer = PhosphorCyanDim,
    onPrimaryContainer = PaperOffWhite,
    secondary = ColdMoonBlue,
    onSecondary = VoidBlack,
    secondaryContainer = PanelSurfaceElevated,
    onSecondaryContainer = PaperOffWhite,
    tertiary = SignalAmber,
    onTertiary = VoidBlack,
    error = AlertCrimson,
    onError = PaperOffWhite,
    errorContainer = AlertCrimsonDark,
    onErrorContainer = PaperOffWhite,
    background = SlateAbyss,
    onBackground = PaperOffWhite,
    surface = ConcreteDark,
    onSurface = PaperOffWhite,
    surfaceVariant = PanelSurface,
    onSurfaceVariant = MutedSlateText,
    outline = BorderSteel,
    outlineVariant = ConcreteDark
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun Frecuencia99Theme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FrecuenciaColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
