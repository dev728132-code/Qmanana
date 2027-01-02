package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AiProviderConfig
import com.example.data.AiProviderOption
import com.example.data.AppLanguage
import com.example.data.NexoraUiState
import com.example.ui.components.NexoraCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.NexoraThemeExtras

@Composable
fun SettingsScreen(
    state: NexoraUiState,
    onBack: () -> Unit,
    onOpenModelManager: () -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetAiProvider: (AiProviderOption, String, String) -> Unit,
    onSaveProviderConfig: (AiProviderOption, String, String, String, Boolean) -> Unit,
    onTestProviderConnection: (AiProviderOption, String, String, String) -> Unit,
    onExportData: () -> Unit,
    onResetData: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var showResetDialog by remember { mutableStateOf(false) }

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
            Text("Settings & AI Keys", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            val activeCfg = state.providerConfigs[state.aiProvider]
            val headerBadge = when {
                state.aiProvider == AiProviderOption.NONE -> "OFF" to NexoraThemeExtras.colors.warning
                activeCfg?.lastTestedOk == true -> "VERIFIED" to NexoraThemeExtras.colors.success
                activeCfg?.lastTestedOk == false -> "ERROR" to NexoraThemeExtras.colors.danger
                else -> "UNTESTED" to NexoraThemeExtras.colors.warning
            }
            StatusPill(label = headerBadge.first, dotColor = headerBadge.second)
            Spacer(modifier = Modifier.width(8.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Model Manager Shortcut
            item {
                NexoraCard(
                    onClick = onOpenModelManager,
                    contentPadding = 14.dp,
                    modifier = Modifier.testTag("settings_model_manager_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Memory,
                            contentDescription = "Open Model Manager",
                            tint = NexoraThemeExtras.colors.accentBlue
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Model Manager & Downloads", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Inspect bundled Open Ultron archive, switch models, or download HTTPS packages",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoraThemeExtras.colors.textSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = NexoraThemeExtras.colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Live AI Provider Cards — each provider has its own independent saved credentials & endpoint link
            item {
                SectionHeader(
                    title = "AI Providers & API Links",
                    subtitle = "Each provider saves its own API key, URL link, and model independently on this device"
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (!state.connectionTestFeedback.isNullOrBlank()) {
                    val isOk = state.providerConfigs[state.aiProvider]?.lastTestedOk == true
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = (if (isOk) NexoraThemeExtras.colors.success else NexoraThemeExtras.colors.danger).copy(alpha = 0.12f),
                        border = BorderStroke(
                            1.dp,
                            (if (isOk) NexoraThemeExtras.colors.success else NexoraThemeExtras.colors.danger).copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isOk) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = if (isOk) NexoraThemeExtras.colors.success else NexoraThemeExtras.colors.danger,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = state.connectionTestFeedback,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isOk) NexoraThemeExtras.colors.success else NexoraThemeExtras.colors.danger
                            )
                        }
                    }
                }
            }

            items(AiProviderOption.entries, key = { it.id }) { option ->
                val cfg = state.providerConfigs[option] ?: AiProviderConfig(
                    baseUrl = option.defaultBaseUrl,
                    modelName = option.defaultModel
                )
                ProviderConfigCard(
                    option = option,
                    config = cfg,
                    isActive = state.aiProvider == option,
                    isTesting = state.isTestingConnection && state.aiProvider == option,
                    onActivate = { model, url -> onSetAiProvider(option, model, url) },
                    onSave = { key, url, model -> onSaveProviderConfig(option, key, url, model, true) },
                    onTest = { key, url, model -> onTestProviderConnection(option, key, url, model) }
                )
            }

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
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reduced Motion (Low-Power Orb)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Uses a static graphite/chrome orb to save battery",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoraThemeExtras.colors.textSecondary
                            )
                        }
                        Switch(
                            checked = state.reducedMotionEnabled,
                            onCheckedChange = onSetReducedMotion,
                            modifier = Modifier.testTag("settings_reduced_motion_switch")
                        )
                    }
                }
            }

            // Language
            item {
                SectionHeader(title = "Language", subtitle = "AI replies & workspace preference")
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
                                    "Study & creator workflow preference",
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
                SectionHeader(title = "Privacy & Data", subtitle = "On-device key vault & workspace export")
                Spacer(modifier = Modifier.height(8.dp))
                NexoraCard(contentPadding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Security, contentDescription = null, tint = NexoraThemeExtras.colors.success)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            "Your personal API keys and tokens stay strictly on this device and are never uploaded to Firestore or third-party servers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(onClick = onExportData, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Workspace Data (JSON)")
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
                        Text("Clear All Local Data & Keys")
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                NexoraCard(contentPadding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = NexoraThemeExtras.colors.accentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("About NEXORA AI & Developer", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        com.example.ai.NexoraAiService.DEVELOPER_IDENTITY_RESPONSE,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                NexoraCard(contentPadding = 14.dp) {
                    Text("Open-Source Credits & Notice", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Companion routing, provider disclaimers (NVIDIA Nemotron / OpenRouter :free / Ollama LAN), and voice UX patterns are inspired by Open Ultron (Copyright 2026 Nitish, Apache License 2.0), a derivative of OpenJarvis (Stanford University Hazy Research & Scaling Intelligence Lab, arXiv:2605.17172, Apache License 2.0). Not affiliated with or endorsed by OpenJarvis or Stanford University.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoraThemeExtras.colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "All AI replies come from the provider you configure — this app is not a newly trained standalone LLM.",
                        style = MaterialTheme.typography.labelSmall,
                        color = NexoraThemeExtras.colors.textMuted
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Local Workspace?") },
            text = { Text("This deletes saved tasks, notes, scripts, conversations, API keys, and resets preferences to defaults.") },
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

@Composable
private fun ProviderConfigCard(
    option: AiProviderOption,
    config: AiProviderConfig,
    isActive: Boolean,
    isTesting: Boolean,
    onActivate: (model: String, url: String) -> Unit,
    onSave: (key: String, url: String, model: String) -> Unit,
    onTest: (key: String, url: String, model: String) -> Unit
) {
    var expanded by remember(isActive) { mutableStateOf(isActive) }
    var apiKeyDraft by remember(option, config.apiKey) { mutableStateOf(config.apiKey) }
    var baseUrlDraft by remember(option, config.baseUrl) {
        mutableStateOf(config.baseUrl.ifBlank { option.defaultBaseUrl })
    }
    var modelDraft by remember(option, config.modelName) {
        mutableStateOf(config.modelName.ifBlank { option.defaultModel })
    }
    var showKey by remember { mutableStateOf(false) }

    NexoraCard(
        borderColor = if (isActive) NexoraThemeExtras.colors.accentBlue else NexoraThemeExtras.colors.cardBorderSubtle,
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = isActive,
                onClick = {
                    expanded = true
                    onActivate(modelDraft, baseUrlDraft)
                },
                modifier = Modifier.testTag("provider_radio_${option.id}")
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(option.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                    val (pillText, pillColor) = when {
                        option == AiProviderOption.NONE -> "OFF" to NexoraThemeExtras.colors.textMuted
                        config.lastTestedOk == true -> "VERIFIED" to NexoraThemeExtras.colors.success
                        config.lastTestedOk == false -> "ERROR" to NexoraThemeExtras.colors.danger
                        isActive -> "UNTESTED" to NexoraThemeExtras.colors.warning
                        else -> option.stageTag.uppercase() to NexoraThemeExtras.colors.accentBlue
                    }
                    StatusPill(label = pillText, dotColor = pillColor)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    option.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = NexoraThemeExtras.colors.textSecondary
                )
            }
        }

        AnimatedVisibility(visible = expanded && option != AiProviderOption.NONE) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (option) {
                    AiProviderOption.GEMINI_AI_LOGIC -> {
                        Text(
                            "Primary: gemini-4-hydrogen (Thinking LOW) · Failover: gemini-3.5-flash-lite · Image: gemini-nano-banana-2.1",
                            style = MaterialTheme.typography.labelSmall,
                            color = NexoraThemeExtras.colors.accentCyan
                        )
                    }

                    AiProviderOption.GEMINI_API_KEY -> {
                        OutlinedTextField(
                            value = apiKeyDraft,
                            onValueChange = { apiKeyDraft = it },
                            label = { Text("Google Gemini API Key") },
                            placeholder = { Text("AIza...") },
                            singleLine = true,
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gemini_key_input")
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash")) { preset ->
                                FilterChip(
                                    selected = modelDraft == preset,
                                    onClick = { modelDraft = preset },
                                    label = { Text(preset) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = modelDraft,
                            onValueChange = { modelDraft = it },
                            label = { Text("Gemini Model ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    AiProviderOption.OPENAI_COMPATIBLE -> {
                        Text(
                            "Quick Link Presets:",
                            style = MaterialTheme.typography.labelSmall,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val presets = listOf(
                                Triple("NVIDIA Nemotron", "https://integrate.api.nvidia.com/v1", "nvidia/llama-3.1-nemotron-70b-instruct"),
                                Triple("OpenRouter :free", "https://openrouter.ai/api/v1", "meta-llama/llama-3.3-70b-instruct:free"),
                                Triple("Groq", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile"),
                                Triple("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
                                Triple("DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat")
                            )
                            items(presets) { (name, url, mdl) ->
                                FilterChip(
                                    selected = baseUrlDraft.trimEnd('/') == url && modelDraft == mdl,
                                    onClick = {
                                        baseUrlDraft = url
                                        modelDraft = mdl
                                    },
                                    label = { Text(name) }
                                )
                            }
                        }
                        Text(
                            "Free tiers (NVIDIA Nemotron / OpenRouter :free) are rate-limited and provider-dependent — never unlimited. Keep keys personal.",
                            style = MaterialTheme.typography.labelSmall,
                            color = NexoraThemeExtras.colors.textMuted
                        )
                        OutlinedTextField(
                            value = baseUrlDraft,
                            onValueChange = { baseUrlDraft = it },
                            label = { Text("API Endpoint Link (Base URL)") },
                            placeholder = { Text("https://integrate.api.nvidia.com/v1") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("openai_url_input")
                        )
                        if (com.example.data.AiEndpointRules.isLoopbackUrl(baseUrlDraft)) {
                            Text(
                                "Warning: 127.0.0.1/localhost points to this phone, not your PC. Use your PC's LAN IP or an HTTPS cloud endpoint.",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraThemeExtras.colors.danger
                            )
                        } else if (com.example.data.AiEndpointRules.isCleartextHttp(baseUrlDraft)) {
                            Text(
                                "Warning: Unencrypted HTTP URL — prefer HTTPS for remote servers.",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraThemeExtras.colors.warning
                            )
                        }
                        OutlinedTextField(
                            value = apiKeyDraft,
                            onValueChange = { apiKeyDraft = it },
                            label = { Text("API Key / Bearer Token") },
                            placeholder = { Text("sk-... / gsk_... / sk-or-...") },
                            singleLine = true,
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("openai_key_input")
                        )
                        OutlinedTextField(
                            value = modelDraft,
                            onValueChange = { modelDraft = it },
                            label = { Text("Model ID") },
                            placeholder = { Text("gpt-4o-mini") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("openai_model_input")
                        )
                    }

                    AiProviderOption.LOCAL_OLLAMA -> {
                        OutlinedTextField(
                            value = baseUrlDraft,
                            onValueChange = { baseUrlDraft = it },
                            label = { Text("Ollama / Tunnel Endpoint Link") },
                            placeholder = { Text("http://192.168.1.25:11434 or https://...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ollama_url_input")
                        )
                        if (com.example.data.AiEndpointRules.isLoopbackUrl(baseUrlDraft)) {
                            Text(
                                "Warning: 127.0.0.1/localhost points to this phone, not your PC. Use your PC's LAN IP (with OLLAMA_HOST=0.0.0.0) or an HTTPS tunnel.",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraThemeExtras.colors.danger
                            )
                        } else if (com.example.data.AiEndpointRules.isCleartextHttp(baseUrlDraft)) {
                            Text(
                                "Note: Cleartext HTTP is only recommended on your private home Wi-Fi LAN. Use HTTPS for remote tunnels.",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraThemeExtras.colors.warning
                            )
                        }
                        OutlinedTextField(
                            value = modelDraft,
                            onValueChange = { modelDraft = it },
                            label = { Text("Model Name") },
                            placeholder = { Text("qwen3.5:2b / llama3.2") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = apiKeyDraft,
                            onValueChange = { apiKeyDraft = it },
                            label = { Text("Optional Bearer Token") },
                            singleLine = true,
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = "Toggle token visibility"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    AiProviderOption.NONE -> Unit
                }

                if (config.lastTestMessage.isNotBlank()) {
                    Text(
                        text = config.lastTestMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (config.lastTestedOk == true) NexoraThemeExtras.colors.success else NexoraThemeExtras.colors.danger
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (option != AiProviderOption.GEMINI_AI_LOGIC) {
                        Button(
                            onClick = { onSave(apiKeyDraft, baseUrlDraft, modelDraft) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_provider_${option.id}")
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save & Use")
                        }
                    } else {
                        Button(
                            onClick = { onActivate(option.defaultModel, "") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("activate_provider_${option.id}")
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isActive) "Active" else "Use Built-in")
                        }
                    }

                    OutlinedButton(
                        onClick = { onTest(apiKeyDraft, baseUrlDraft, modelDraft) },
                        enabled = !isTesting,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_provider_${option.id}")
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Testing...")
                        } else {
                            Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test Live")
                        }
                    }
                }
            }
        }
    }
}
