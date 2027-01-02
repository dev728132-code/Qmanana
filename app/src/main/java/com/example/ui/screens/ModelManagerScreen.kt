package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.ModelCatalog
import com.example.ai.ModelCatalogEntry
import com.example.ai.ModelDownloadManager
import com.example.ai.PackageDownloadPhase
import com.example.ai.formatBytes
import com.example.data.AiProviderConfig
import com.example.data.AiProviderOption
import com.example.data.NexoraUiState
import com.example.ui.components.NexoraCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.NexoraThemeExtras
import kotlinx.coroutines.launch

@Composable
fun ModelManagerScreen(
    state: NexoraUiState,
    onBack: () -> Unit,
    onApplyAndTestModel: (option: AiProviderOption, baseUrl: String, modelId: String) -> Unit,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val downloadManager = remember(context) { ModelDownloadManager(context.applicationContext) }
    val downloadState by downloadManager.downloadState.collectAsState()
    val downloadedPackages by downloadManager.downloadedPackages.collectAsState()
    val freeStorage = remember(downloadedPackages.size, downloadState.phase) {
        downloadManager.availableStorageBytes()
    }

    var customUrl by remember { mutableStateOf("") }
    var expectedSha by remember { mutableStateOf("") }
    var showRuntimeNoticeFor by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("model_manager_back_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Model Manager", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Open Ultron / OpenJarvis & Cloud Models",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexoraThemeExtras.colors.textSecondary
                )
            }
            TextButton(onClick = onOpenSettings) {
                Text("Keys")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Honest Active Model Card
            item {
                val activeCfg = state.providerConfigs[state.aiProvider]
                val (statusText, statusColor) = when {
                    state.aiProvider == AiProviderOption.NONE -> "DISABLED" to NexoraThemeExtras.colors.warning
                    activeCfg?.lastTestedOk == true -> "VERIFIED ACTIVE" to NexoraThemeExtras.colors.success
                    activeCfg?.lastTestedOk == false -> "TEST FAILED" to NexoraThemeExtras.colors.danger
                    else -> "UNTESTED" to NexoraThemeExtras.colors.warning
                }
                NexoraCard(
                    borderColor = if (activeCfg?.lastTestedOk == true) NexoraThemeExtras.colors.success.copy(alpha = 0.45f)
                    else NexoraThemeExtras.colors.cardBorder,
                    contentPadding = 16.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(label = statusText, dotColor = statusColor)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(
                                Icons.Outlined.Storage,
                                contentDescription = null,
                                tint = NexoraThemeExtras.colors.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                "${formatBytes(freeStorage)} free",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraThemeExtras.colors.textMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = state.selectedModelLabel.ifBlank { state.aiProvider.defaultModel },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = state.aiProvider.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoraThemeExtras.colors.textSecondary
                    )
                    if (!state.connectionTestFeedback.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = state.connectionTestFeedback,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeCfg?.lastTestedOk == true) NexoraThemeExtras.colors.success else NexoraThemeExtras.colors.danger
                        )
                    }
                }
            }

            // Honest Source Audit Banner
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NexoraThemeExtras.colors.accentBlue.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, NexoraThemeExtras.colors.accentBlue.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            tint = NexoraThemeExtras.colors.accentBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Supplied Model Audit: Open Ultron / OpenJarvis",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "The provided archive contains Python/Rust/React application source code — no bundled model weights (.gguf/.safetensors/.onnx), tokenizer files, or embedded Android inference binary. Its local default (qwen3.5:2b) runs on a paired PC/server via Ollama, and cloud paths use NVIDIA Nemotron or OpenRouter :free.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoraThemeExtras.colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Supported Models Catalog
            item {
                SectionHeader(
                    title = "Available Models",
                    subtitle = "Original model names from Open Ultron / OpenJarvis & Nexora AI"
                )
            }

            items(ModelCatalog.entries, key = { it.id }) { entry ->
                val cfg = state.providerConfigs[entry.providerOption] ?: AiProviderConfig()
                val isSelected = state.aiProvider == entry.providerOption &&
                    (state.selectedModelLabel == entry.modelId || entry.providerOption == AiProviderOption.GEMINI_AI_LOGIC)
                val isVerified = isSelected && cfg.lastTestedOk == true
                ModelCatalogCard(
                    entry = entry,
                    isSelected = isSelected,
                    isVerified = isVerified,
                    isTesting = state.isTestingConnection && isSelected,
                    hasSavedKey = cfg.apiKey.isNotBlank() || !entry.requiresApiKey,
                    savedEndpoint = cfg.baseUrl,
                    onApply = {
                        val targetUrl = cfg.baseUrl.ifBlank { entry.defaultEndpoint }
                        if (entry.requiresApiKey && cfg.apiKey.isBlank()) {
                            onShowMessage("Add your API key for ${entry.originalName} in Settings first.")
                            onOpenSettings()
                        } else if (entry.providerOption == AiProviderOption.LOCAL_OLLAMA && targetUrl.isBlank()) {
                            onShowMessage("Enter your PC Ollama LAN IP (not 127.0.0.1) in Settings first.")
                            onOpenSettings()
                        } else {
                            onApplyAndTestModel(entry.providerOption, targetUrl, entry.modelId)
                        }
                    },
                    onConfigure = onOpenSettings
                )
            }

            // Self-Hosted / Direct Package Downloader (Real OkHttp resumable downloader)
            item {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeader(
                    title = "Download Model Package",
                    subtitle = "Resumable HTTP/HTTPS download over Wi-Fi or mobile data with SHA-256 verification"
                )
            }

            item {
                NexoraCard(contentPadding = 16.dp) {
                    Text(
                        "Enter a direct HTTPS package URL from your own server or verified host (no hardcoded fake URLs). Downloads support pause/resume when the server supports Range requests.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoraThemeExtras.colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customUrl,
                        onValueChange = { customUrl = it },
                        label = { Text("Direct Model Package URL") },
                        placeholder = { Text("https://your-server.example/qwen3.5-2b.gguf") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("model_download_url_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = expectedSha,
                        onValueChange = { expectedSha = it },
                        label = { Text("Expected SHA-256 Checksum (optional)") },
                        placeholder = { Text("64-char hex digest for integrity check") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("model_download_sha_input")
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    AnimatedVisibility(visible = downloadState.phase != PackageDownloadPhase.IDLE) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    downloadState.fileName.ifBlank { "Package" },
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                val pct = (downloadState.progressFraction * 100).toInt()
                                Text(
                                    if (downloadState.totalBytes > 0L) "$pct%" else formatBytes(downloadState.bytesDownloaded),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexoraThemeExtras.colors.accentBlue
                                )
                            }
                            if (downloadState.totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { downloadState.progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                )
                            } else if (downloadState.phase == PackageDownloadPhase.DOWNLOADING ||
                                downloadState.phase == PackageDownloadPhase.VERIFYING
                            ) {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                )
                            }
                            val speedText = if (downloadState.speedBytesPerSec > 0L) {
                                " · ${formatBytes(downloadState.speedBytesPerSec)}/s"
                            } else ""
                            val totalText = if (downloadState.totalBytes > 0L) {
                                " / ${formatBytes(downloadState.totalBytes)}"
                            } else ""
                            Text(
                                text = "${formatBytes(downloadState.bytesDownloaded)}$totalText$speedText",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraThemeExtras.colors.textMuted
                            )
                            Text(
                                text = downloadState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = when (downloadState.phase) {
                                    PackageDownloadPhase.FAILED -> NexoraThemeExtras.colors.danger
                                    PackageDownloadPhase.COMPLETED -> NexoraThemeExtras.colors.success
                                    else -> NexoraThemeExtras.colors.textSecondary
                                }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (downloadState.phase) {
                            PackageDownloadPhase.DOWNLOADING, PackageDownloadPhase.VERIFYING -> {
                                OutlinedButton(
                                    onClick = { downloadManager.pauseDownload() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Pause")
                                }
                                OutlinedButton(
                                    onClick = { downloadManager.cancelAndDiscardDownload() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Cancel")
                                }
                            }
                            PackageDownloadPhase.PAUSED -> {
                                Button(
                                    onClick = {
                                        val j = scope.launch {
                                            downloadManager.startOrResumeDownload(
                                                downloadState.sourceUrl.ifBlank { customUrl },
                                                downloadState.expectedSha256.ifBlank { expectedSha }
                                            )
                                        }
                                        downloadManager.attachActiveJob(j)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Resume")
                                }
                                OutlinedButton(
                                    onClick = { downloadManager.cancelAndDiscardDownload() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Discard")
                                }
                            }
                            else -> {
                                Button(
                                    onClick = {
                                        val j = scope.launch {
                                            downloadManager.startOrResumeDownload(customUrl, expectedSha)
                                        }
                                        downloadManager.attachActiveJob(j)
                                    },
                                    enabled = customUrl.isNotBlank(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("model_download_start_button")
                                ) {
                                    Icon(
                                        if (downloadState.phase == PackageDownloadPhase.FAILED) Icons.Outlined.Refresh
                                        else Icons.Outlined.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (downloadState.phase == PackageDownloadPhase.FAILED) "Retry Download" else "Download Package")
                                }
                            }
                        }
                    }
                }
            }

            // Downloaded Packages List
            if (downloadedPackages.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Downloaded Packages",
                        subtitle = "${downloadedPackages.size} file(s) stored in private app storage"
                    )
                }
                items(downloadedPackages, key = { it.filePath }) { pkg ->
                    NexoraCard(contentPadding = 14.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Memory, contentDescription = null, tint = NexoraThemeExtras.colors.accentBlue)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pkg.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${formatBytes(pkg.sizeBytes)} · SHA-256: ${pkg.sha256.take(12)}…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexoraThemeExtras.colors.textMuted
                                )
                            }
                            IconButton(onClick = { downloadManager.deleteDownloadedPackage(pkg) }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete downloaded model package",
                                    tint = NexoraThemeExtras.colors.danger
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = when (pkg.checksumMatched) {
                                    true -> "SHA-256 VERIFIED"
                                    false -> "MISMATCH"
                                    null -> "INTEGRITY HASH SAVED"
                                },
                                dotColor = if (pkg.checksumMatched == false) NexoraThemeExtras.colors.danger else NexoraThemeExtras.colors.success
                            )
                            TextButton(onClick = {
                                showRuntimeNoticeFor = pkg.fileName
                            }) {
                                Text("Runtime Info")
                            }
                        }
                        AnimatedVisibility(visible = showRuntimeNoticeFor == pkg.fileName) {
                            Text(
                                "Raw weights cannot be loaded directly without an embedded native inference runtime (such as llama.cpp JNI or MediaPipe LLM). To run ${pkg.fileName} today, serve it from your PC via Ollama / llama.cpp server and connect above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoraThemeExtras.colors.warning,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun ModelCatalogCard(
    entry: ModelCatalogEntry,
    isSelected: Boolean,
    isVerified: Boolean,
    isTesting: Boolean,
    hasSavedKey: Boolean,
    savedEndpoint: String,
    onApply: () -> Unit,
    onConfigure: () -> Unit
) {
    NexoraCard(
        borderColor = when {
            isVerified -> NexoraThemeExtras.colors.success.copy(alpha = 0.5f)
            isSelected -> NexoraThemeExtras.colors.accentBlue.copy(alpha = 0.55f)
            else -> NexoraThemeExtras.colors.cardBorderSubtle
        },
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StatusPill(
                label = when {
                    isVerified -> "ACTIVE · VERIFIED"
                    isSelected -> "SELECTED"
                    else -> entry.runtimeType.uppercase()
                },
                dotColor = when {
                    isVerified -> NexoraThemeExtras.colors.success
                    isSelected -> NexoraThemeExtras.colors.accentBlue
                    else -> NexoraThemeExtras.colors.textMuted
                }
            )
            Text(
                entry.sizeOrTierLabel,
                style = MaterialTheme.typography.labelSmall,
                color = NexoraThemeExtras.colors.textMuted
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(entry.originalName, style = MaterialTheme.typography.titleMedium)
        Text(
            "${entry.originFamily} · ${entry.modelId}",
            style = MaterialTheme.typography.labelSmall,
            color = NexoraThemeExtras.colors.accentBlue
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            entry.description,
            style = MaterialTheme.typography.bodySmall,
            color = NexoraThemeExtras.colors.textSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Compatibility: ${entry.compatibility}",
            style = MaterialTheme.typography.labelSmall,
            color = NexoraThemeExtras.colors.textMuted
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onApply,
                enabled = !isTesting,
                modifier = Modifier.weight(1f)
            ) {
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Verifying...")
                } else {
                    Icon(
                        if (isVerified) Icons.Outlined.CheckCircle else Icons.Outlined.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        when {
                            isVerified -> "Verified"
                            !hasSavedKey -> "Add Key"
                            entry.providerOption == AiProviderOption.LOCAL_OLLAMA && savedEndpoint.isBlank() -> "Set LAN URL"
                            else -> "Apply & Verify"
                        }
                    )
                }
            }
            OutlinedButton(onClick = onConfigure) {
                Text("Config")
            }
        }
    }
}
