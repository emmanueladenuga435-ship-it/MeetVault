package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MeetvaultDarkColorScheme = darkColorScheme(
    primary = MvBluePrimary,
    onPrimary = Color.White,
    primaryContainer = MvBlueContainer,
    onPrimaryContainer = MvTextPrimary,
    secondary = MvOrangeAccent,
    onSecondary = Color.White,
    secondaryContainer = MvOrangeContainer,
    onSecondaryContainer = MvTextPrimary,
    tertiary = MvVioletStart,
    onTertiary = Color.White,
    background = MvNavyCanvas,
    onBackground = MvTextPrimary,
    surface = MvSurfaceElevated,
    onSurface = MvTextPrimary,
    surfaceVariant = MvCardSlate,
    onSurfaceVariant = MvTextSecondary,
    outline = MvBorderSubtle,
    error = MvRecordingRed,
    onError = Color.White
)

private val MeetvaultShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MeetvaultTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MeetvaultDarkColorScheme,
        typography = MeetvaultTypography,
        shapes = MeetvaultShapes,
        content = content
    )
}
