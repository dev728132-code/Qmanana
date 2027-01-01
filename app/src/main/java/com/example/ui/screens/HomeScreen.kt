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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TaskAlt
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiProviderOption
import com.example.data.NexoraTab
import com.example.data.NexoraUiState
import com.example.data.SearchableTool
import com.example.data.StudyCurriculum
import com.example.ui.components.NexoraAiOrb
import com.example.ui.components.NexoraAsyncBanner
import com.example.ui.components.NexoraCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.NexoraThemeExtras
import java.util.Calendar

@Composable
fun HomeScreen(
    state: NexoraUiState,
    searchableTools: List<SearchableTool>,
    onSearchChange: (String) -> Unit,
    onNavigate: (NexoraTab, Int?) -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTask: (String) -> Unit,
    onRunAutomation: (String) -> Unit,
    onClearAutomationReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAutomateDialog by remember { mutableStateOf(false) }
    var goalInput by remember { mutableStateOf("") }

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
    val statusLabel = if (state.aiProvider == AiProviderOption.NONE) {
        "OFFLINE WORKSPACE"
    } else {
        "${state.aiProvider.stageTag.uppercase()} · ${state.selectedModelLabel.uppercase().take(18)}"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$greeting, ${state.profile.displayName}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusPill(
                        label = statusLabel,
                        dotColor = if (state.aiProvider == AiProviderOption.NONE) NexoraThemeExtras.colors.warning else NexoraThemeExtras.colors.success
                    )
                }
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

        // Hero AI Orb Banner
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
                        height = 178.dp
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFF0A0E17).copy(alpha = 0.92f),
                                        Color(0xFF0A0E17).copy(alpha = 0.72f),
                                        Color(0xFF0A0E17).copy(alpha = 0.28f)
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NEXORA AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF93C5FD)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "One AI.\nEvery Possibility.",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFFF1F5F9)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Open Live Assistant",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF60A5FA)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                    contentDescription = null,
                                    tint = Color(0xFF60A5FA),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Provider: ${state.aiProvider.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        NexoraAiOrb(size = 82.dp, subtle = true)
                    }
                }
            }
        }

        // Quick AI Workspace Automation Card
        item {
            NexoraCard(
                onClick = { if (!state.isAutomating) showAutomateDialog = true },
                borderColor = NexoraThemeExtras.colors.accentCyan.copy(alpha = 0.45f),
                contentPadding = 14.dp,
                modifier = Modifier.testTag("home_automate_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(NexoraThemeExtras.colors.accentCyan.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.isAutomating) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.AutoFixHigh,
                                contentDescription = "Automate workspace",
                                tint = NexoraThemeExtras.colors.accentCyan
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AI Workspace Automation", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (state.isAutomating) "Creating tasks, study slots, notes & creator ideas..."
                            else "Give one goal to auto-fill Tasks, Study Schedule, Notes & Video Ideas",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = NexoraThemeExtras.colors.accentCyan
                    )
                }

                state.lastAutomationReport?.let { report ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NexoraThemeExtras.colors.success.copy(alpha = 0.10f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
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
                                    Text(
                                        text = "Added: $summaryCounts",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexoraThemeExtras.colors.success
                                    )
                                }
                            }
                            TextButton(onClick = onClearAutomationReport) { Text("OK") }
                        }
                    }
                }
            }
        }

        // Tool Search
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

        // Quick Access Modules (2x2 Grid)
        item {
            SectionHeader(title = "Workspaces", subtitle = "Jump directly into any NEXORA module")
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickModuleCard(
                    title = "AI Assistant",
                    subtitle = "Files, voice & live chat",
                    icon = Icons.Outlined.AutoAwesome,
                    accent = NexoraThemeExtras.colors.accentBlue,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shortcut_ai"),
                    onClick = { onNavigate(NexoraTab.AI, null) }
                )
                QuickModuleCard(
                    title = "Study Master",
                    subtitle = "CBSE AI Tutor & Quiz",
                    icon = Icons.Outlined.School,
                    accent = NexoraThemeExtras.colors.accentViolet,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shortcut_study"),
                    onClick = { onNavigate(NexoraTab.STUDY, 0) }
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickModuleCard(
                    title = "Creator Studio",
                    subtitle = "AI Scripts & YouTube",
                    icon = Icons.Outlined.VideoLibrary,
                    accent = NexoraThemeExtras.colors.accentCyan,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shortcut_studio"),
                    onClick = { onNavigate(NexoraTab.STUDIO, 0) }
                )
                QuickModuleCard(
                    title = "Tools & Labs",
                    subtitle = "Tasks, AI Code & Art",
                    icon = Icons.Outlined.Code,
                    accent = NexoraThemeExtras.colors.success,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shortcut_tools"),
                    onClick = { onNavigate(NexoraTab.TOOLS, 0) }
                )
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
                        text = "$completedCount / $totalChapters chapters",
                        style = MaterialTheme.typography.labelLarge,
                        color = NexoraThemeExtras.colors.accentViolet
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { studyProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = NexoraThemeExtras.colors.accentViolet,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (completedCount == 0) "Mark chapters complete in Study Master to track real progress."
                    else "Synced with your active workspace.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexoraThemeExtras.colors.textMuted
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
                        Text("No tasks yet", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Add tasks manually or use AI Workspace Automation above.",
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
                                modifier = Modifier.size(22.dp)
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
        }

        // Project Shortcuts
        item {
            SectionHeader(title = "Project Shortcuts", subtitle = "Real counts from your workspace")
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ShortcutStatChip(
                    label = "Scripts",
                    value = state.creatorScripts.size.toString(),
                    icon = Icons.Outlined.VideoLibrary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NexoraTab.STUDIO, 1) }
                )
                ShortcutStatChip(
                    label = "Notes",
                    value = state.notes.size.toString(),
                    icon = Icons.Outlined.TaskAlt,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NexoraTab.TOOLS, 0) }
                )
                ShortcutStatChip(
                    label = "Chats",
                    value = state.conversations.size.toString(),
                    icon = Icons.Outlined.AutoAwesome,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NexoraTab.AI, null) }
                )
            }
        }

        // Recent Activity
        item {
            SectionHeader(
                title = "Recent Activity",
                subtitle = "Recorded from your actions across AI, Study & Creator Studio"
            )
            Spacer(modifier = Modifier.height(10.dp))
            NexoraCard {
                if (state.activityLog.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = NexoraThemeExtras.colors.textMuted,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "No activity recorded yet. Actions across chat, notes, chapters, YouTube, and automation appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.activityLog.take(5).forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(NexoraThemeExtras.colors.accentBlue, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    if (entry.detail.isNotBlank()) {
                                        Text(
                                            text = entry.detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NexoraThemeExtras.colors.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    text = entry.timestamp,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexoraThemeExtras.colors.textMuted
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showAutomateDialog) {
        AlertDialog(
            onDismissRequest = { showAutomateDialog = false },
            title = { Text("Automate Workspace with AI") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter one goal and NEXORA AI will create tailored Tasks, Study Slots, Notes, and Creator Ideas/Scripts automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoraThemeExtras.colors.textSecondary
                    )
                    OutlinedTextField(
                        value = goalInput,
                        onValueChange = { goalInput = it },
                        label = { Text("Goal or Weekly Plan") },
                        placeholder = { Text("e.g., Crack Maths Trigonometry & launch 2 Shorts") },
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
private fun QuickModuleCard(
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
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(accent.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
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

@Composable
private fun ShortcutStatChip(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    NexoraCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = 12.dp
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = NexoraThemeExtras.colors.accentBlue,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = NexoraThemeExtras.colors.textSecondary
        )
    }
}
