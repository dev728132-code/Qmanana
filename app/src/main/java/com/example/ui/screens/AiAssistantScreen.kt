package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiProviderGateway
import com.example.data.AiProviderStatus
import com.example.data.AppLanguage
import com.example.data.ChatConversation
import com.example.data.NexoraUiState
import com.example.ui.components.DisconnectedBanner
import com.example.ui.components.NexoraAiOrb
import com.example.ui.components.NexoraCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.NexoraThemeExtras

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(
    state: NexoraUiState,
    gateway: AiProviderGateway,
    onNewChat: () -> Unit,
    onSelectChat: (String) -> Unit,
    onRenameChat: (String, String) -> Unit,
    onDeleteChat: (String) -> Unit,
    onSendPrompt: (String) -> Unit,
    onChangeLanguage: (AppLanguage) -> Unit,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var promptText by remember { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showSetupDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ChatConversation?>(null) }
    var renameInput by remember { mutableStateOf("") }

    val providerStatus = remember(state.aiProvider, state.selectedModelLabel) {
        gateway.getStatus(state.aiProvider, state.selectedModelLabel)
    }
    val activeConvo = state.conversations.firstOrNull { it.id == state.activeConversationId }

    val starterPrompts = remember(state.language) {
        when (state.language) {
            AppLanguage.HINDI -> listOf(
                "द्विघात समीकरण को सरल भाषा में समझाएं",
                "YouTube Short के लिए 3 आइडिया लिखें",
                "आज का 2 घंटे का स्टडी प्लान बनाएं"
            )
            AppLanguage.HINGLISH -> listOf(
                "Quadratic equations simple Hinglish mein samjhao",
                "Ek tech Short ke liye catchy hook likho",
                "Class 10 Science revision plan banao"
            )
            AppLanguage.ENGLISH -> listOf(
                "Explain Ohm's Law step by step with an example",
                "Outline a 60-second educational YouTube Short",
                "Review my HTML card layout for accessibility"
            )
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.5.dp, NexoraThemeExtras.colors.cardBorderSubtle)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showHistorySheet = true },
                        modifier = Modifier.testTag("ai_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = "Conversation history"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeConvo?.title ?: "AI Assistant",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusPill(
                                label = if (providerStatus is AiProviderStatus.Ready) "CONNECTED" else "DISCONNECTED",
                                dotColor = if (providerStatus is AiProviderStatus.Ready)
                                    NexoraThemeExtras.colors.success else NexoraThemeExtras.colors.warning
                            )
                            Text(
                                text = state.language.shortCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraThemeExtras.colors.textMuted
                            )
                        }
                    }
                    IconButton(
                        onClick = onNewChat,
                        modifier = Modifier.testTag("ai_new_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddComment,
                            contentDescription = "New conversation"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppLanguage.entries) { lang ->
                        FilterChip(
                            selected = state.language == lang,
                            onClick = { onChangeLanguage(lang) },
                            label = { Text(lang.shortCode, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showSetupDialog = true },
                            label = {
                                Text(
                                    "Model: ${state.aiProvider.label.take(18)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }
            }
        }

        // Chat Feed
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (providerStatus is AiProviderStatus.Disconnected) {
                item {
                    DisconnectedBanner(
                        title = "No AI provider connected",
                        body = providerStatus.reason,
                        actionLabel = "Setup guide",
                        onAction = { showSetupDialog = true }
                    )
                }
            }

            if (activeConvo == null || activeConvo.messages.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        NexoraAiOrb(size = 86.dp)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Start a prompt draft",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Drafts save locally in your history. Live streaming responses activate once a provider is configured in Stage 4.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                }
                items(starterPrompts) { starter ->
                    NexoraCard(
                        onClick = { promptText = starter },
                        contentPadding = 14.dp
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = NexoraThemeExtras.colors.accentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = starter,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            } else {
                items(activeConvo.messages, key = { it.id }) { msg ->
                    val isUser = msg.role == "user"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            modifier = Modifier.widthIn(max = 310.dp),
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (isUser) 18.dp else 4.dp,
                                bottomEnd = if (isUser) 4.dp else 18.dp
                            ),
                            color = if (isUser) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                else NexoraThemeExtras.colors.warning.copy(alpha = 0.35f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                if (!isUser) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Outlined.CloudOff,
                                            contentDescription = null,
                                            tint = NexoraThemeExtras.colors.warning,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "System Status",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NexoraThemeExtras.colors.warning
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = msg.timestamp,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexoraThemeExtras.colors.textMuted
                                    )
                                    Row {
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(msg.text))
                                                onShowMessage("Copied to clipboard")
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.ContentCopy,
                                                contentDescription = "Copy message",
                                                modifier = Modifier.size(16.dp),
                                                tint = NexoraThemeExtras.colors.textSecondary
                                            )
                                        }
                                        if (!isUser) {
                                            IconButton(onClick = { showSetupDialog = true }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Refresh,
                                                    contentDescription = "Connect provider to regenerate",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = NexoraThemeExtras.colors.textSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.5.dp, NexoraThemeExtras.colors.cardBorderSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onShowMessage("Image vision connects in Stage 4 with a multimodal provider.") }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = "Attach image (Stage 4)",
                        tint = NexoraThemeExtras.colors.textSecondary
                    )
                }
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_prompt_input"),
                    placeholder = { Text("Save a prompt draft...") },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = NexoraThemeExtras.colors.cardBorder
                    )
                )
                IconButton(
                    onClick = { onShowMessage("Voice input connects in Stage 4.") }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = "Voice input (Stage 4)",
                        tint = NexoraThemeExtras.colors.textSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (promptText.isNotBlank()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable(enabled = promptText.isNotBlank()) {
                            onSendPrompt(promptText)
                            promptText = ""
                        }
                        .testTag("ai_send_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "Save prompt draft",
                        tint = if (promptText.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                        else NexoraThemeExtras.colors.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Conversation History", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = {
                        onNewChat()
                        showHistorySheet = false
                    }) {
                        Text("+ New")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (state.conversations.isEmpty()) {
                    Text(
                        text = "No conversations saved yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NexoraThemeExtras.colors.textSecondary,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    state.conversations.forEach { convo ->
                        val selected = convo.id == state.activeConversationId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectChat(convo.id)
                                    showHistorySheet = false
                                },
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = convo.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${convo.messages.size} items · ${convo.languageCode} · ${convo.updatedAt}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexoraThemeExtras.colors.textMuted
                                    )
                                }
                                IconButton(onClick = {
                                    renameTarget = convo
                                    renameInput = convo.title
                                }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Rename", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteChat(convo.id) }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete conversation",
                                        modifier = Modifier.size(18.dp),
                                        tint = NexoraThemeExtras.colors.danger
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showSetupDialog && providerStatus is AiProviderStatus.Disconnected) {
        AlertDialog(
            onDismissRequest = { showSetupDialog = false },
            title = { Text("Connect an AI Provider") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(providerStatus.reason, style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    providerStatus.setupSteps.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showSetupDialog = false
                    onOpenSettings()
                }) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSetupDialog = false }) { Text("Close") }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Conversation") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    label = { Text("Title") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameChat(target.id, renameInput)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }
}
