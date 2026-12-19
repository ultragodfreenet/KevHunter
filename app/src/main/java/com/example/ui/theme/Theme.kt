package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val KevHunterColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = VoidBlack,
    primaryContainer = Color(0xFF0D2B52),
    onPrimaryContainer = NeonCyan,
    secondary = NeonPurple,
    onSecondary = TextPrimary,
    secondaryContainer = Color(0xFF281247),
    onSecondaryContainer = TextPrimary,
    tertiary = NeonCyan,
    onTertiary = VoidBlack,
    background = DeepNavy,
    onBackground = TextPrimary,
    surface = CyberSurface,
    onSurface = TextPrimary,
    surfaceVariant = CyberSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    error = StatusDead,
    onError = VoidBlack,
    outline = CyberBorderSubtle,
    outlineVariant = Color(0xFF152544)
)

private val KevHunterShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KevHunterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KevHunterColorScheme,
        typography = KevHunterTypography,
        shapes = KevHunterShapes,
        content = content
    )
}
