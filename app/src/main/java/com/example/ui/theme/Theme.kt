package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = LabCyan,
    onPrimary = Color(0xFF032336),
    primaryContainer = Color(0xFF0C3454),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = LabEmerald,
    onSecondary = Color(0xFF052E16),
    secondaryContainer = Color(0xFF0E3D22),
    onSecondaryContainer = Color(0xFFBBF7D0),
    tertiary = LabViolet,
    onTertiary = Color(0xFF2E1065),
    tertiaryContainer = Color(0xFF341F66),
    onTertiaryContainer = Color(0xFFDDD6FE),
    background = LabBgDark,
    onBackground = LabTextPrimaryDark,
    surface = LabSurfaceDark,
    onSurface = LabTextPrimaryDark,
    surfaceVariant = LabSurfaceHighDark,
    onSurfaceVariant = LabTextSecondaryDark,
    surfaceContainerLowest = LabSurfaceLowestDark,
    surfaceContainerLow = LabSurfaceDark,
    surfaceContainer = LabSurfaceHighDark,
    surfaceContainerHigh = Color(0xFF202C4D),
    outline = LabBorderDark,
    outlineVariant = Color(0xFF1C2742),
    error = LabCoral,
    onError = Color.White,
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA)
)

private val LightColorScheme = lightColorScheme(
    primary = LabCyanDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = LabEmeraldDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCFCE7),
    onSecondaryContainer = Color(0xFF14532D),
    tertiary = LabVioletDeep,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = Color(0xFF4C1D95),
    background = LabBgLight,
    onBackground = LabTextPrimaryLight,
    surface = LabSurfaceLight,
    onSurface = LabTextPrimaryLight,
    surfaceVariant = LabSurfaceHighLight,
    onSurfaceVariant = LabTextSecondaryLight,
    outline = LabBorderLight,
    outlineVariant = Color(0xFFE2E8F0),
    error = LabCoral,
    onError = Color.White
)

private val LabShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun VisionLabTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = LabShapes,
        content = content
    )
}
