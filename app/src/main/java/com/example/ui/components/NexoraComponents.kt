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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.NexoraThemeExtras
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NexoraCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = NexoraThemeExtras.colors.cardBorderSubtle,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = NexoraThemeExtras.colors.textSecondary
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = NexoraThemeExtras.colors.accentBlue
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    backgroundColor: Color = dotColor.copy(alpha = 0.14f)
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = backgroundColor,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(dotColor, CircleShape)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = dotColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun NexoraAiOrb(
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    subtle: Boolean = false,
    orbState: com.example.data.OrbMotionState = com.example.data.OrbMotionState.IDLE,
    reducedMotion: Boolean = false
) {
    val cycleMs = when (orbState) {
        com.example.data.OrbMotionState.IDLE -> if (subtle) 9500 else 7200
        com.example.data.OrbMotionState.LISTENING -> 2600
        com.example.data.OrbMotionState.THINKING -> 1600
        com.example.data.OrbMotionState.SPEAKING -> 1900
        com.example.data.OrbMotionState.ERROR -> 4200
    }
    val pulseMs = when (orbState) {
        com.example.data.OrbMotionState.LISTENING -> 950
        com.example.data.OrbMotionState.THINKING -> 1100
        com.example.data.OrbMotionState.SPEAKING -> 700
        else -> 3200
    }

    val phase: Float
    val pulse: Float
    if (reducedMotion) {
        phase = 0.65f
        pulse = 1.0f
    } else {
        val transition = rememberInfiniteTransition(label = "nexora_orb_${orbState.name}")
        phase = transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = cycleMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_phase"
        ).value
        pulse = transition.animateFloat(
            initialValue = when (orbState) {
                com.example.data.OrbMotionState.LISTENING -> 0.88f
                com.example.data.OrbMotionState.SPEAKING -> 0.90f
                else -> 0.93f
            },
            targetValue = when (orbState) {
                com.example.data.OrbMotionState.LISTENING -> 1.08f
                com.example.data.OrbMotionState.SPEAKING -> 1.09f
                com.example.data.OrbMotionState.THINKING -> 1.05f
                else -> 1.03f
            },
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = pulseMs),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb_pulse"
        ).value
    }

    val chrome = Color(0xFFD8DEE9)
    val graphite = Color(0xFF2B313C)
    val primary = when (orbState) {
        com.example.data.OrbMotionState.IDLE -> MaterialTheme.colorScheme.primary
        com.example.data.OrbMotionState.LISTENING -> NexoraThemeExtras.colors.accentCyan
        com.example.data.OrbMotionState.THINKING -> NexoraThemeExtras.colors.accentViolet
        com.example.data.OrbMotionState.SPEAKING -> NexoraThemeExtras.colors.success
        com.example.data.OrbMotionState.ERROR -> NexoraThemeExtras.colors.danger
    }
    val secondary = when (orbState) {
        com.example.data.OrbMotionState.ERROR -> NexoraThemeExtras.colors.warning
        com.example.data.OrbMotionState.IDLE -> MaterialTheme.colorScheme.secondary
        else -> chrome
    }
    val tertiary = when (orbState) {
        com.example.data.OrbMotionState.IDLE -> MaterialTheme.colorScheme.tertiary
        com.example.data.OrbMotionState.ERROR -> graphite
        else -> MaterialTheme.colorScheme.primary
    }

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val maxR = this.size.minDimension / 2f

        // Soft ambient halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = if (subtle) 0.28f else 0.44f),
                    secondary.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = center,
                radius = maxR * pulse
            ),
            radius = maxR * pulse,
            center = center
        )

        // Core sphere
        val coreR = maxR * 0.56f
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(primary, secondary, tertiary),
                start = Offset(
                    center.x + cos(phase) * coreR,
                    center.y + sin(phase) * coreR
                ),
                end = Offset(
                    center.x - cos(phase) * coreR,
                    center.y - sin(phase) * coreR
                )
            ),
            radius = coreR * (if (reducedMotion) 1f else 0.96f + 0.04f * sin(phase)),
            center = center
        )

        // Inner specular highlight (metallic chrome sheen)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.58f), Color.Transparent),
                center = Offset(center.x - coreR * 0.28f, center.y - coreR * 0.30f),
                radius = coreR * 0.65f
            ),
            radius = coreR * 0.65f,
            center = Offset(center.x - coreR * 0.28f, center.y - coreR * 0.30f)
        )

        // Precision orbital rings
        val strokeW = maxR * 0.032f
        drawArc(
            color = chrome.copy(alpha = 0.55f),
            startAngle = (phase * 57.29f) % 360f,
            sweepAngle = if (orbState == com.example.data.OrbMotionState.THINKING) 140f else 110f,
            useCenter = false,
            style = Stroke(width = strokeW, cap = StrokeCap.Round),
            topLeft = Offset(center.x - maxR * 0.80f, center.y - maxR * 0.80f),
            size = androidx.compose.ui.geometry.Size(maxR * 1.60f, maxR * 1.60f)
        )
        drawArc(
            color = primary.copy(alpha = 0.72f),
            startAngle = ((-phase * 42f) + 180f) % 360f,
            sweepAngle = if (orbState == com.example.data.OrbMotionState.SPEAKING) 120f else 72f,
            useCenter = false,
            style = Stroke(width = strokeW, cap = StrokeCap.Round),
            topLeft = Offset(center.x - maxR * 0.92f, center.y - maxR * 0.92f),
            size = androidx.compose.ui.geometry.Size(maxR * 1.84f, maxR * 1.84f)
        )
    }
}

