package com.example.ui.screens

import android.content.Context
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CreatorIdea
import com.example.data.CreatorScript
import com.example.data.NexoraUiState
import com.example.ui.components.NexoraAsyncBanner
import com.example.ui.components.NexoraCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.screens.studio.IdeaEditorDialog
import com.example.ui.screens.studio.ScriptEditorDialog
import com.example.ui.screens.studio.YouTubeStudioTab
import com.example.ui.theme.NexoraThemeExtras
import kotlin.math.roundToInt

@Composable
fun CreatorStudioScreen(
    state: NexoraUiState,
    onSelectSubTab: (Int) -> Unit,
    onAddIdea: (String, String, String, String) -> Unit,
    onUpdateIdea: (String, String, String, String, String, String) -> Unit,
    onCycleIdeaStatus: (String) -> Unit,
    onDeleteIdea: (String) -> Unit,
    onSaveScript: (String?, String, String, String, String, String, String, String) -> Unit,
    onDeleteScript: (String) -> Unit,
    onGenerateAiIdeas: (String, String) -> Unit,
    onGenerateAiFullScript: (String, String, (CreatorScript) -> Unit) -> Unit,
    onSetYouTubeConnecting: (Boolean) -> Unit,
    onYouTubeAuthorized: (String) -> Unit,
    onConnectYouTubeWithApiKey: (String, String) -> Unit,
    onConnectYouTubeWithAccessToken: (String) -> Unit,
    onYouTubeError: (String?) -> Unit,
    onDisconnectYouTube: (Context) -> Unit,
    onApproveAndUploadVideo: (Context, Uri, String, String, String, String, Boolean) -> Unit,
    onClearUploadProgress: () -> Unit,
    onDeleteUploadRecord: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf("Ideas", "Scripts", "Calendar", "YouTube")
    var editingScript by remember { mutableStateOf<CreatorScript?>(null) }
    var showScriptDialog by remember { mutableStateOf(false) }
    var editingIdea by remember { mutableStateOf<CreatorIdea?>(null) }
    var showIdeaDialog by remember { mutableStateOf(false) }
    var showAiScriptDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(20.dp))
        ) {
            NexoraAsyncBanner(
                drawableRes = R.drawable.img_studio_banner,
                contentDescription = "Creator Studio banner",
                height = 114.dp
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF0A0D14).copy(alpha = 0.90f),
                                Color(0xFF0A0D14).copy(alpha = 0.65f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(16.dp)
            ) {
                StatusPill(
                    label = "CREATOR STUDIO · LIVE AI & YOUTUBE",
                    dotColor = NexoraThemeExtras.colors.accentCyan
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Plan, Script & Publish",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color(0xFFF1F5F9)
                )
                val ytStatus = if (state.isYouTubeConnected) "YouTube linked" else "YouTube offline"
                Text(
                    text = "${state.creatorScripts.size} scripts · ${state.creatorIdeas.size} projects · $ytStatus",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF94A3B8)
                )
            }
        }

        PrimaryTabRow(selectedTabIndex = state.activeStudioSubTab) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = state.activeStudioSubTab == idx,
                    onClick = { onSelectSubTab(idx) },
                    text = { Text(label, maxLines = 1) }
                )
            }
        }

        when (state.activeStudioSubTab) {
            0 -> IdeasTab(
                state = state,
                onOpenAdd = {
                    editingIdea = null
                    showIdeaDialog = true
                },
                onGenerateAiIdeas = onGenerateAiIdeas,
                onEdit = { idea ->
                    editingIdea = idea
                    showIdeaDialog = true
                },
                onConvertToScript = { idea ->
                    editingScript = CreatorScript(
                        id = "",
                        title = idea.title,
                        format = idea.format,
                        hook = "",
                        body = idea.notes,
                        description = "",
                        hashtags = if (idea.format == "Short") "#Shorts" else "",
                        updatedAt = ""
                    )
                    showScriptDialog = true
                },
                onCycleStatus = onCycleIdeaStatus,
                onDelete = onDeleteIdea
            )
            1 -> ScriptsTab(
                state = state,
                onNew = {
                    editingScript = null
                    showScriptDialog = true
                },
                onOpenAiScript = { showAiScriptDialog = true },
                onEdit = {
                    editingScript = it
                    showScriptDialog = true
                },
                onDelete = onDeleteScript,
                onShowMessage = onShowMessage
            )
            2 -> ContentCalendarTab(
                state = state,
                onEditIdea = { idea ->
                    editingIdea = idea
                    showIdeaDialog = true
                },
                onCycleStatus = onCycleIdeaStatus
            )
            else -> YouTubeStudioTab(
                state = state,
                onSetConnecting = onSetYouTubeConnecting,
                onYouTubeAuthorized = onYouTubeAuthorized,
                onConnectWithApiKey = onConnectYouTubeWithApiKey,
                onConnectWithAccessToken = onConnectYouTubeWithAccessToken,
                onYouTubeError = onYouTubeError,
                onDisconnectYouTube = onDisconnectYouTube,
                onApproveAndUpload = onApproveAndUploadVideo,
                onClearUploadProgress = onClearUploadProgress,
                onDeleteUploadRecord = onDeleteUploadRecord
            )
        }
    }

    if (showIdeaDialog) {
        IdeaEditorDialog(
            initial = editingIdea,
            onDismiss = { showIdeaDialog = false },
            onSave = { id, title, format, day, status, notes ->
                if (id == null) {
                    onAddIdea(title, format, day, notes)
                } else {
                    onUpdateIdea(id, title, format, day, status, notes)
                }
                showIdeaDialog = false
            }
        )
    }

    if (showAiScriptDialog) {
        var topic by remember { mutableStateOf("") }
        var format by remember { mutableStateOf("Short") }
        AlertDialog(
            onDismissRequest = { if (!state.isAssistingCreator) showAiScriptDialog = false },
            title = { Text("Write Full Script with AI") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Video topic") },
                        placeholder = { Text("e.g., 3 AI study hacks that actually work") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Short", "Long Video").forEach { f ->
                            FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onGenerateAiFullScript(topic.trim(), format) { generated ->
                            editingScript = generated
                            showAiScriptDialog = false
                            showScriptDialog = true
                        }
                    },
                    enabled = topic.isNotBlank() && !state.isAssistingCreator
                ) {
                    if (state.isAssistingCreator) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Writing...")
                    } else {
                        Text("Generate Script")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showAiScriptDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showScriptDialog) {
        val seed = editingScript
        ScriptEditorDialog(
            initial = seed,
            onDismiss = { showScriptDialog = false },
            onSave = { id, title, format, hook, body, desc, tags, thumb ->
                val actualId = id?.takeIf { it.isNotBlank() }
                onSaveScript(actualId, title, format, hook, body, desc, tags, thumb)
                showScriptDialog = false
            }
        )
    }
}

@Composable
private fun IdeasTab(
    state: NexoraUiState,
    onOpenAdd: () -> Unit,
    onGenerateAiIdeas: (String, String) -> Unit,
    onEdit: (CreatorIdea) -> Unit,
    onConvertToScript: (CreatorIdea) -> Unit,
    onCycleStatus: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    var formatFilter by remember { mutableStateOf("All") }
    var aiNiche by remember { mutableStateOf("") }
    var aiFormat by remember { mutableStateOf("Short") }
    val filteredIdeas = remember(state.creatorIdeas, formatFilter) {
        if (formatFilter == "All") state.creatorIdeas
        else state.creatorIdeas.filter { it.format == formatFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NexoraCard(
                borderColor = NexoraThemeExtras.colors.accentCyan.copy(alpha = 0.45f),
                contentPadding = 14.dp
            ) {
                Text("AI Video Idea Generator", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = aiNiche,
                    onValueChange = { aiNiche = it },
                    label = { Text("Channel niche or topic") },
                    placeholder = { Text("e.g., Android coding, Class 10 Science, AI tools") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_ai_niche_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Short", "Long Video").forEach { f ->
                            FilterChip(selected = aiFormat == f, onClick = { aiFormat = f }, label = { Text(f) })
                        }
                    }
                    Button(
                        onClick = { onGenerateAiIdeas(aiNiche.trim(), aiFormat) },
                        enabled = aiNiche.isNotBlank() && !state.isAssistingCreator,
                        modifier = Modifier.testTag("studio_ai_ideas_button")
                    ) {
                        if (state.isAssistingCreator) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Generate 4")
                        }
                    }
                }
            }
        }
        item {
            SectionHeader(
                title = "Video & Shorts Pipeline",
                subtitle = "Idea → Scripting → Filming → Ready",
                actionLabel = "+ Add",
                onAction = onOpenAdd
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Short", "Long Video").forEach { f ->
                    FilterChip(
                        selected = formatFilter == f,
                        onClick = { formatFilter = f },
                        label = { Text(f) }
                    )
                }
            }
        }
        if (filteredIdeas.isEmpty()) {
            item {
                NexoraCard {
                    Text(
                        "No projects in this view yet. Add an idea manually or generate 4 ideas with AI above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NexoraThemeExtras.colors.textSecondary
                    )
                }
            }
        } else {
            items(filteredIdeas, key = { it.id }) { idea ->
                NexoraCard(contentPadding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Movie,
                            contentDescription = null,
                            tint = NexoraThemeExtras.colors.accentCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(idea.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${idea.format} · ${idea.plannedDay}",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoraThemeExtras.colors.textSecondary
                            )
                        }
                        FilterChip(
                            selected = idea.status == "Ready",
                            onClick = { onCycleStatus(idea.id) },
                            label = { Text(idea.status, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    if (idea.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            idea.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onConvertToScript(idea) }) {
                            Icon(
                                Icons.Outlined.Description,
                                contentDescription = "Create script from idea",
                                tint = NexoraThemeExtras.colors.accentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { onEdit(idea) }) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = "Edit video idea",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { onDelete(idea.id) }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete idea",
                                tint = NexoraThemeExtras.colors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
        item {
            OutlinedButton(
                onClick = onOpenAdd,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_add_idea_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Video or Short Idea")
            }
        }
    }
}

@Composable
private fun ScriptsTab(
    state: NexoraUiState,
    onNew: () -> Unit,
    onOpenAiScript: () -> Unit,
    onEdit: (CreatorScript) -> Unit,
    onDelete: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Script Workspace",
                subtitle = "Hooks, descriptions, tags & thumbnail concepts",
                actionLabel = "+ New",
                onAction = onNew
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onOpenAiScript,
                enabled = !state.isAssistingCreator,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_ai_script_button")
            ) {
                if (state.isAssistingCreator) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Writing Full Script...")
                } else {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Write Full Script with AI")
                }
            }
        }
        items(state.creatorScripts, key = { it.id }) { script ->
            val wordCount = "${script.hook} ${script.body}".split(Regex("\\s+")).count { it.isNotBlank() }
            val seconds = ((wordCount / 130.0) * 60.0).roundToInt()
            val durationLabel = if (seconds < 60) "~${seconds}s" else "~${seconds / 60}m ${seconds % 60}s"
            NexoraCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = "${script.format.uppercase()} · $wordCount W · $durationLabel",
                        dotColor = NexoraThemeExtras.colors.accentBlue
                    )
                    Row {
                        IconButton(onClick = {
                            val pack = buildString {
                                appendLine(script.title)
                                if (script.description.isNotBlank()) {
                                    appendLine()
                                    appendLine(script.description)
                                }
                                if (script.hashtags.isNotBlank()) {
                                    appendLine()
                                    appendLine(script.hashtags)
                                }
                            }
                            clipboard.setText(AnnotatedString(pack.trim()))
                            onShowMessage("Title, description & tags copied")
                        }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy metadata", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onEdit(script) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit script", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDelete(script.id) }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete script",
                                modifier = Modifier.size(18.dp),
                                tint = NexoraThemeExtras.colors.danger
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(script.title, style = MaterialTheme.typography.titleMedium)
                if (script.hook.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Hook: ${script.hook}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoraThemeExtras.colors.accentCyan
                    )
                }
                if (script.body.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        script.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoraThemeExtras.colors.textSecondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (script.thumbnailConcept.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Image,
                            contentDescription = null,
                            tint = NexoraThemeExtras.colors.accentViolet,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Thumbnail: ${script.thumbnailConcept}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NexoraThemeExtras.colors.accentViolet,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (script.hashtags.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        script.hashtags,
                        style = MaterialTheme.typography.labelSmall,
                        color = NexoraThemeExtras.colors.textMuted
                    )
                }
            }
        }
        item {
            OutlinedButton(
                onClick = onNew,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_new_script_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Create Manual Script Draft")
            }
        }
    }
}

