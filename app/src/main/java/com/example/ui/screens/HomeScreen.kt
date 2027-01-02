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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AiProviderGateway
import com.example.data.AiProviderStatus
import com.example.data.NexoraTab
import com.example.data.NexoraUiState
import com.example.data.OrbMotionState
import com.example.data.SearchableTool
import com.example.data.StudyCurriculum
import com.example.ui.components.NexoraAiOrb
import com.example.ui.components.NexoraAsyncBanner
import com.example.ui.components.NexoraCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.NexoraThemeExtras
import java.util.Calendar

private data class HomeCapabilityItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accentKey: String,
    val tag: String,
    val onClick: () -> Unit
)

@Composable
fun HomeScreen(
    state: NexoraUiState,
    gateway: AiProviderGateway,
    searchableTools: List<SearchableTool>,
    onSearchChange: (String) -> Unit,
    onNavigate: (NexoraTab, Int?) -> Unit,
    onQuickAsk: (String) -> Unit,
    onOpenConversation: (String) -> Unit,
    onOpenModelManager: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTask: (String) -> Unit,
    onRunAutomation: (String) -> Unit,
    onClearAutomationReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAutomateDialog by remember { mutableStateOf(false) }
    var goalInput by remember { mutableStateOf("") }
    var quickAskText by remember { mutableStateOf("") }

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val filteredTools = remember(state.searchQuery, searchableTools) {
        val q = state.searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else searchableTools.filter {
            it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
        }
    }

    val totalChapters = StudyCurriculum.allChapters.size
    val completedCount = state.completedChapterIds.size
    val studyProgress = if (totalChapters > 0) completedCount.toFloat() / totalChapters else 0f
    val pendingTasks = state.tasks.filterNot { it.isDone }

    val aiStatus = remember(state.aiProvider, state.selectedModelLabel, state.providerConfigs, state.localEndpointUrl) {
        gateway.getStatus(state.aiProvider, state.selectedModelLabel, state.providerConfigs, state.localEndpointUrl)
    }
    val (statusLabel, statusDot) = when (aiStatus) {
        is AiProviderStatus.Verified -> {
            val scopeTag = if (aiStatus.isLocal) "LAN" else "CLOUD"
            "READY · $scopeTag" to NexoraThemeExtras.colors.success
        }
        is AiProviderStatus.ConfiguredUntested -> {
            val scopeTag = if (aiStatus.isLocal) "LAN" else "CLOUD"
            "UNTESTED · $scopeTag" to NexoraThemeExtras.colors.warning
        }
        is AiProviderStatus.Failed -> "ERROR · CHECK MODELS" to NexoraThemeExtras.colors.danger
        is AiProviderStatus.Disconnected -> "SETUP AI MODEL" to NexoraThemeExtras.colors.warning
    }

    val capabilities = remember(state.isAutomating) {
        listOf(
            HomeCapabilityItem(
                id = "cap_image",
                title = "Image Gen",
                subtitle = "Create art & visuals",
                icon = Icons.Outlined.Image,
                accentKey = "blue",
                tag = "cap_image_gen",
                onClick = { onNavigate(NexoraTab.TOOLS, 2) }
            ),
            HomeCapabilityItem(
                id = "cap_video",
                title = "Video Studio",
                subtitle = "Scripts & YouTube",
                icon = Icons.Outlined.VideoLibrary,
                accentKey = "silver",
                tag = "cap_video_studio",
                onClick = { onNavigate(NexoraTab.STUDIO, 0) }
            ),
            HomeCapabilityItem(
                id = "cap_code",
                title = "Code Assistant",
                subtitle = "Build & preview HTML",
                icon = Icons.Outlined.Code,
                accentKey = "cyan",
                tag = "cap_code_assistant",
                onClick = { onNavigate(NexoraTab.TOOLS, 1) }
            ),
            HomeCapabilityItem(
                id = "cap_docs",
                title = "Document AI",
                subtitle = "Analyze PDFs & files",
                icon = Icons.Outlined.Description,
                accentKey = "slate",
                tag = "cap_doc_assistant",
                onClick = { onNavigate(NexoraTab.AI, null) }
            ),
            HomeCapabilityItem(
                id = "cap_voice",
                title = "Voice Mode",
                subtitle = "Speak & listen live",
                icon = Icons.Outlined.Mic,
                accentKey = "blue",
                tag = "cap_voice_assistant",
                onClick = { onNavigate(NexoraTab.AI, null) }
            ),
            HomeCapabilityItem(
                id = "cap_agents",
                title = "AI Agents",
                subtitle = "Auto-plan workspace",
                icon = Icons.Outlined.SmartToy,
                accentKey = "cyan",
                tag = "cap_ai_agents",
                onClick = { if (!state.isAutomating) showAutomateDialog = true }
            ),
            HomeCapabilityItem(
                id = "cap_models",
                title = "Model Manager",
                subtitle = "Catalog & downloads",
                icon = Icons.Outlined.Memory,
                accentKey = "silver",
                tag = "cap_model_manager",
                onClick = onOpenModelManager
            ),
            HomeCapabilityItem(
                id = "cap_study",
                title = "Study Master",
                subtitle = "CBSE tutor & quizzes",
                icon = Icons.Outlined.School,
                accentKey = "blue",
                tag = "cap_study_master",
                onClick = { onNavigate(NexoraTab.STUDY, 0) }
            )
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header with Profile & Settings
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, NexoraThemeExtras.colors.cardBorder),
                        modifier = Modifier.size(40.dp)
                    ) {
                        NexoraAsyncBanner(
                            drawableRes = R.drawable.ic_nexora_logo,
                            contentDescription = "NEXORA AI brand logo",
                            height = 40.dp,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "NEXORA AI",
                            style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 0.8.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1
                        )
                        StatusPill(
                            label = statusLabel,
                            dotColor = statusDot,
                            backgroundColor = Color.Transparent
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, NexoraThemeExtras.colors.cardBorder),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onNavigate(NexoraTab.PROFILE, null) }
                            .testTag("home_profile_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = state.profile.displayName.take(1).uppercase().ifBlank { "E" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Open Settings",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        // Welcome & Hero Assistant Card
        item {
            val shape = RoundedCornerShape(24.dp)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .clickable { onNavigate(NexoraTab.AI, null) }
                    .testTag("home_ai_hero_card"),
                shape = shape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, NexoraThemeExtras.colors.cardBorder)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    NexoraAsyncBanner(
                        drawableRes = R.drawable.img_nexora_hero,
                        contentDescription = "NEXORA ambient background",
                        height = 172.dp
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFF0A0D12).copy(alpha = 0.94f),
                                        Color(0xFF0A0D12).copy(alpha = 0.78f),
                                        Color(0xFF0A0D12).copy(alpha = 0.34f)
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$greeting, ${state.profile.displayName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFB8C3D2),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "What would you like to build today?",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFFF3F6FA)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Launch AI Assistant",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF8AB4F8)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                    contentDescription = null,
                                    tint = Color(0xFF8AB4F8),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = state.selectedModelLabel.ifBlank { state.aiProvider.label },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF98A3B3),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        NexoraAiOrb(
                            size = 76.dp,
                            subtle = true,
                            orbState = when {
                                aiStatus is AiProviderStatus.Failed -> OrbMotionState.ERROR
                                state.isAiStreaming -> OrbMotionState.THINKING
                                else -> OrbMotionState.IDLE
                            },
                            reducedMotion = state.reducedMotionEnabled
                        )
                    }
                }
            }
        }

        // Intelligent AI Quick Ask Bar
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, NexoraThemeExtras.colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = NexoraThemeExtras.colors.accentBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedTextField(
                        value = quickAskText,
                        onValueChange = { quickAskText = it },
                        placeholder = {
                            Text(
                                "Ask Nexora AI anything...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NexoraThemeExtras.colors.textMuted
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                val trimmed = quickAskText.trim()
                                if (trimmed.isNotEmpty()) {
                                    onQuickAsk(trimmed)
                                    quickAskText = ""
                                }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_quick_ask_input")
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (quickAskText.isNotBlank()) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = quickAskText.isNotBlank()) {
                                val trimmed = quickAskText.trim()
                                if (trimmed.isNotEmpty()) {
                                    onQuickAsk(trimmed)
                                    quickAskText = ""
                                }
                            }
                            .testTag("home_quick_ask_send")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = "Send prompt to AI Chat",
                                tint = if (quickAskText.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                                else NexoraThemeExtras.colors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Recently Used Quick Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    QuickActionPill(
                        label = "New Chat",
                        icon = Icons.Outlined.ChatBubbleOutline,
                        onClick = { onNavigate(NexoraTab.AI, null) }
                    )
                }
                item {
                    QuickActionPill(
                        label = "Models",
                        icon = Icons.Outlined.Memory,
                        onClick = onOpenModelManager
                    )
                }
                item {
                    QuickActionPill(
                        label = "Automate",
                        icon = Icons.Outlined.AutoFixHigh,
                        onClick = { if (!state.isAutomating) showAutomateDialog = true }
                    )
                }
                item {
                    QuickActionPill(
                        label = "Dev Lab",
                        icon = Icons.Outlined.Code,
                        onClick = { onNavigate(NexoraTab.TOOLS, 1) }
                    )
                }
                item {
                    QuickActionPill(
                        label = "Studio",
                        icon = Icons.Outlined.VideoLibrary,
                        onClick = { onNavigate(NexoraTab.STUDIO, 0) }
                    )
                }
            }
        }

        // AI Capabilities Bento Grid (2 columns x 4 rows)
        item {
            SectionHeader(
                title = "AI Capabilities",
                subtitle = "Specialized workspaces inside NEXORA AI"
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                capabilities.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { item ->
                            val accent = when (item.accentKey) {
                                "cyan" -> NexoraThemeExtras.colors.accentCyan
                                "silver" -> NexoraThemeExtras.colors.textSecondary
                                "slate" -> NexoraThemeExtras.colors.accentViolet
                                else -> NexoraThemeExtras.colors.accentBlue
                            }
                            CapabilityCard(
                                title = item.title,
                                subtitle = item.subtitle,
                                icon = item.icon,
                                accent = accent,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(item.tag),
                                onClick = item.onClick
                            )
                        }
                    }
                }
            }
        }

        // Model Management Shortcut Card
        item {
            NexoraCard(
                onClick = onOpenModelManager,
                contentPadding = 14.dp,
                modifier = Modifier.testTag("home_model_manager_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NexoraThemeExtras.colors.accentBlue.copy(alpha = 0.12f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Memory,
                                contentDescription = "Model Manager",
                                tint = NexoraThemeExtras.colors.accentBlue,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Model Manager",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${state.aiProvider.stageTag} · ${state.selectedModelLabel.ifBlank { state.aiProvider.defaultModel }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = NexoraThemeExtras.colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Workspace Search
        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_search_input"),
                placeholder = { Text("Search tools, Study Master, scripts, labs...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Search tools"
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = NexoraThemeExtras.colors.cardBorder,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        }

        if (state.searchQuery.isNotBlank()) {
            if (filteredTools.isEmpty()) {
                item {
                    NexoraCard {
                        Text(
                            text = "No matching modules for \"${state.searchQuery}\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                }
            } else {
                items(filteredTools, key = { it.id }) { tool ->
                    NexoraCard(
                        onClick = {
                            onSearchChange("")
                            onNavigate(tool.targetTab, tool.targetSubTab)
                        },
                        contentPadding = 14.dp
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tool.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    tool.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexoraThemeExtras.colors.textSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = "Open ${tool.title}",
                                tint = NexoraThemeExtras.colors.accentBlue
                            )
                        }
                    }
                }
            }
        }

        // Automation status card (only shown when automating or report exists)
        if (state.isAutomating || state.lastAutomationReport != null) {
            item {
                NexoraCard(
                    borderColor = NexoraThemeExtras.colors.accentBlue.copy(alpha = 0.4f),
                    contentPadding = 14.dp
                ) {
                    if (state.isAutomating) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                "AI Agents are planning your tasks, schedule & creator ideas...",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    state.lastAutomationReport?.let { report ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(report.summary, style = MaterialTheme.typography.bodySmall)
                                val summaryCounts = buildList {
                                    if (report.createdTasks > 0) add("${report.createdTasks} tasks")
                                    if (report.createdNotes > 0) add("${report.createdNotes} notes")
                                    if (report.createdSlots > 0) add("${report.createdSlots} slots")
                                    if (report.createdIdeas > 0) add("${report.createdIdeas} ideas")
                                    if (report.createdScripts > 0) add("${report.createdScripts} scripts")
                                }.joinToString(" · ")
                                if (summaryCounts.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Added: $summaryCounts",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexoraThemeExtras.colors.success
                                    )
                                }
                            }
                            TextButton(onClick = onClearAutomationReport) { Text("Dismiss") }
                        }
                    }
                }
            }
        }

        // Recent Conversations
        item {
            SectionHeader(
                title = "Recent Conversations",
                subtitle = "${state.conversations.size} saved chats",
                actionLabel = "Open AI",
                onAction = { onNavigate(NexoraTab.AI, null) }
            )
            Spacer(modifier = Modifier.height(10.dp))
            NexoraCard(contentPadding = 10.dp) {
                if (state.conversations.isEmpty()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("No conversations yet", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            "Type a question in the bar above to start your first conversation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        state.conversations.take(4).forEach { convo ->
                            val preview = convo.messages.lastOrNull()?.text
                                ?.replace(Regex("[#*`]+"), "")
                                ?.trim()
                                .orEmpty()
                                .ifBlank { "Empty conversation" }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenConversation(convo.id) }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = NexoraThemeExtras.colors.accentBlue.copy(alpha = 0.12f),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.ChatBubbleOutline,
                                            contentDescription = null,
                                            tint = NexoraThemeExtras.colors.accentBlue,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = convo.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = preview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NexoraThemeExtras.colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = convo.updatedAt,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexoraThemeExtras.colors.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // Study Progress
        item {
            NexoraCard(
                onClick = { onNavigate(NexoraTab.STUDY, 0) },
                modifier = Modifier.testTag("home_study_progress_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Study Progress", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Class ${state.selectedClassLevel} · ${state.selectedSubject}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                    Text(
                        text = "$completedCount / $totalChapters",
                        style = MaterialTheme.typography.labelLarge,
                        color = NexoraThemeExtras.colors.accentBlue
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { studyProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape),
                    color = NexoraThemeExtras.colors.accentBlue,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
            }
        }

        // Today's Tasks
        item {
            SectionHeader(
                title = "Today's Tasks",
                subtitle = "${pendingTasks.size} remaining · ${state.tasks.count { it.isDone }} completed",
                actionLabel = "Manage",
                onAction = { onNavigate(NexoraTab.TOOLS, 0) }
            )
            Spacer(modifier = Modifier.height(10.dp))
            NexoraCard(contentPadding = 10.dp) {
                if (state.tasks.isEmpty()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("All clear", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Add tasks manually or launch AI Agents to generate a plan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                } else {
                    state.tasks.take(4).forEach { task ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onToggleTask(task.id) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (task.isDone) Icons.Outlined.CheckCircle
                                else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = if (task.isDone) "Mark incomplete" else "Mark complete",
                                tint = if (task.isDone) NexoraThemeExtras.colors.success
                                else NexoraThemeExtras.colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (task.isDone) NexoraThemeExtras.colors.textMuted
                                    else MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${task.category} · ${task.priority.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexoraThemeExtras.colors.textMuted
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showAutomateDialog) {
        AlertDialog(
            onDismissRequest = { showAutomateDialog = false },
            title = { Text("AI Workspace Automation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Describe a goal and NEXORA AI will generate Tasks, Study Slots, Notes, and Creator Ideas automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoraThemeExtras.colors.textSecondary
                    )
                    OutlinedTextField(
                        value = goalInput,
                        onValueChange = { goalInput = it },
                        label = { Text("Goal or Weekly Plan") },
                        placeholder = { Text("e.g., Master Trigonometry & plan 2 Shorts") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = goalInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onRunAutomation(trimmed)
                            goalInput = ""
                            showAutomateDialog = false
                        }
                    },
                    enabled = goalInput.isNotBlank()
                ) {
                    Text("Run Automation")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutomateDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, NexoraThemeExtras.colors.cardBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NexoraThemeExtras.colors.accentBlue,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CapabilityCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    NexoraCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(accent.copy(alpha = 0.12f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = NexoraThemeExtras.colors.textMuted,
                modifier = Modifier.size(14.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = NexoraThemeExtras.colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
