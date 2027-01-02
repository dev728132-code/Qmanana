package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.NexoraUiState
import com.example.ui.components.NexoraCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.NexoraThemeExtras

@Composable
fun ProfileScreen(
    state: NexoraUiState,
    onUpdateProfile: (String, String) -> Unit,
    onOpenModelManager: () -> Unit,
    onOpenSettings: () -> Unit,
    onExportData: () -> Unit,
    onSignOut: () -> Unit,
    isOfflineMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showEditDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Profile", style = MaterialTheme.typography.headlineMedium)
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("profile_settings_button")
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Open Settings")
                }
            }
        }

        item {
            NexoraCard(contentPadding = 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary
                                    )
                                ),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = "Profile avatar",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.profile.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = state.profile.roleLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.accentBlue
                        )
                        Text(
                            text = state.profile.email.ifBlank { "Google Account Connected" },
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textMuted
                        )
                    }
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit profile")
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        label = if (isOfflineMode) "LOCAL WORKSPACE" else "CLOUD SYNCED",
                        dotColor = if (isOfflineMode) NexoraThemeExtras.colors.accentBlue else NexoraThemeExtras.colors.success
                    )
                    StatusPill(label = state.language.shortCode, dotColor = NexoraThemeExtras.colors.accentViolet)
                }
            }
        }

        item {
            SectionHeader(
                title = if (isOfflineMode) "Local Workspace" else "Synced Workspace",
                subtitle = if (isOfflineMode) "Saved on this device via LocalStore" else "Live counts from your private Firestore database"
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("Tasks", state.tasks.size.toString(), Modifier.weight(1f))
                MetricTile("Notes", state.notes.size.toString(), Modifier.weight(1f))
                MetricTile("Scripts", state.creatorScripts.size.toString(), Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("Chats", state.conversations.size.toString(), Modifier.weight(1f))
                MetricTile("Chapters", state.completedChapterIds.size.toString(), Modifier.weight(1f))
                MetricTile("Goals", state.goals.size.toString(), Modifier.weight(1f))
            }
        }

        item {
            SectionHeader(title = "NEXORA Roadmap", subtitle = "Honest phased implementation status")
            Spacer(modifier = Modifier.height(10.dp))
            NexoraCard(contentPadding = 14.dp) {
                RoadmapRow("Stage 1 · Foundation & Design System", "Complete", completed = true)
                RoadmapRow("Stage 2 · Google Auth & Cloud Firestore Sync", "Complete", completed = true)
                RoadmapRow("Stage 3 · YouTube OAuth & Upload Pipeline", "Complete", completed = true)
                RoadmapRow("Stage 4 · Live AI, Voice, Files & Automation", "Active now", completed = true)
            }
        }

        item {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val firebaseReady = remember(ctx) { com.google.firebase.FirebaseApp.getApps(ctx).isNotEmpty() }
            NexoraCard(contentPadding = 14.dp) {
                Text("Diagnostics & Open-Source Attribution", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Firebase config bundled: ${if (firebaseReady) "Yes" else "No (local/API-key mode)"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (firebaseReady) NexoraThemeExtras.colors.success else NexoraThemeExtras.colors.warning
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Open Ultron & OpenJarvis (Apache-2.0, arXiv:2605.17172) attribution preserved in Settings → Open-Source Credits.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexoraThemeExtras.colors.textSecondary
                )
            }
        }

        item {
            NexoraCard(
                onClick = onOpenModelManager,
                contentPadding = 14.dp,
                modifier = Modifier.testTag("profile_model_manager_card")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Memory, contentDescription = null, tint = NexoraThemeExtras.colors.accentBlue)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Model Manager", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Active: ${state.selectedModelLabel.ifBlank { state.aiProvider.defaultModel }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = NexoraThemeExtras.colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        item {
            NexoraCard(onClick = onOpenSettings, contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Settings, contentDescription = null, tint = NexoraThemeExtras.colors.accentBlue)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Settings & AI Providers", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Theme, language, privacy, provider config & data reset",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = NexoraThemeExtras.colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onExportData, modifier = Modifier.weight(1f)) {
                    Text("Export JSON")
                }
                Button(onClick = onOpenSettings, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preferences")
                }
            }
        }

        item {
            Button(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_sign_out_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NexoraThemeExtras.colors.danger.copy(alpha = 0.14f),
                    contentColor = NexoraThemeExtras.colors.danger
                )
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isOfflineMode) "Exit Local Workspace" else "Sign Out")
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(state.profile.displayName) }
        var role by remember { mutableStateOf(state.profile.roleLabel) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display name") }, singleLine = true)
                    OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("Focus role") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { onUpdateProfile(name, role); showEditDialog = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    NexoraCard(modifier = modifier, contentPadding = 12.dp) {
        Text(value, style = MaterialTheme.typography.headlineMedium)
        Text(label, style = MaterialTheme.typography.labelMedium, color = NexoraThemeExtras.colors.textSecondary)
    }
}

@Composable
private fun RoadmapRow(title: String, status: String, completed: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (completed) NexoraThemeExtras.colors.success else NexoraThemeExtras.colors.textMuted,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(
            status,
            style = MaterialTheme.typography.labelSmall,
            color = if (completed) NexoraThemeExtras.colors.success else NexoraThemeExtras.colors.textMuted
        )
    }
}
