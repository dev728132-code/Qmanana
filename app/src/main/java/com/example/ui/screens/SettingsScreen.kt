package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AiProviderOption
import com.example.data.AppLanguage
import com.example.data.NexoraUiState
import com.example.ui.components.DisconnectedBanner
import com.example.ui.components.NexoraCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.NexoraThemeExtras

@Composable
fun SettingsScreen(
    state: NexoraUiState,
    onBack: () -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetAiProvider: (AiProviderOption, String, String) -> Unit,
    onExportData: () -> Unit,
    onResetData: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var showResetDialog by remember { mutableStateOf(false) }
    var endpointDraft by remember(state.localEndpointUrl) { mutableStateOf(state.localEndpointUrl) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("settings_back_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text("Settings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            StatusPill(label = "STAGE 3", dotColor = NexoraThemeExtras.colors.accentBlue)
            Spacer(modifier = Modifier.width(8.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Appearance
            item {
                SectionHeader(title = "Appearance", subtitle = "Applied immediately across NEXORA AI")
                Spacer(modifier = Modifier.height(8.dp))
                NexoraCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.DarkMode, contentDescription = null, tint = NexoraThemeExtras.colors.accentViolet)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Dark Obsidian Theme", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (state.isDarkTheme) "Deep graphite active" else "Light slate active",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexoraThemeExtras.colors.textSecondary
                                )
                            }
                        }
                        Switch(
                            checked = state.isDarkTheme,
                            onCheckedChange = onSetDarkTheme,
                            modifier = Modifier.testTag("settings_theme_switch")
                        )
                    }
                }
            }

            // Language
            item {
                SectionHeader(title = "Language", subtitle = "English, Hindi, and Hinglish preference")
                Spacer(modifier = Modifier.height(8.dp))
                NexoraCard(contentPadding = 14.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = state.language == lang,
                                onClick = { onSetLanguage(lang) },
                                label = { Text(lang.shortCode) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Current: ${state.language.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoraThemeExtras.colors.textSecondary
                    )
                }
            }

            // Modular AI Provider Settings
            item {
                SectionHeader(title = "AI Provider Architecture", subtitle = "Honest free-tier compatible config")
                Spacer(modifier = Modifier.height(8.dp))
                DisconnectedBanner(
                    title = "No live AI connection yet",
                    body = "API keys are never hardcoded in the app. Choose your planned provider below; live inference activates in Stage 4."
                )
                Spacer(modifier = Modifier.height(10.dp))
                NexoraCard(contentPadding = 10.dp) {
                    AiProviderOption.entries.forEach { option ->
                        val selected = state.aiProvider == option
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSetAiProvider(option, option.label, endpointDraft) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(option.label, style = MaterialTheme.typography.titleSmall)
                                }
                                Text(
                                    option.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexoraThemeExtras.colors.textSecondary
                                )
                            }
                        }
                    }
                    if (state.aiProvider == AiProviderOption.LOCAL_OLLAMA) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = endpointDraft,
                            onValueChange = { endpointDraft = it },
                            label = { Text("Planned LAN endpoint URL (optional)") },
                            placeholder = { Text("http://192.168.1.10:11434") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = { onSetAiProvider(state.aiProvider, "Local Ollama", endpointDraft) },
                            modifier = Modifier.align(Alignment.End)
                        ) { Text("Save Endpoint Draft") }
                    }
                }
            }

            // Notifications
            item {
                NexoraCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Notifications, contentDescription = null, tint = NexoraThemeExtras.colors.accentCyan)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Reminder Notifications", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Synced preference for upcoming local reminders",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexoraThemeExtras.colors.textSecondary
                                )
                            }
                        }
                        Switch(
                            checked = state.notificationsEnabled,
                            onCheckedChange = onSetNotifications
                        )
                    }
                }
            }

            // Privacy & Data
            item {
                SectionHeader(title = "Privacy & Data", subtitle = "Per-user cloud isolation & export")
                Spacer(modifier = Modifier.height(8.dp))
                NexoraCard(contentPadding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Security, contentDescription = null, tint = NexoraThemeExtras.colors.success)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            "Zero trackers and zero hardcoded secrets. Your Firestore records are strictly isolated to your authenticated Google UID.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(onClick = onExportData, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Local Data (JSON)")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { showResetDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NexoraThemeExtras.colors.danger.copy(alpha = 0.16f),
                            contentColor = NexoraThemeExtras.colors.danger
                        )
                    ) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear All Local Data")
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Local Workspace?") },
            text = { Text("This deletes saved tasks, notes, scripts, conversations, habits, goals, and resets preferences to defaults.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NexoraThemeExtras.colors.danger)
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }
}
