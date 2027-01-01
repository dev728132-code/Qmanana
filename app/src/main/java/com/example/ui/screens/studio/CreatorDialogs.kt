package com.example.ui.screens.studio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CreatorIdea
import com.example.data.CreatorScript
import com.example.data.YouTubeChannelInfo
import com.example.ui.theme.NexoraThemeExtras
import com.example.youtube.PickedVideoMetadata
import kotlin.math.roundToInt

@Composable
fun IdeaEditorDialog(
    initial: CreatorIdea?,
    onDismiss: () -> Unit,
    onSave: (id: String?, title: String, format: String, plannedDay: String, status: String, notes: String) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var format by remember { mutableStateOf(initial?.format ?: "Short") }
    var day by remember { mutableStateOf(initial?.plannedDay ?: "Wed") }
    var status by remember { mutableStateOf(initial?.status ?: "Idea") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    val daySuggestions = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val stages = listOf("Idea", "Scripting", "Filming", "Ready")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Video Project" else "Edit Video Project") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.height(340.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Video title or working angle") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_idea_title_input")
                    )
                }
                item {
                    Text("Format", style = MaterialTheme.typography.labelMedium, color = NexoraThemeExtras.colors.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Short", "Long Video").forEach { f ->
                            FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f) })
                        }
                    }
                }
                if (initial != null) {
                    item {
                        Text("Pipeline stage", style = MaterialTheme.typography.labelMedium, color = NexoraThemeExtras.colors.textSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(stages) { st ->
                                FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                            }
                        }
                    }
                }
                item {
                    Text("Planned day", style = MaterialTheme.typography.labelMedium, color = NexoraThemeExtras.colors.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(daySuggestions) { d ->
                            FilterChip(selected = day == d, onClick = { day = d }, label = { Text(d) })
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = day,
                        onValueChange = { day = it },
                        label = { Text("Custom day or date") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Shot list / Shorts notes (optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = { onSave(initial?.id, title, format, day, status, notes) },
                modifier = Modifier.testTag("studio_idea_save_button")
            ) { Text(if (initial == null) "Save Idea" else "Update") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ScriptEditorDialog(
    initial: CreatorScript?,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        title: String,
        format: String,
        hook: String,
        body: String,
        description: String,
        hashtags: String,
        thumbnailConcept: String
    ) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var format by remember { mutableStateOf(initial?.format ?: "Short") }
    var hook by remember { mutableStateOf(initial?.hook ?: "") }
    var body by remember { mutableStateOf(initial?.body ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var tags by remember { mutableStateOf(initial?.hashtags ?: "") }
    var thumb by remember { mutableStateOf(initial?.thumbnailConcept ?: "") }

    val wordCount = remember(hook, body) {
        "$hook $body".split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val estDurationLabel = remember(wordCount) {
        val seconds = ((wordCount / 130.0) * 60.0).roundToInt()
        when {
            seconds <= 0 -> "0s read"
            seconds < 60 -> "~${seconds}s spoken"
            else -> "~${seconds / 60}m ${seconds % 60}s spoken"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(if (initial == null) "New Script" else "Edit Script")
                Text(
                    "$wordCount words · $estDurationLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = NexoraThemeExtras.colors.accentCyan
                )
            }
        },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(380.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.AutoAwesomeMosaic,
                                    contentDescription = null,
                                    tint = NexoraThemeExtras.colors.accentBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Local Starter Templates (non-AI)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexoraThemeExtras.colors.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            format = "Short"
                                            if (hook.isBlank()) hook = "Stop scrolling — here is the 1 mistake costing you time:"
                                            if (body.isBlank()) body = "0–3s: Hook with visual contrast\n3–25s: Core step or insight\n25–50s: Quick example on screen\n50–60s: Clear recap & prompt"
                                            if (tags.isBlank()) tags = "#Shorts #CreatorTips #HowTo"
                                            if (thumb.isBlank()) thumb = "Vertical frame · 3-word bold caption top center"
                                        },
                                        label = { Text("60s Short") }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            format = "Long Video"
                                            if (hook.isBlank()) hook = "By the end of this video, you will have a working workflow from scratch."
                                            if (body.isBlank()) body = "0:00 Intro & outcome preview\n0:45 Problem breakdown\n2:30 Step-by-step walkthrough\n6:00 Common pitfalls & recap"
                                            if (desc.isBlank()) desc = "Timestamps:\n0:00 Intro\n0:45 Breakdown\n2:30 Walkthrough\n6:00 Recap"
                                            if (tags.isBlank()) tags = "#Tutorial #DeepDive #Workflow"
                                            if (thumb.isBlank()) thumb = "High-contrast split: Before vs After + 2-word punchy label"
                                        },
                                        label = { Text("Tutorial Outline") }
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Video title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_script_title_input")
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Short", "Long Video").forEach { f ->
                            FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f) })
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = hook,
                        onValueChange = { hook = it },
                        label = { Text("Opening hook (first 3–10 seconds)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Script body") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = thumb,
                        onValueChange = { thumb = it },
                        label = { Text("Thumbnail concept (visual & text)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("YouTube description") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = tags,
                        onValueChange = { tags = it },
                        label = { Text("Hashtags / comma-separated tags") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = { onSave(initial?.id, title, format, hook, body, desc, tags, thumb) },
                modifier = Modifier.testTag("studio_script_save_button")
            ) { Text("Save Draft") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun YouTubeOAuthConsentDialog(
    onDismiss: () -> Unit,
    onContinueToGoogleOAuth: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Outlined.Security,
                contentDescription = null,
                tint = NexoraThemeExtras.colors.accentBlue
            )
        },
        title = { Text("Authorize YouTube Access") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "NEXORA AI will request Google OAuth permission for your YouTube channel:",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "• View your connected YouTube channel title & ID (youtube.readonly)",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexoraThemeExtras.colors.textSecondary
                )
                Text(
                    "• Upload videos only after you approve each upload on screen (youtube.upload)",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexoraThemeExtras.colors.textSecondary
                )
                Text(
                    "Short-lived OAuth tokens stay strictly in app memory for this session and are never written to Firestore or local storage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexoraThemeExtras.colors.accentCyan
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onContinueToGoogleOAuth,
                modifier = Modifier.testTag("yt_consent_continue_button")
            ) { Text("Continue to Google") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun YouTubePublishApprovalDialog(
    channel: YouTubeChannelInfo,
    videoMeta: PickedVideoMetadata,
    title: String,
    description: String,
    tags: String,
    privacyStatus: String,
    madeForKids: Boolean,
    onDismiss: () -> Unit,
    onConfirmApproveUpload: () -> Unit
) {
    var confirmed by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Outlined.VerifiedUser,
                contentDescription = null,
                tint = NexoraThemeExtras.colors.success
            )
        },
        title = { Text("Approve Before Publishing") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(310.dp)
            ) {
                item {
                    ApprovalInfoRow("Channel", "${channel.title} (${channel.channelId})")
                    ApprovalInfoRow("Video file", "${videoMeta.displayName} · ${formatFileSize(videoMeta.sizeBytes)}")
                    ApprovalInfoRow("Title", title.trim())
                    ApprovalInfoRow("Visibility", privacyStatus.uppercase())
                    ApprovalInfoRow("Audience", if (madeForKids) "Made for kids" else "Not made for kids")
                    if (tags.isNotBlank()) {
                        ApprovalInfoRow("Tags", tags.trim())
                    }
                    if (description.isNotBlank()) {
                        ApprovalInfoRow("Description", description.trim().take(160))
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { confirmed = !confirmed }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = confirmed,
                            onCheckedChange = { confirmed = it },
                            modifier = Modifier.testTag("yt_approval_checkbox")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "I reviewed the video, title, and visibility setting and authorize uploading it to YouTube.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = confirmed,
                onClick = onConfirmApproveUpload,
                modifier = Modifier.testTag("yt_confirm_upload_button")
            ) { Text("Approve & Upload") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Review Again") }
        }
    )
}

@Composable
private fun ApprovalInfoRow(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = NexoraThemeExtras.colors.textMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "Unknown size"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format("%.2f GB", gb)
        mb >= 1.0 -> String.format("%.1f MB", mb)
        else -> String.format("%.0f KB", kb.coerceAtLeast(1.0))
    }
}
