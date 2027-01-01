package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.NexoraUiState
import com.example.data.TaskPriority
import com.example.ui.components.DisconnectedBanner
import com.example.ui.components.NexoraCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NexoraThemeExtras

@Composable
fun ToolsScreen(
    state: NexoraUiState,
    onSelectSubTab: (Int) -> Unit,
    onAddTask: (String, String, TaskPriority) -> Unit,
    onToggleTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddHabit: (String, String) -> Unit,
    onToggleHabit: (String) -> Unit,
    onAddGoal: (String, String, String) -> Unit,
    onUpdateGoalProgress: (String, Int) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onUpdateDevCode: (String) -> Unit,
    onFormatDevCode: () -> Unit,
    onSelectAspectRatio: (String) -> Unit,
    onAddCreativeAsset: (String, String) -> Unit,
    onRemoveCreativeAsset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf("Productivity", "Dev Lab", "Creative Lab")

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("Tools & Labs", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Personal productivity, sandboxed code editor & creative gallery",
                style = MaterialTheme.typography.bodySmall,
                color = NexoraThemeExtras.colors.textSecondary
            )
        }

        PrimaryTabRow(selectedTabIndex = state.activeToolsSubTab) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = state.activeToolsSubTab == idx,
                    onClick = { onSelectSubTab(idx) },
                    text = { Text(label, maxLines = 1) }
                )
            }
        }

        when (state.activeToolsSubTab) {
            0 -> ProductivityTab(
                state = state,
                onAddTask = onAddTask,
                onToggleTask = onToggleTask,
                onDeleteTask = onDeleteTask,
                onAddHabit = onAddHabit,
                onToggleHabit = onToggleHabit,
                onAddGoal = onAddGoal,
                onUpdateGoalProgress = onUpdateGoalProgress,
                onDeleteGoal = onDeleteGoal,
                onAddNote = onAddNote,
                onDeleteNote = onDeleteNote
            )
            1 -> DeveloperLabTab(
                code = state.devCodeHtml,
                onUpdateCode = onUpdateDevCode,
                onFormat = onFormatDevCode
            )
            else -> CreativeLabTab(
                state = state,
                onSelectRatio = onSelectAspectRatio,
                onAddAsset = onAddCreativeAsset,
                onRemoveAsset = onRemoveCreativeAsset
            )
        }
    }
}

