package com.example.ui.screens.studio

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.NexoraUiState
import com.example.data.UploadProgressState
import com.example.data.YouTubeUploadRecord
import com.example.ui.components.DisconnectedBanner
import com.example.ui.components.NexoraCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.NexoraThemeExtras
import com.example.youtube.PickedVideoMetadata
import com.example.youtube.YouTubeApiService
import com.example.youtube.YouTubeOAuthHelper
import kotlinx.coroutines.launch

@Composable
fun YouTubeStudioTab(
    state: NexoraUiState,
    onSetConnecting: (Boolean) -> Unit,
    onYouTubeAuthorized: (String) -> Unit,
    onConnectWithApiKey: (String, String) -> Unit,
    onConnectWithAccessToken: (String) -> Unit,
    onYouTubeError: (String?) -> Unit,
    onDisconnectYouTube: (Context) -> Unit,
    onApproveAndUpload: (
        context: Context,
        videoUri: Uri,
        title: String,
        description: String,
        tags: String,
        privacyStatus: String,
        madeForKids: Boolean
    ) -> Unit,
    onClearUploadProgress: () -> Unit,
    onDeleteUploadRecord: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apiHelper = remember { YouTubeApiService() }

    var showOAuthConsent by remember { mutableStateOf(false) }
    var showApprovalDialog by remember { mutableStateOf(false) }
    val firebaseBundled = remember(context) { com.google.firebase.FirebaseApp.getApps(context).isNotEmpty() }
    var connectMethodTab by remember { mutableIntStateOf(if (firebaseBundled) 0 else 1) } // 0 = Google OAuth, 1 = API Key + Handle, 2 = OAuth Token

    var ytApiKeyDraft by remember(state.youtubeApiKeySaved) { mutableStateOf(state.youtubeApiKeySaved) }
    var ytHandleDraft by remember(state.youtubeChannelQuerySaved) { mutableStateOf(state.youtubeChannelQuerySaved) }
    var showApiKey by remember { mutableStateOf(false) }
    var tokenDraft by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }

    var pickedVideo by remember { mutableStateOf<PickedVideoMetadata?>(null) }
    var uploadTitle by remember { mutableStateOf("") }
    var uploadDescription by remember { mutableStateOf("") }
    var uploadTags by remember { mutableStateOf("") }
    var privacyStatus by remember { mutableStateOf("private") }
    var madeForKids by remember { mutableStateOf(false) }

    val authLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            YouTubeOAuthHelper.parseAuthorizationResult(context, result.data)
                .onSuccess { token -> onYouTubeAuthorized(token) }
                .onFailure { err -> onYouTubeError(err.localizedMessage ?: "YouTube OAuth failed.") }
        } else {
            onYouTubeError("YouTube authorization was cancelled.")
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val meta = apiHelper.inspectPickedVideo(context, uri)
                pickedVideo = meta
                if (uploadTitle.isBlank()) {
                    uploadTitle = meta.displayName.substringBeforeLast('.').take(100)
                }
            }
        }
    }

    val launchYouTubeOAuth: () -> Unit = {
        onSetConnecting(true)
        scope.launch {
            when (val outcome = YouTubeOAuthHelper.requestYouTubeAuthorization(context)) {
                is YouTubeOAuthHelper.AuthorizationOutcome.Authorized -> {
                    onYouTubeAuthorized(outcome.accessToken)
                }
                is YouTubeOAuthHelper.AuthorizationOutcome.NeedsConsent -> {
                    authLauncher.launch(outcome.intentSenderRequest)
                }
                is YouTubeOAuthHelper.AuthorizationOutcome.Error -> {
                    onYouTubeError(outcome.message)
                }
            }
        }
    }

    val channel = state.youtubeChannel
    val isUploading = state.uploadProgress is UploadProgressState.Uploading

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!state.isYouTubeConnected || channel == null) {
            item {
                DisconnectedBanner(
                    title = "Connect your YouTube channel",
                    body = "Choose Google OAuth (full upload access), YouTube Data API Key + @handle (instant channel stats & verification), or a Direct OAuth Access Token."
                )
            }
            if (!state.youtubeError.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = NexoraThemeExtras.colors.danger.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, NexoraThemeExtras.colors.danger.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = NexoraThemeExtras.colors.danger,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = state.youtubeError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexoraThemeExtras.colors.danger
                                )
                            }
                            if ("mismatch" in state.youtubeError.lowercase() || "sha-1" in state.youtubeError.lowercase() ||
                                "12500" in state.youtubeError || "28444" in state.youtubeError || "oauth" in state.youtubeError.lowercase()
                            ) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Tip: In sideloaded/GitHub APKs, 'API Key + @Handle' or 'Direct OAuth Token' work immediately without Play Services SHA-1 setup.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexoraThemeExtras.colors.textSecondary
                                )
                                TextButton(onClick = { connectMethodTab = 1 }) {
                                    Text("Switch to API Key + @Handle")
                                }
                            }
                        }
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(0 to "Google OAuth", 1 to "API Key + @Handle", 2 to "OAuth Token")) { (idx, label) ->
                        FilterChip(
                            selected = connectMethodTab == idx,
                            onClick = { connectMethodTab = idx },
                            label = { Text(label) }
                        )
                    }
                }
            }

            when (connectMethodTab) {
                0 -> {
                    item {
                        NexoraCard(contentPadding = 14.dp) {
                            Text("Official Google OAuth One-Tap", style = MaterialTheme.typography.titleSmall)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Authorizes youtube.readonly and youtube.upload scopes via Google Play Services.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoraThemeExtras.colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { showOAuthConsent = true },
                                enabled = !state.isYouTubeConnecting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("yt_connect_button")
                            ) {
                                if (state.isYouTubeConnecting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Authorizing with Google...")
                                } else {
                                    Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Connect via Google OAuth")
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        NexoraCard(contentPadding = 14.dp) {
                            Text("Connect via YouTube Data API v3 Key", style = MaterialTheme.typography.titleSmall)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Verifies your real public channel details, avatar, subscriber & video count directly via YouTube API v3 (works in any APK).",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoraThemeExtras.colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = ytApiKeyDraft,
                                onValueChange = { ytApiKeyDraft = it },
                                label = { Text("YouTube Data API v3 Key") },
                                placeholder = { Text("AIza...") },
                                singleLine = true,
                                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showApiKey = !showApiKey }) {
                                        Icon(
                                            if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = "Toggle key visibility"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("yt_api_key_input")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = ytHandleDraft,
                                onValueChange = { ytHandleDraft = it },
                                label = { Text("Channel URL, @handle, ID (UC...), or Name") },
                                placeholder = { Text("https://youtube.com/@yourchannel or @handle") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("yt_handle_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { onConnectWithApiKey(ytApiKeyDraft, ytHandleDraft) },
                                enabled = !state.isYouTubeConnecting && ytApiKeyDraft.isNotBlank() && ytHandleDraft.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("yt_connect_apikey_button")
                            ) {
                                if (state.isYouTubeConnecting) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Verifying Channel...")
                                } else {
                                    Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Save & Connect Channel")
                                }
                            }
                        }
                    }
                }

                else -> {
                    item {
                        NexoraCard(contentPadding = 14.dp) {
                            Text("Direct OAuth Access Token (Full Upload)", style = MaterialTheme.typography.titleSmall)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Paste an OAuth 2.0 Bearer token (ya29...) with youtube.readonly + youtube.upload scopes to verify your channel and upload videos directly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoraThemeExtras.colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = tokenDraft,
                                onValueChange = { tokenDraft = it },
                                label = { Text("OAuth 2.0 Access Token") },
                                placeholder = { Text("ya29.a0...") },
                                singleLine = true,
                                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showToken = !showToken }) {
                                        Icon(
                                            if (showToken) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = "Toggle token visibility"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("yt_token_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { onConnectWithAccessToken(tokenDraft) },
                                enabled = !state.isYouTubeConnecting && tokenDraft.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("yt_connect_token_button")
                            ) {
                                if (state.isYouTubeConnecting) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Verifying Token...")
                                } else {
                                    Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Verify & Connect Token")
                                }
                            }
                        }
                    }
                }
            }

            item {
                NexoraCard {
                    Text("Publishing Safeguards", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    listOf(
                        "Channel card appears only after real YouTube Data API verification",
                        "OAuth access tokens stay strictly in app memory for your active session",
                        "Mandatory human approval screen required before every upload",
                        "Upload progress and video IDs come directly from YouTube API"
                    ).forEach { line ->
                        Row(
                            modifier = Modifier.padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = NexoraThemeExtras.colors.success,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(line, style = MaterialTheme.typography.bodySmall, color = NexoraThemeExtras.colors.textSecondary)
                        }
                    }
                }
            }
        } else {
            // Connected Channel Card (ONLY shown after real API verification)
            item {
                NexoraCard(contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (channel.thumbnailUrl.isNotBlank()) {
                            AsyncImage(
                                model = channel.thumbnailUrl,
                                contentDescription = "${channel.title} avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .background(NexoraThemeExtras.colors.accentBlue.copy(alpha = 0.16f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Movie, contentDescription = null, tint = NexoraThemeExtras.colors.accentBlue)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            StatusPill(
                                label = "VERIFIED · ${channel.connectionMode.uppercase()}",
                                dotColor = NexoraThemeExtras.colors.success
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(channel.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            val subtitleParts = buildList {
                                if (channel.handle.isNotBlank()) add(channel.handle)
                                if (!channel.subscriberCount.isNullOrBlank()) add("${channel.subscriberCount} subscribers")
                                if (!channel.videoCount.isNullOrBlank()) add("${channel.videoCount} videos")
                            }
                            Text(
                                text = if (subtitleParts.isNotEmpty()) subtitleParts.joinToString(" · ") else "ID: ${channel.channelId}",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoraThemeExtras.colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onDisconnectYouTube(context) },
                            enabled = !isUploading,
                            modifier = Modifier.testTag("yt_disconnect_button")
                        ) {
                            Icon(
                                Icons.Outlined.LinkOff,
                                contentDescription = "Disconnect YouTube channel",
                                tint = NexoraThemeExtras.colors.danger
                            )
                        }
                    }
                }
            }

            if (!channel.canUpload) {
                item {
                    DisconnectedBanner(
                        title = "Read-only API Key mode",
                        body = "YouTube Data API keys verify channel stats and metadata. To upload videos directly, disconnect and connect via Google OAuth or Direct OAuth Token."
                    )
                }
            }

            // Live Upload Progress Banner
            if (state.uploadProgress !is UploadProgressState.Idle) {
                item {
                    UploadProgressBanner(
                        progressState = state.uploadProgress,
                        onDismiss = onClearUploadProgress
                    )
                }
            }

            // Video Upload Composer (when OAuth upload token active)
            if (channel.canUpload) {
                item {
                    NexoraCard(contentPadding = 16.dp) {
                        SectionHeader(
                            title = "Upload Video to YouTube",
                            subtitle = "Resumable upload with mandatory pre-publish approval"
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        if (state.creatorScripts.isNotEmpty()) {
                            Text(
                                "Fill metadata from a saved script:",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraThemeExtras.colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.creatorScripts.take(6), key = { it.id }) { script ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            uploadTitle = script.title.take(100)
                                            uploadDescription = script.description
                                            uploadTags = script.hashtags
                                        },
                                        label = { Text(script.title.take(24), maxLines = 1) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        OutlinedButton(
                            onClick = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            enabled = !isUploading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("yt_pick_video_button")
                        ) {
                            Icon(Icons.Outlined.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = pickedVideo?.let { "${it.displayName} (${formatFileSize(it.sizeBytes)})" }
                                    ?: "Select Video File from Device",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = uploadTitle,
                            onValueChange = { if (it.length <= 100) uploadTitle = it },
                            label = { Text("YouTube title (${uploadTitle.length}/100)") },
                            singleLine = true,
                            enabled = !isUploading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("yt_upload_title_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = uploadDescription,
                            onValueChange = { uploadDescription = it },
                            label = { Text("Description") },
                            minLines = 2,
                            enabled = !isUploading,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = uploadTags,
                            onValueChange = { uploadTags = it },
                            label = { Text("Tags or hashtags (comma or # separated)") },
                            singleLine = true,
                            enabled = !isUploading,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Visibility", style = MaterialTheme.typography.labelMedium, color = NexoraThemeExtras.colors.textSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("private", "unlisted", "public").forEach { p ->
                                FilterChip(
                                    selected = privacyStatus == p,
                                    onClick = { if (!isUploading) privacyStatus = p },
                                    label = { Text(p.replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Made for kids", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = madeForKids,
                                onCheckedChange = { if (!isUploading) madeForKids = it }
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { showApprovalDialog = true },
                            enabled = !isUploading && pickedVideo != null && uploadTitle.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("yt_review_approve_button")
                        ) {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Review & Approve Upload")
                        }
                    }
                }
            }
        }

        // Upload History
        item {
            SectionHeader(
                title = "Upload History",
                subtitle = "${state.creatorUploads.size} recorded upload attempt(s)"
            )
        }
        if (state.creatorUploads.isEmpty()) {
            item {
                NexoraCard {
                    Text(
                        "No YouTube uploads recorded yet. Approved uploads and their real API statuses appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoraThemeExtras.colors.textMuted
                    )
                }
            }
        } else {
            items(state.creatorUploads, key = { it.id }) { record ->
                UploadHistoryCard(
                    record = record,
                    onDelete = { onDeleteUploadRecord(record.id) }
                )
            }
        }
    }

    if (showOAuthConsent) {
        YouTubeOAuthConsentDialog(
            onDismiss = { showOAuthConsent = false },
            onContinueToGoogleOAuth = {
                showOAuthConsent = false
                launchYouTubeOAuth()
            }
        )
    }

    val currentVideo = pickedVideo
    if (showApprovalDialog && channel != null && currentVideo != null) {
        YouTubePublishApprovalDialog(
            channel = channel,
            videoMeta = currentVideo,
            title = uploadTitle,
            description = uploadDescription,
            tags = uploadTags,
            privacyStatus = privacyStatus,
            madeForKids = madeForKids,
            onDismiss = { showApprovalDialog = false },
            onConfirmApproveUpload = {
                showApprovalDialog = false
                onApproveAndUpload(
                    context,
                    currentVideo.uri,
                    uploadTitle,
                    uploadDescription,
                    uploadTags,
                    privacyStatus,
                    madeForKids
                )
            }
        )
    }
}

@Composable
private fun UploadProgressBanner(
    progressState: UploadProgressState,
    onDismiss: () -> Unit
) {
    NexoraCard(contentPadding = 14.dp) {
        when (progressState) {
            is UploadProgressState.Uploading -> {
                val pct = (progressState.progress * 100).toInt()
                Text("Uploading: ${progressState.title}", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progressState.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "${formatFileSize(progressState.bytesSent)} / ${formatFileSize(progressState.totalBytes)} ($pct%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = NexoraThemeExtras.colors.textSecondary
                )
            }
            is UploadProgressState.Succeeded -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill(label = "UPLOAD SUCCEEDED", dotColor = NexoraThemeExtras.colors.success)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(progressState.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "YouTube Video ID: ${progressState.youtubeVideoId}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.accentCyan
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("Dismiss") }
                }
            }
            is UploadProgressState.Failed -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill(label = "UPLOAD FAILED", dotColor = NexoraThemeExtras.colors.danger)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(progressState.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            progressState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.danger
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("Dismiss") }
                }
            }
            UploadProgressState.Idle -> Unit
        }
    }
}

@Composable
private fun UploadHistoryCard(
    record: YouTubeUploadRecord,
    onDelete: () -> Unit
) {
    val statusColor = when (record.status) {
        "UPLOADED" -> NexoraThemeExtras.colors.success
        "UPLOADING" -> NexoraThemeExtras.colors.accentBlue
        "FAILED" -> NexoraThemeExtras.colors.danger
        else -> NexoraThemeExtras.colors.accentViolet
    }
    NexoraCard(contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(label = "${record.status} · ${record.privacyStatus.uppercase()}", dotColor = statusColor)
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete upload record",
                    tint = NexoraThemeExtras.colors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Text(record.title, style = MaterialTheme.typography.titleSmall)
        Text(
            "${record.channelTitle.ifBlank { "Channel" }} · ${record.videoDisplayName} (${formatFileSize(record.videoSizeBytes)}) · ${record.approvedAtLabel}",
            style = MaterialTheme.typography.bodySmall,
            color = NexoraThemeExtras.colors.textSecondary
        )
        if (record.youtubeVideoId.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "YouTube ID: ${record.youtubeVideoId}",
                style = MaterialTheme.typography.labelSmall,
                color = NexoraThemeExtras.colors.accentCyan
            )
        }
        if (record.errorMessage.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                record.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = NexoraThemeExtras.colors.danger
            )
        }
    }
}
