package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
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
import com.example.ui.components.NexoraMarkdownText
import com.example.ui.components.StatusPill
import com.example.ui.components.ThinkingDotsIndicator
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
    onAttachUri: (Uri, Boolean) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onSendPrompt: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerate: () -> Unit,
    onRunAutomation: (String) -> Unit,
    onClearAutomationReport: () -> Unit,
    onQuickAddTask: (String) -> Unit,
    onQuickAddNote: (String, String) -> Unit,
    onQuickAddScript: (String, String) -> Unit,
    onOpenInDevLab: (String) -> Unit,
    onChangeLanguage: (AppLanguage) -> Unit,
    onOpenModelManager: () -> Unit,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var promptText by remember { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showSetupDialog by remember { mutableStateOf(false) }
    var showAutomateDialog by remember { mutableStateOf(false) }
    var automateGoalText by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<ChatConversation?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var showVoiceRationaleDialog by remember { mutableStateOf(false) }
    var isSpeakingTts by remember { mutableStateOf(false) }
    var speakingMsgId by remember { mutableStateOf<String?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var speechRate by remember { mutableFloatStateOf(1.0f) }

    val ttsEngine = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                instance?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        isSpeakingTts = true
                    }
                    override fun onDone(utteranceId: String?) {
                        isSpeakingTts = false
                        speakingMsgId = null
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        isSpeakingTts = false
                        speakingMsgId = null
                    }
                })
            }
        }
        instance
    }

    DisposableEffect(ttsEngine) {
        onDispose {
            ttsEngine.stop()
            ttsEngine.shutdown()
        }
    }

    val providerStatus = remember(
        state.aiProvider,
        state.selectedModelLabel,
        state.providerConfigs,
        state.localEndpointUrl
    ) {
        gateway.getStatus(
            option = state.aiProvider,
            modelLabel = state.selectedModelLabel,
            configs = state.providerConfigs,
            endpointUrl = state.localEndpointUrl
        )
    }
    val activeConvo = state.conversations.firstOrNull { it.id == state.activeConversationId }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAttachUri(uri, true)
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAttachUri(uri, false)
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                promptText = if (promptText.isBlank()) spoken else "${promptText.trim()} $spoken"
            }
        }
    }

    val launchSystemSpeechInput: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to NEXORA AI")
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            runCatching { voiceLauncher.launch(intent) }
                .onFailure { onShowMessage("Voice input unavailable on this device.") }
        } else {
            onShowMessage("Speech recognition is not installed on this device.")
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchSystemSpeechInput()
        } else {
            onShowMessage("Microphone permission denied. Text chat stays fully available.")
        }
    }

    LaunchedEffect(activeConvo?.messages?.size, state.streamingDraftText, state.isAiStreaming) {
        val total = (activeConvo?.messages?.size ?: 0) + (if (state.isAiStreaming) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    val starterPrompts = remember(state.language) {
        when (state.language) {
            AppLanguage.HINDI -> listOf(
                "द्विघात समीकरण को सरल भाषा में उदाहरण सहित समझाएं",
                "YouTube Short के लिए 3 वायरल हुक और स्क्रिप्ट लिखें",
                "आज का 2 घंटे का फोकस्ड स्टडी प्लान बनाएं"
            )
            AppLanguage.HINGLISH -> listOf(
                "Quadratic equations simple Hinglish mein samjhao",
                "Ek tech Short ke liye catchy hook aur full script likho",
                "Class 10 Science ka 7-day revision plan banao"
            )
            AppLanguage.ENGLISH -> listOf(
                "Explain Ohm's Law step by step with a real-life example",
                "Write a 60-second educational YouTube Short script with hook",
                "Generate a dark responsive HTML pricing card for Dev Lab"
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
                            val (pillLabel, pillColor) = when (providerStatus) {
                                is AiProviderStatus.Verified -> {
                                    val scope = if (providerStatus.isLocal) "LAN" else "CLOUD"
                                    "VERIFIED · $scope · ${providerStatus.providerLabel.uppercase().take(10)}" to NexoraThemeExtras.colors.success
                                }
                                is AiProviderStatus.ConfiguredUntested -> {
                                    val scope = if (providerStatus.isLocal) "LAN" else "CLOUD"
                                    "UNTESTED · $scope" to NexoraThemeExtras.colors.warning
                                }
                                is AiProviderStatus.Failed -> "ERROR · CHECK KEY" to NexoraThemeExtras.colors.danger
                                is AiProviderStatus.Disconnected -> "SETUP NEEDED" to NexoraThemeExtras.colors.warning
                            }
                            StatusPill(
                                label = pillLabel,
                                dotColor = pillColor
                            )
                            Text(
                                text = state.language.shortCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraThemeExtras.colors.textMuted
                            )
                        }
                    }
                    IconButton(
                        onClick = { showAutomateDialog = true },
                        enabled = !state.isAutomating,
                        modifier = Modifier.testTag("ai_automate_button")
                    ) {
                        if (state.isAutomating) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.AutoFixHigh,
                                contentDescription = "Automate workspace from goal",
                                tint = NexoraThemeExtras.colors.accentCyan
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
                            selected = speechRate != 1.0f,
                            onClick = {
                                speechRate = when {
                                    speechRate < 1.0f -> 1.0f
                                    speechRate < 1.25f -> 1.25f
                                    else -> 0.85f
                                }
                                ttsEngine.setSpeechRate(speechRate)
                                onShowMessage("Voice speed: ${speechRate}x")
                            },
                            label = {
                                Text("TTS ${speechRate}x", style = MaterialTheme.typography.labelMedium)
                            }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = onOpenModelManager,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Memory,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    "Models",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            modifier = Modifier.testTag("ai_models_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = onOpenSettings,
                            label = {
                                Text(
                                    "${state.aiProvider.stageTag}: ${state.selectedModelLabel.take(18)}",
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
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (providerStatus) {
                is AiProviderStatus.Disconnected -> {
                    item(key = "disconnected_banner") {
                        DisconnectedBanner(
                            title = "AI setup required",
                            body = providerStatus.reason,
                            actionLabel = "Configure AI Keys",
                            onAction = onOpenSettings
                        )
                    }
                }
                is AiProviderStatus.Failed -> {
                    item(key = "failed_banner") {
                        DisconnectedBanner(
                            title = "Last AI test failed",
                            body = providerStatus.errorMessage,
                            actionLabel = "Fix in Settings",
                            onAction = onOpenSettings
                        )
                    }
                }
                is AiProviderStatus.ConfiguredUntested -> {
                    item(key = "untested_banner") {
                        DisconnectedBanner(
                            title = "Provider not verified yet",
                            body = "${providerStatus.note} You can send a message or tap Test Live in Settings to verify.",
                            actionLabel = "Test Live",
                            onAction = onOpenSettings
                        )
                    }
                }
                is AiProviderStatus.Verified -> Unit
            }

            state.lastAutomationReport?.let { report ->
                item(key = "automation_report") {
                    NexoraCard(
                        borderColor = NexoraThemeExtras.colors.success,
                        contentPadding = 14.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(label = "WORKSPACE AUTOMATED", dotColor = NexoraThemeExtras.colors.success)
                            TextButton(onClick = onClearAutomationReport) { Text("Dismiss") }
                        }
                        Text(report.summary, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        val counts = buildList {
                            if (report.createdTasks > 0) add("${report.createdTasks} tasks")
                            if (report.createdHabits > 0) add("${report.createdHabits} habits")
                            if (report.createdNotes > 0) add("${report.createdNotes} notes")
                            if (report.createdSlots > 0) add("${report.createdSlots} schedule slots")
                            if (report.createdIdeas > 0) add("${report.createdIdeas} video ideas")
                            if (report.createdScripts > 0) add("${report.createdScripts} scripts")
                        }.joinToString(" · ")
                        if (counts.isNotBlank()) {
                            Text(
                                text = "Created & saved: $counts",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraThemeExtras.colors.accentCyan
                            )
                        }
                    }
                }
            }

            if ((activeConvo == null || activeConvo.messages.isEmpty()) && !state.isAiStreaming) {
                item(key = "empty_orb") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val orbState = when {
                            isSpeakingTts -> com.example.data.OrbMotionState.SPEAKING
                            state.isAiStreaming -> com.example.data.OrbMotionState.THINKING
                            providerStatus is AiProviderStatus.Failed -> com.example.data.OrbMotionState.ERROR
                            else -> com.example.data.OrbMotionState.IDLE
                        }
                        NexoraAiOrb(
                            size = 86.dp,
                            orbState = orbState,
                            reducedMotion = state.reducedMotionEnabled
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Ask NEXORA AI Anything",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Attach photos, PDFs, code files, or tap Automate to auto-create tasks, study schedules, notes & scripts.",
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
                val messages = activeConvo?.messages.orEmpty()
                val lastAiIndex = messages.indexOfLast { it.role != "user" }
                items(messages, key = { it.id }) { msg ->
                    val isUser = msg.role == "user"
                    val isAssistant = msg.role == "assistant"
                    val isLastAi = messages.indexOf(msg) == lastAiIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            modifier = Modifier.widthIn(max = 336.dp),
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
                                when {
                                    isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                    isAssistant -> NexoraThemeExtras.colors.cardBorder
                                    else -> NexoraThemeExtras.colors.warning.copy(alpha = 0.38f)
                                }
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                if (!isUser) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (isAssistant) Icons.Outlined.AutoAwesome else Icons.Outlined.CloudOff,
                                            contentDescription = null,
                                            tint = if (isAssistant) NexoraThemeExtras.colors.accentBlue else NexoraThemeExtras.colors.warning,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isAssistant) "NEXORA AI" else "Connection Notice",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isAssistant) NexoraThemeExtras.colors.accentBlue else NexoraThemeExtras.colors.warning
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                                if (msg.attachmentSummary.isNotBlank()) {
                                    Text(
                                        text = "Attached: ${msg.attachmentSummary}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexoraThemeExtras.colors.accentViolet,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                }
                                if (isAssistant) {
                                    NexoraMarkdownText(
                                        text = msg.text,
                                        isStreaming = false,
                                        onCopyCode = { code ->
                                            clipboard.setText(AnnotatedString(code))
                                            onShowMessage("Code copied to clipboard")
                                        },
                                        onOpenInDevLab = onOpenInDevLab
                                    )
                                } else {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))

                                if (isAssistant) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    ) {
                                        item {
                                            FilterChip(
                                                selected = false,
                                                onClick = {
                                                    val line = msg.text.lineSequence().firstOrNull { it.isNotBlank() }
                                                        ?.replace(Regex("^[#*\\-•\\s]+"), "")
                                                        ?.take(80) ?: "AI Task"
                                                    onQuickAddTask(line)
                                                },
                                                leadingIcon = {
                                                    Icon(Icons.Outlined.TaskAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                                                },
                                                label = { Text("+ Task", style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                        item {
                                            FilterChip(
                                                selected = false,
                                                onClick = {
                                                    val title = activeConvo?.title?.take(48) ?: "AI Note"
                                                    onQuickAddNote(title, msg.text)
                                                },
                                                leadingIcon = {
                                                    Icon(Icons.Outlined.NoteAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                                                },
                                                label = { Text("+ Note", style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                        item {
                                            FilterChip(
                                                selected = false,
                                                onClick = {
                                                    val title = msg.text.lineSequence().firstOrNull { it.isNotBlank() }
                                                        ?.replace(Regex("^[#*\\s]+"), "")
                                                        ?.take(70) ?: "AI Script"
                                                    onQuickAddScript(title, msg.text)
                                                },
                                                leadingIcon = {
                                                    Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(14.dp))
                                                },
                                                label = { Text("+ Script", style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                        if ("<" in msg.text || "```html" in msg.text.lowercase()) {
                                            item {
                                                FilterChip(
                                                    selected = false,
                                                    onClick = {
                                                        onOpenInDevLab(extractHtmlOrSnippet(msg.text))
                                                    },
                                                    leadingIcon = {
                                                        Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    },
                                                    label = { Text("Dev Lab", style = MaterialTheme.typography.labelSmall) }
                                                )
                                            }
                                        }
                                    }
                                }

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
                                        if (isAssistant) {
                                            val isThisSpeaking = isSpeakingTts && speakingMsgId == msg.id
                                            IconButton(
                                                onClick = {
                                                    if (isThisSpeaking) {
                                                        ttsEngine.stop()
                                                        isSpeakingTts = false
                                                        speakingMsgId = null
                                                    } else if (ttsReady) {
                                                        ttsEngine.stop()
                                                        val loc = if (state.language == AppLanguage.HINDI) {
                                                            java.util.Locale("hi", "IN")
                                                        } else {
                                                            java.util.Locale.getDefault()
                                                        }
                                                        ttsEngine.language = loc
                                                        ttsEngine.setSpeechRate(speechRate)
                                                        speakingMsgId = msg.id
                                                        isSpeakingTts = true
                                                        ttsEngine.speak(
                                                            msg.text.take(3500),
                                                            TextToSpeech.QUEUE_FLUSH,
                                                            null,
                                                            msg.id
                                                        )
                                                    } else {
                                                        onShowMessage("Text-to-speech engine is not available on this device.")
                                                    }
                                                },
                                                modifier = Modifier.testTag("ai_tts_button")
                                            ) {
                                                Icon(
                                                    imageVector = if (isThisSpeaking) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                                                    contentDescription = if (isThisSpeaking) "Stop speaking" else "Read reply aloud",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = if (isThisSpeaking) NexoraThemeExtras.colors.success else NexoraThemeExtras.colors.textSecondary
                                                )
                                            }
                                        }
                                        if (isUser) {
                                            IconButton(
                                                onClick = {
                                                    promptText = msg.text
                                                    onShowMessage("Loaded into composer — edit & resend")
                                                },
                                                modifier = Modifier.testTag("ai_edit_resend_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Edit,
                                                    contentDescription = "Edit and resend message",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = NexoraThemeExtras.colors.textSecondary
                                                )
                                            }
                                        }
                                        if (isAssistant) {
                                            IconButton(
                                                onClick = {
                                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_SUBJECT, activeConvo?.title ?: "NEXORA AI Reply")
                                                        putExtra(Intent.EXTRA_TEXT, msg.text)
                                                    }
                                                    context.startActivity(Intent.createChooser(shareIntent, "Share AI Response"))
                                                },
                                                modifier = Modifier.testTag("ai_share_reply_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Share,
                                                    contentDescription = "Share reply",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = NexoraThemeExtras.colors.textSecondary
                                                )
                                            }
                                        }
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
                                        if (!isUser && isLastAi) {
                                            IconButton(
                                                onClick = onRegenerate,
                                                enabled = !state.isAiStreaming
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Refresh,
                                                    contentDescription = "Regenerate reply",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = NexoraThemeExtras.colors.accentBlue
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.isAiStreaming) {
                    item(key = "streaming_bubble") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Surface(
                                modifier = Modifier.widthIn(max = 336.dp),
                                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, NexoraThemeExtras.colors.accentBlue.copy(alpha = 0.40f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Outlined.AutoAwesome,
                                            contentDescription = null,
                                            tint = NexoraThemeExtras.colors.accentBlue,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (state.streamingDraftText.isBlank()) "NEXORA AI" else "NEXORA AI · streaming",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = NexoraThemeExtras.colors.accentBlue
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    if (state.streamingDraftText.isBlank()) {
                                        ThinkingDotsIndicator(
                                            label = "Thinking",
                                            reducedMotion = state.reducedMotionEnabled
                                        )
                                    } else {
                                        NexoraMarkdownText(
                                            text = state.streamingDraftText,
                                            isStreaming = true,
                                            onCopyCode = { code ->
                                                clipboard.setText(AnnotatedString(code))
                                                onShowMessage("Code copied to clipboard")
                                            },
                                            onOpenInDevLab = onOpenInDevLab
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Composer + Pending Attachments
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.5.dp, NexoraThemeExtras.colors.cardBorderSubtle)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (state.pendingAttachments.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.pendingAttachments, key = { it.id }) { att ->
                            FilterChip(
                                selected = true,
                                onClick = { onRemoveAttachment(att.id) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (att.isImage) Icons.Outlined.Image else Icons.Outlined.AttachFile,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Remove ${att.displayName}",
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        att.displayName.take(22),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            imagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !state.isAiStreaming,
                        modifier = Modifier.testTag("ai_attach_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = "Attach photo",
                            tint = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                    IconButton(
                        onClick = {
                            filePickerLauncher.launch(arrayOf("*/*"))
                        },
                        enabled = !state.isAiStreaming,
                        modifier = Modifier.testTag("ai_attach_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AttachFile,
                            contentDescription = "Attach document or code file",
                            tint = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { promptText = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_prompt_input"),
                        placeholder = { Text("Ask AI, attach files, or prompt...") },
                        maxLines = 4,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = NexoraThemeExtras.colors.cardBorder
                        )
                    )
                    IconButton(
                        onClick = {
                            if (isSpeakingTts) {
                                ttsEngine.stop()
                                isSpeakingTts = false
                                speakingMsgId = null
                            }
                            val hasMic = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasMic) {
                                launchSystemSpeechInput()
                            } else {
                                showVoiceRationaleDialog = true
                            }
                        },
                        enabled = !state.isAiStreaming,
                        modifier = Modifier.testTag("ai_voice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = "Voice input",
                            tint = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                    val canSend = !state.isAiStreaming && (promptText.isNotBlank() || state.pendingAttachments.isNotEmpty())
                    if (state.isAiStreaming) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(NexoraThemeExtras.colors.danger)
                                .clickable { onStopGeneration() }
                                .testTag("ai_stop_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Stop,
                                contentDescription = "Stop AI generation",
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canSend) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable(enabled = canSend) {
                                    val outgoing = promptText.ifBlank { "Please analyze the attached file(s)." }
                                    onSendPrompt(outgoing)
                                    promptText = ""
                                }
                                .testTag("ai_send_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = "Send prompt to AI",
                                tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                                else NexoraThemeExtras.colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showVoiceRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showVoiceRationaleDialog = false },
            title = { Text("Enable Microphone for Voice Input") },
            text = {
                Text(
                    "NEXORA AI only uses your microphone while you actively tap the voice button to transcribe your prompt into text. No background listening is used. If you decline, text chat keeps working normally.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(onClick = {
                    showVoiceRationaleDialog = false
                    recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) {
                    Text("Allow Microphone")
                }
            },
            dismissButton = {
                TextButton(onClick = { showVoiceRationaleDialog = false }) {
                    Text("Not Now")
                }
            }
        )
    }

    if (showAutomateDialog) {
        AlertDialog(
            onDismissRequest = { if (!state.isAutomating) showAutomateDialog = false },
            title = { Text("Automate Workspace with AI") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Describe a study goal, creator week, or project. NEXORA AI will automatically create and save Tasks, Habits, Notes, Study Schedule slots, and Creator Ideas/Scripts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoraThemeExtras.colors.textSecondary
                    )
                    if (state.pendingAttachments.isNotEmpty()) {
                        Text(
                            "Includes ${state.pendingAttachments.size} attached file(s).",
                            style = MaterialTheme.typography.labelSmall,
                            color = NexoraThemeExtras.colors.accentCyan
                        )
                    }
                    OutlinedTextField(
                        value = automateGoalText,
                        onValueChange = { automateGoalText = it },
                        label = { Text("Your goal") },
                        placeholder = { Text("e.g., Prepare Class 10 Physics exam & 3 YouTube Shorts") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("automate_goal_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val goal = automateGoalText.trim()
                        if (goal.isNotEmpty()) {
                            onRunAutomation(goal)
                            automateGoalText = ""
                            showAutomateDialog = false
                        }
                    },
                    enabled = automateGoalText.isNotBlank() && !state.isAutomating
                ) {
                    Text("Automate Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutomateDialog = false }) { Text("Cancel") }
            }
        )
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

    if (showSetupDialog && (providerStatus is AiProviderStatus.Disconnected || providerStatus is AiProviderStatus.Failed)) {
        val reason = when (providerStatus) {
            is AiProviderStatus.Disconnected -> providerStatus.reason
            is AiProviderStatus.Failed -> providerStatus.errorMessage
            else -> ""
        }
        val steps = when (providerStatus) {
            is AiProviderStatus.Disconnected -> providerStatus.setupSteps
            is AiProviderStatus.Failed -> listOf(
                "Open Settings and check your API key, endpoint URL, and model ID.",
                "Verify free-tier rate limits or network connectivity.",
                "Tap Test Live to confirm the provider responds."
            )
            else -> emptyList()
        }
        AlertDialog(
            onDismissRequest = { showSetupDialog = false },
            title = { Text("Configure AI Provider") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(reason, style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    steps.forEachIndexed { idx, step ->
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

private fun extractHtmlOrSnippet(raw: String): String {
    val htmlFence = Regex("```(?:html)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
    val match = htmlFence.find(raw)
    if (match != null) {
        return match.groupValues[1].trim()
    }
    return raw.trim()
}