@Composable
fun DisconnectedBanner(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    icon: ImageVector = Icons.Outlined.CloudOff,
    modifier: Modifier = Modifier
) {
    val warning = NexoraThemeExtras.colors.warning
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = warning.copy(alpha = if (NexoraThemeExtras.colors.isDark) 0.10f else 0.09f),
        border = BorderStroke(1.dp, warning.copy(alpha = 0.32f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = warning,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = NexoraThemeExtras.colors.textSecondary
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = onAction,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = warning
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(actionLabel, color = warning, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun NexoraAsyncBanner(
    drawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    height: Dp = 152.dp
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(drawableRes)
    } else {
        null
    }
    AsyncImage(
        model = drawableRes,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        contentScale = ContentScale.Crop
    )
}

@Composable
fun ThinkingDotsIndicator(
    modifier: Modifier = Modifier,
    label: String = "Thinking",
    reducedMotion: Boolean = false
) {
    val accent = NexoraThemeExtras.colors.accentBlue
    val alphaValues = if (reducedMotion) {
        listOf(0.85f, 0.55f, 0.35f)
    } else {
        val transition = rememberInfiniteTransition(label = "thinking_dots")
        listOf(0, 180, 360).map { delay ->
            transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 650, delayMillis = delay, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot_$delay"
            ).value
        }
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = NexoraThemeExtras.colors.textSecondary
        )
        alphaValues.forEach { a ->
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .background(accent.copy(alpha = a), CircleShape)
            )
        }
    }
}

@Composable
fun SkeletonShimmerCard(
    modifier: Modifier = Modifier,
    height: Dp = 72.dp,
    reducedMotion: Boolean = false
) {
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val shimmerAlpha = if (reducedMotion) {
        0.55f
    } else {
        val transition = rememberInfiniteTransition(label = "skeleton_shimmer")
        transition.animateFloat(
            initialValue = 0.38f,
            targetValue = 0.78f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "shimmer_alpha"
        ).value
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        shape = RoundedCornerShape(18.dp),
        color = baseColor.copy(alpha = shimmerAlpha),
        border = BorderStroke(1.dp, NexoraThemeExtras.colors.cardBorderSubtle)
    ) {}
}