@Composable
private fun ContentCalendarTab(
    state: NexoraUiState,
    onEditIdea: (CreatorIdea) -> Unit,
    onCycleStatus: (String) -> Unit
) {
    val grouped = remember(state.creatorIdeas) {
        state.creatorIdeas.groupBy { it.plannedDay }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Content Calendar",
                subtitle = "Organized from your real project backlog"
            )
        }
        if (grouped.isEmpty()) {
            item {
                NexoraCard {
                    Text(
                        "No scheduled videos yet. Add ideas with a planned day to populate your calendar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NexoraThemeExtras.colors.textSecondary
                    )
                }
            }
        } else {
            grouped.forEach { (day, itemsForDay) ->
                item(key = day) {
                    NexoraCard(contentPadding = 14.dp) {
                        Text(day, style = MaterialTheme.typography.titleMedium, color = NexoraThemeExtras.colors.accentBlue)
                        Spacer(modifier = Modifier.height(8.dp))
                        itemsForDay.forEach { idea ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(idea.title, style = MaterialTheme.typography.bodyMedium)
                                    Text(idea.format, style = MaterialTheme.typography.labelSmall, color = NexoraThemeExtras.colors.textMuted)
                                }
                                FilterChip(
                                    selected = idea.status == "Ready",
                                    onClick = { onCycleStatus(idea.id) },
                                    label = { Text(idea.status, style = MaterialTheme.typography.labelSmall) }
                                )
                                IconButton(onClick = { onEditIdea(idea) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit scheduled project", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
