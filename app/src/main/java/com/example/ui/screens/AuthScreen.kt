package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.ui.components.NexoraAiOrb
import com.example.ui.components.NexoraAsyncBanner
import com.example.ui.components.NexoraCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.NexoraThemeExtras

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    firebaseConfigured: Boolean = true,
    onContinueOffline: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val entranceAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        entranceAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .alpha(entranceAlpha.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            StatusPill(
                label = "NEXORA AI · SECURE ACCESS",
                dotColor = NexoraThemeExtras.colors.accentBlue
            )

            Box(contentAlignment = Alignment.Center) {
                NexoraAiOrb(size = 116.dp, subtle = true)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, NexoraThemeExtras.colors.cardBorder),
                    modifier = Modifier.size(46.dp)
                ) {
                    NexoraAsyncBanner(
                        drawableRes = R.drawable.ic_nexora_logo,
                        contentDescription = "NEXORA AI emblem",
                        height = 46.dp,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Welcome to NEXORA AI",
                    style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = (-0.4).sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Your refined workspace for AI chat, study mastery, code labs, and creator studio — synced securely with Google Sign-In.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NexoraThemeExtras.colors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }

            NexoraCard(contentPadding = 16.dp) {
                AuthFeatureRow(
                    icon = Icons.Outlined.CloudDone,
                    title = "Private Cloud Sync",
                    subtitle = "Per-user isolated Firestore collections"
                )
                Spacer(modifier = Modifier.height(12.dp))
                AuthFeatureRow(
                    icon = Icons.Outlined.Sync,
                    title = "Continuous Workspace",
                    subtitle = "Conversations, notes, study chapters & drafts stay in sync"
                )
                Spacer(modifier = Modifier.height(12.dp))
                AuthFeatureRow(
                    icon = Icons.Outlined.Lock,
                    title = "Zero Hardcoded Keys",
                    subtitle = "Protected by Google Credential Manager & security rules"
                )
            }

            if (!firebaseConfigured && onContinueOffline != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, NexoraThemeExtras.colors.cardBorder)
                ) {
                    Text(
                        text = "Cloud Sync is not configured in this build (google-services.json omitted). Every tool, Study Master, Creator Studio, and AI provider setup works right now in Local Workspace.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoraThemeExtras.colors.textSecondary,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Button(
                    onClick = onContinueOffline,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("continue_offline_button")
                ) {
                    Text("Continue in Local Workspace", style = MaterialTheme.typography.titleMedium)
                }
            } else {
                val activeBannerMessage = errorMessage ?: if (!firebaseConfigured) {
                    "Firebase config (app/google-services.json) was not included in this build. Export the APK from AI Studio or add GOOGLE_SERVICES_JSON_BASE64 in GitHub Secrets."
                } else null

                if (activeBannerMessage != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = NexoraThemeExtras.colors.danger.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, NexoraThemeExtras.colors.danger.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = activeBannerMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.danger,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                            }
                        )
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Signing in...", fontWeight = FontWeight.SemiBold)
                    } else {
                        Text("Sign in with Google", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            Text(
                text = "Built by Divyanshu Sir · NEXORA AI",
                style = MaterialTheme.typography.labelSmall,
                color = NexoraThemeExtras.colors.textMuted
            )
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = NexoraThemeExtras.colors.accentBlue.copy(alpha = 0.12f),
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = NexoraThemeExtras.colors.accentBlue,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NexoraThemeExtras.colors.textSecondary)
        }
    }
}