@Composable
private fun ProductivityTab(
    state: NexoraUiState,
    onAddTask: (String, String, TaskPriority) -> Unit,
    onToggleTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddHabit: (String, String) -> Unit,
    onToggleHabit: (String) -> Unit,
    onAddGoal: (String, String, String) -> Unit,
    onUpdateGoalProgress: (String, Int) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    var showTaskDialog by remember { mutableStateOf(false) }
    var showHabitDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Tasks
        item {
            SectionHeader(
                title = "Tasks",
                subtitle = "${state.tasks.count { !it.isDone }} pending · persisted locally",
                actionLabel = "+ Add",
                onAction = { showTaskDialog = true }
            )
        }
        items(state.tasks, key = { it.id }) { task ->
            NexoraCard(contentPadding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onToggleTask(task.id) }) {
                        Icon(
                            imageVector = if (task.isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = "Toggle task",
                            tint = if (task.isDone) NexoraThemeExtras.colors.success else NexoraThemeExtras.colors.textMuted
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(task.title, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${task.category} · ${task.priority.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NexoraThemeExtras.colors.textMuted
                        )
                    }
                    IconButton(onClick = { onDeleteTask(task.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete task", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Habits
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader(
                title = "Habit Tracker",
                subtitle = "Daily check-ins tracked on device",
                actionLabel = "+ Add",
                onAction = { showHabitDialog = true }
            )
        }
        items(state.habits, key = { it.id }) { habit ->
            NexoraCard(contentPadding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onToggleHabit(habit.id) }) {
                        Icon(
                            imageVector = if (habit.completedToday) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = "Toggle habit",
                            tint = if (habit.completedToday) NexoraThemeExtras.colors.accentCyan else NexoraThemeExtras.colors.textMuted
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(habit.title, style = MaterialTheme.typography.bodyMedium)
                        Text(habit.schedule, style = MaterialTheme.typography.labelSmall, color = NexoraThemeExtras.colors.textMuted)
                    }
                    StatusPill(
                        label = "${habit.totalCheckIns} LOGS",
                        dotColor = NexoraThemeExtras.colors.accentCyan
                    )
                }
            }
        }

        // Goals
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader(
                title = "Personal Goals",
                subtitle = "Adjust progress honestly as you complete milestones",
                actionLabel = "+ Add",
                onAction = { showGoalDialog = true }
            )
        }
        items(state.goals, key = { it.id }) { goal ->
            NexoraCard(contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(goal.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${goal.area}" + if (goal.targetLabel.isNotBlank()) " · ${goal.targetLabel}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = NexoraThemeExtras.colors.textMuted
                        )
                    }
                    Text("${goal.progressPercent}%", style = MaterialTheme.typography.labelLarge, color = NexoraThemeExtras.colors.accentBlue)
                    IconButton(onClick = { onDeleteGoal(goal.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete goal", modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { goal.progressPercent / 100f },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                    color = NexoraThemeExtras.colors.accentBlue,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = { onUpdateGoalProgress(goal.id, -10) }) {
                        Icon(Icons.Outlined.Remove, contentDescription = "Decrease goal progress")
                    }
                    IconButton(onClick = { onUpdateGoalProgress(goal.id, 10) }) {
                        Icon(Icons.Outlined.Add, contentDescription = "Increase goal progress")
                    }
                }
            }
        }

        // Personal Notes
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader(
                title = "Personal Notes",
                subtitle = "Offline notes saved automatically",
                actionLabel = "+ Add",
                onAction = { showNoteDialog = true }
            )
        }
        items(state.notes, key = { it.id }) { note ->
            NexoraCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(note.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onDeleteNote(note.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete note", modifier = Modifier.size(18.dp))
                    }
                }
                Text(note.content, style = MaterialTheme.typography.bodySmall, color = NexoraThemeExtras.colors.textSecondary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(note.updatedAt, style = MaterialTheme.typography.labelSmall, color = NexoraThemeExtras.colors.textMuted)
            }
        }
        item { Spacer(modifier = Modifier.height(10.dp)) }
    }

    if (showTaskDialog) {
        var title by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf("Study") }
        var prio by remember { mutableStateOf(TaskPriority.MEDIUM) }
        AlertDialog(
            onDismissRequest = { showTaskDialog = false },
            title = { Text("New Task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task title") }, singleLine = true)
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Category") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TaskPriority.entries.forEach { p ->
                            FilterChip(selected = prio == p, onClick = { prio = p }, label = { Text(p.label) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(enabled = title.isNotBlank(), onClick = { onAddTask(title, cat, prio); showTaskDialog = false }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showTaskDialog = false }) { Text("Cancel") } }
        )
    }

    if (showHabitDialog) {
        var title by remember { mutableStateOf("") }
        var sched by remember { mutableStateOf("Daily") }
        AlertDialog(
            onDismissRequest = { showHabitDialog = false },
            title = { Text("New Habit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Habit") }, singleLine = true)
                    OutlinedTextField(value = sched, onValueChange = { sched = it }, label = { Text("Schedule") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(enabled = title.isNotBlank(), onClick = { onAddHabit(title, sched); showHabitDialog = false }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showHabitDialog = false }) { Text("Cancel") } }
        )
    }

    if (showGoalDialog) {
        var title by remember { mutableStateOf("") }
        var area by remember { mutableStateOf("Learning") }
        var target by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text("New Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Goal") }, singleLine = true)
                    OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Area") }, singleLine = true)
                    OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("Target milestone") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(enabled = title.isNotBlank(), onClick = { onAddGoal(title, area, target); showGoalDialog = false }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showGoalDialog = false }) { Text("Cancel") } }
        )
    }

    if (showNoteDialog) {
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("New Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Note content") }, minLines = 4)
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank() || content.isNotBlank(),
                    onClick = { onAddNote(title, content); showNoteDialog = false }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") } }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun DeveloperLabTab(
    code: String,
    onUpdateCode: (String) -> Unit,
    onFormat: () -> Unit
) {
    var showPreview by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Security, contentDescription = null, tint = NexoraThemeExtras.colors.success, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sandboxed HTML/CSS Preview", style = MaterialTheme.typography.titleSmall)
                }
                StatusPill(label = "${code.lines().size} LINES", dotColor = NexoraThemeExtras.colors.accentBlue)
            }
        }
        item {
            OutlinedTextField(
                value = code,
                onValueChange = onUpdateCode,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .testTag("dev_code_editor"),
                textStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, lineHeight = 18.sp),
                label = { Text("HTML / CSS Snippet") },
                shape = RoundedCornerShape(14.dp)
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onFormat, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Format")
                }
                Button(onClick = { showPreview = !showPreview }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (showPreview) "Refresh" else "Preview")
                }
            }
        }
        if (showPreview) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NexoraThemeExtras.colors.cardBorder)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = false
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                            }
                        },
                        update = { webView ->
                            webView.loadDataWithBaseURL(null, code, "text/html", "utf-8", null)
                        }
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "JavaScript and file access are disabled for secure local rendering. AI coding assistance activates in Stage 4.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexoraThemeExtras.colors.textMuted
                )
            }
        }
    }
}

@Composable
private fun CreativeLabTab(
    state: NexoraUiState,
    onSelectRatio: (String) -> Unit,
    onAddAsset: (String, String) -> Unit,
    onRemoveAsset: (String) -> Unit
) {
    val ratios = listOf("1:1", "16:9", "9:16", "4:3")
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAddAsset(uri.toString(), "Picked image (${state.selectedAspectRatio})")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DisconnectedBanner(
                title = "Image generator disconnected",
                body = "Connect an image generation provider in Stage 4 to generate new images. You can pick local images via Android's zero-permission Photo Picker now."
            )
        }
        item {
            Text("Target Aspect Ratio", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ratios) { ratio ->
                    FilterChip(
                        selected = state.selectedAspectRatio == ratio,
                        onClick = { onSelectRatio(ratio) },
                        label = { Text(ratio) }
                    )
                }
            }
        }
        item {
            Button(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Add Local Image to Gallery")
            }
        }
        item {
            SectionHeader(
                title = "Local Gallery",
                subtitle = "${state.creativeGallery.size} item(s) selected on device"
            )
        }
        if (state.creativeGallery.isEmpty()) {
            item {
                NexoraCard {
                    Text(
                        "No images in your workspace gallery yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NexoraThemeExtras.colors.textSecondary
                    )
                }
            }
        } else {
            items(state.creativeGallery, key = { it.id }) { asset ->
                NexoraCard(contentPadding = 12.dp) {
                    AsyncImage(
                        model = asset.uriString,
                        contentDescription = asset.label,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(asset.label, style = MaterialTheme.typography.bodyMedium)
                            Text("Planned ratio: ${asset.aspectRatio}", style = MaterialTheme.typography.labelSmall, color = NexoraThemeExtras.colors.textMuted)
                        }
                        IconButton(onClick = { onRemoveAsset(asset.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove image", tint = NexoraThemeExtras.colors.danger)
                        }
                    }
                }
            }
        }
    }
}
