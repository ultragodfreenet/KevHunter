package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyberBorderSubtle
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.PurpleBlueBrush
import com.example.ui.theme.SaBlue
import com.example.ui.theme.SaGold
import com.example.ui.theme.SaGreen
import com.example.ui.theme.SaRed
import com.example.ui.theme.StatusAlive
import com.example.ui.theme.StatusDead
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun CyberBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(VoidBlack, Color(0xFF050B1B), Color(0xFF080E22), VoidBlack)
                )
            )
    ) {
        // Subtle cyber grid & radial neon atmosphere
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridStep = 48.dp.toPx()
            val gridColor = ElectricBlue.copy(alpha = 0.045f)
            var x = 0f
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += gridStep
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += gridStep
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ElectricBlue.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.15f, size.height * 0.08f),
                    radius = size.width * 0.7f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeonPurple.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.45f),
                    radius = size.width * 0.65f
                )
            )
        }
        content()
    }
}

@Composable
fun NeonCard(
    modifier: Modifier = Modifier,
    borderColors: List<Color> = listOf(ElectricBlue.copy(alpha = 0.65f), NeonPurple.copy(alpha = 0.45f)),
    containerColor: Color = CyberSurface.copy(alpha = 0.90f),
    cornerRadius: Dp = 18.dp,
    borderWidth: Dp = 1.dp,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val baseModifier = modifier
        .clip(shape)
        .background(containerColor)
        .border(borderWidth, Brush.linearGradient(borderColors), shape)
    val interactiveModifier = if (onClick != null) baseModifier.clickable(onClick = onClick) else baseModifier
    Column(modifier = interactiveModifier.padding(contentPadding), content = content)
}

@Composable
fun GlowingActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    brush: Brush = PurpleBlueBrush,
    height: Dp = 52.dp
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(
                if (enabled) brush
                else Brush.horizontalGradient(listOf(CyberSurfaceElevated, CyberSurfaceElevated))
            )
            .border(
                width = 1.dp,
                color = if (enabled) NeonCyan.copy(alpha = 0.65f) else CyberBorderSubtle,
                shape = shape
            )
            .clickable(enabled = enabled && !loading, onClick = onClick)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = Color.White,
                strokeWidth = 2.dp
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (enabled) Color.White else TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text.uppercase(),
                    color = if (enabled) Color.White else TextMuted,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CyberOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
    icon: ImageVector? = null,
    accentColor: Color = NeonCyan,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = CyberSurfaceElevated.copy(alpha = 0.7f),
            contentColor = accentColor
        ),
        border = BorderStroke(1.dp, accentColor.copy(alpha = if (enabled) 0.7f else 0.25f)),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = modifier
            .height(48.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = true
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text.uppercase(),
                color = color,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
fun SouthAfricanFlag(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .size(width = 30.dp, height = 20.dp)
            .clip(RoundedCornerShape(4.dp))
            .border(0.8.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
    ) {
        val w = size.width
        val h = size.height
        // Top red band & bottom blue band
        drawRect(SaRed, topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(w, h / 2f))
        drawRect(SaBlue, topLeft = Offset(0f, h / 2f), size = androidx.compose.ui.geometry.Size(w, h / 2f))
        // White fimbriation
        val whitePath = Path().apply {
            moveTo(0f, 0f)
            lineTo(w * 0.44f, h * 0.36f)
            lineTo(w, h * 0.36f)
            lineTo(w, h * 0.64f)
            lineTo(w * 0.44f, h * 0.64f)
            lineTo(0f, h)
            close()
        }
        drawPath(whitePath, color = Color.White)
        // Green Y
        val greenPath = Path().apply {
            moveTo(0f, h * 0.08f)
            lineTo(w * 0.41f, h * 0.41f)
            lineTo(w, h * 0.41f)
            lineTo(w, h * 0.59f)
            lineTo(w * 0.41f, h * 0.59f)
            lineTo(0f, h * 0.92f)
            close()
        }
        drawPath(greenPath, color = SaGreen)
        // Gold chevron
        val goldPath = Path().apply {
            moveTo(0f, h * 0.16f)
            lineTo(w * 0.31f, h * 0.5f)
            lineTo(0f, h * 0.84f)
            close()
        }
        drawPath(goldPath, color = SaGold)
        // Black triangle
        val blackPath = Path().apply {
            moveTo(0f, h * 0.24f)
            lineTo(w * 0.24f, h * 0.5f)
            lineTo(0f, h * 0.76f)
            close()
        }
        drawPath(blackPath, color = Color.Black)
    }
}

@Composable
fun PulsingCyberRing(
    color: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "cyber_ring")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 2600 else 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_angle"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_pulse"
    )
    Canvas(modifier = modifier) {
        val radius = (size.minDimension / 2f) * 0.92f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            color = color.copy(alpha = if (isActive) 0.14f * pulse else 0.06f),
            radius = radius * pulse,
            center = center
        )
        drawArc(
            color = color.copy(alpha = if (isActive) 0.9f else 0.45f),
            startAngle = angle,
            sweepAngle = 110f,
            useCenter = false,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
        drawArc(
            color = NeonPurple.copy(alpha = if (isActive) 0.85f else 0.35f),
            startAngle = angle + 180f,
            sweepAngle = 90f,
            useCenter = false,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun TerminalLogBox(
    logs: List<String>,
    modifier: Modifier = Modifier,
    emptyText: String = "No diagnostic logs yet."
) {
    NeonCard(
        modifier = modifier.fillMaxWidth(),
        borderColors = listOf(CyberBorderSubtle, ElectricBlue.copy(alpha = 0.35f)),
        containerColor = Color(0xFF030712),
        cornerRadius = 12.dp,
        contentPadding = PaddingValues(12.dp)
    ) {
        if (logs.isEmpty()) {
            Text(
                text = "> $emptyText",
                color = TextMuted,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp
            )
        } else {
            logs.forEach { line ->
                val lineColor = when {
                    line.contains("ALIVE", ignoreCase = true) ||
                        line.contains("PASS", ignoreCase = true) ||
                        line.contains("OK", ignoreCase = true) ||
                        line.contains("CONNECTED", ignoreCase = true) -> StatusAlive
                    line.contains("DEAD", ignoreCase = true) ||
                        line.contains("ERROR", ignoreCase = true) ||
                        line.contains("FAIL", ignoreCase = true) ||
                        line.contains("TIMEOUT", ignoreCase = true) -> StatusDead
                    line.contains("WARN", ignoreCase = true) ||
                        line.contains("PENDING", ignoreCase = true) ||
                        line.contains("NOTE", ignoreCase = true) -> StatusWarn
                    else -> TextSecondary
                }
                Text(
                    text = line,
                    color = lineColor,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(
                    color = NeonCyan,
                    letterSpacing = 1.4.sp
                )
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted)
                )
            }
        }
        trailing?.invoke()
    }
}
