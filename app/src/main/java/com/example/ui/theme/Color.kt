package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Primary cyber backgrounds
val VoidBlack = Color(0xFF03060E)
val DeepNavy = Color(0xFF050A16)
val CyberSurface = Color(0xFF0B1326)
val CyberSurfaceElevated = Color(0xFF101B36)
val CyberSurfaceGlass = Color(0xCC0C152B)
val CyberBorderSubtle = Color(0xFF1E325C)

// Neon accents
val ElectricBlue = Color(0xFF00A3FF)
val NeonCyan = Color(0xFF00E5FF)
val NeonPurple = Color(0xFF9D4EDD)
val DeepPurple = Color(0xFF6A1B9A)
val NeonBlueGlow = Color(0xFF2979FF)

// Semantic status colors
val StatusAlive = Color(0xFF00E676)
val StatusDead = Color(0xFFFF3B5C)
val StatusWarn = Color(0xFFFFB300)
val StatusInfo = Color(0xFF38BDF8)

// Text colors
val TextPrimary = Color(0xFFF1F5FF)
val TextSecondary = Color(0xFF9BB0D4)
val TextMuted = Color(0xFF5D739B)

// South African flag colors (for Home header)
val SaGreen = Color(0xFF007749)
val SaGold = Color(0xFFFFB81C)
val SaRed = Color(0xFFE03C31)
val SaBlue = Color(0xFF001489)

// Gradients
val NeonBorderBrush = Brush.linearGradient(
    colors = listOf(NeonCyan, ElectricBlue, NeonPurple)
)

val PurpleBlueBrush = Brush.horizontalGradient(
    colors = listOf(ElectricBlue, NeonPurple)
)

val CyberBgBrush = Brush.verticalGradient(
    colors = listOf(VoidBlack, DeepNavy, Color(0xFF070D1E), VoidBlack)
)

val AliveGlowBrush = Brush.horizontalGradient(
    colors = listOf(Color(0xFF00C853), StatusAlive)
)

val DeadGlowBrush = Brush.horizontalGradient(
    colors = listOf(Color(0xFFD50032), StatusDead)
)
