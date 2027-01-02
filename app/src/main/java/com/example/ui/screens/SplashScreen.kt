package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.NexoraAiOrb
import com.example.ui.components.NexoraAsyncBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.NexoraThemeExtras
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    reducedMotion: Boolean = false
) {
    val fade = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val scale = remember { Animatable(if (reducedMotion) 1f else 0.94f) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            launch {
                fade.animateTo(1f, animationSpec = tween(480, easing = FastOutSlowInEasing))
            }
            scale.animateTo(1f, animationSpec = tween(560, easing = FastOutSlowInEasing))
            delay(880)
        } else {
            delay(650)
        }
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.background
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .alpha(fade.value)
                .scale(scale.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.Center) {
                NexoraAiOrb(
                    size = 164.dp,
                    subtle = true,
                    reducedMotion = reducedMotion
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, NexoraThemeExtras.colors.cardBorder),
                    modifier = Modifier.size(62.dp)
                ) {
                    NexoraAsyncBanner(
                        drawableRes = R.drawable.ic_nexora_logo,
                        contentDescription = "NEXORA AI logo",
                        height = 62.dp,
                        modifier = Modifier
                            .size(62.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                }
            }
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "NEXORA AI",
                style = MaterialTheme.typography.displayLarge.copy(letterSpacing = 1.6.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Intelligent workspace for study, code & creation",
                style = MaterialTheme.typography.bodyMedium,
                color = NexoraThemeExtras.colors.textSecondary
            )
            Spacer(modifier = Modifier.height(26.dp))
            StatusPill(
                label = "PREPARING WORKSPACE",
                dotColor = NexoraThemeExtras.colors.accentBlue,
                backgroundColor = Color.Transparent
            )
        }
    }
}
