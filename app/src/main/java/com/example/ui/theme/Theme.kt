package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = ForestPrimaryDark,
    onPrimary = OnForestPrimaryDark,
    primaryContainer = ForestPrimaryContainerDark,
    onPrimaryContainer = OnForestPrimaryContainerDark,
    secondary = TrailAmberDark,
    onSecondary = OnTrailAmberDark,
    secondaryContainer = TrailAmberContainerDark,
    onSecondaryContainer = OnTrailAmberContainerDark,
    tertiary = CompassCyanDark,
    onTertiary = OnCompassCyanDark,
    tertiaryContainer = CompassCyanContainerDark,
    onTertiaryContainer = OnCompassCyanDarkContainer,
    background = PineBackgroundDark,
    onBackground = OnPineBackgroundDark,
    surface = PineSurfaceDark,
    onSurface = OnPineBackgroundDark,
    surfaceVariant = PineSurfaceVariantDark,
    onSurfaceVariant = OnPineSurfaceVariantDark,
    outline = PineOutlineDark,
    error = AlertRed,
    errorContainer = AlertRedContainer,
    onErrorContainer = OnAlertRedContainer,
)

private val LightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = OnForestPrimary,
    primaryContainer = ForestPrimaryContainer,
    onPrimaryContainer = OnForestPrimaryContainer,
    secondary = TrailAmber,
    onSecondary = OnTrailAmber,
    secondaryContainer = TrailAmberContainer,
    onSecondaryContainer = OnTrailAmberContainer,
    tertiary = CompassCyan,
    onTertiary = OnCompassCyan,
    tertiaryContainer = CompassCyanContainer,
    onTertiaryContainer = OnCompassCyanContainer,
    background = StoneBackground,
    onBackground = OnStoneBackground,
    surface = StoneSurface,
    onSurface = OnStoneBackground,
    surfaceVariant = StoneSurfaceVariant,
    onSurfaceVariant = OnStoneSurfaceVariant,
    outline = StoneOutline,
    error = AlertRed,
    errorContainer = AlertRedContainer,
    onErrorContainer = OnAlertRedContainer,
)

val SendasShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun SendasTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = SendasShapes,
        content = content,
    )
}
