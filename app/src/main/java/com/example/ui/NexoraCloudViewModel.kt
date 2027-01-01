package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityEntry
import com.example.data.AiProviderGateway
import com.example.data.AiProviderOption
import com.example.data.AiProviderStatus
import com.example.data.AppLanguage
import com.example.data.ChatConversation
import com.example.data.ChatMessage
import com.example.data.CreatorIdea
import com.example.data.CreatorScript
import com.example.data.DEFAULT_DEV_CODE
import com.example.data.NexoraGoal
import com.example.data.NexoraHabit
import com.example.data.NexoraLocalStore
import com.example.data.NexoraNote
import com.example.data.NexoraTab
import com.example.data.NexoraTask
import com.example.data.NexoraUiState
import com.example.data.SearchableTool
import com.example.data.StageOneAiProviderGateway
import com.example.data.StudyCurriculum
import com.example.data.TaskPriority
import com.example.data.TimetableSlot
import com.example.data.UploadProgressState
import com.example.data.UserProfile
import com.example.data.YouTubeChannelInfo
import com.example.data.YouTubeUploadRecord
import com.example.data.firebase.NexoraCloudRepository
import com.example.data.firebase.UserWorkspaceDoc
import com.example.data.firebase.extractFirestoreMessage
import com.example.youtube.YouTubeApiService
import com.example.youtube.YouTubeOAuthHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface StreamState<out T> {
    data object Loading : StreamState<Nothing>
    data class Data<T>(val value: T) : StreamState<T>
    data class Error(val message: String) : StreamState<Nothing>
}

private data class LocalNavState(
    val currentTab: NexoraTab = NexoraTab.HOME,
    val inSettings: Boolean = false,
    val activeStudySubTab: Int = 0,
    val activeStudioSubTab: Int = 0,
    val activeToolsSubTab: Int = 0,
    val searchQuery: String = "",
    val activeConversationId: String? = null,
    val devRunJsEnabled: Boolean = false,
    val statusMessage: String? = null,
    val syncError: String? = null
)

private data class YouTubeSessionState(
    val accessToken: String? = null,
    val channel: YouTubeChannelInfo? = null,
    val isConnecting: Boolean = false,
    val error: String? = null,
    val uploadProgress: UploadProgressState = UploadProgressState.Idle
)

@OptIn(ExperimentalCoroutinesApi::class)
class NexoraCloudViewModel(
    private val repository: NexoraCloudRepository,
    private val localStore: NexoraLocalStore,
    private val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String,
    private val youTubeApi: YouTubeApiService = YouTubeApiService()
) : ViewModel(), NexoraWorkspaceContract {

    override val aiGateway: AiProviderGateway = StageOneAiProviderGateway()

    override val searchableTools: List<SearchableTool> = listOf(
        SearchableTool("st_ai", "AI Assistant", "Cloud chat history, prompt drafts & model setup", NexoraTab.AI),
        SearchableTool("st_study_ch", "Study Master · Chapters", "CBSE Class 6–12 outlines & synced progress", NexoraTab.STUDY, 0),
        SearchableTool("st_study_qz", "Study Master · Quiz", "Practice MCQs with hints & explanations", NexoraTab.STUDY, 1),
        SearchableTool("st_study_fc", "Study Master · Flashcards", "Interactive concept recall deck", NexoraTab.STUDY, 2),
        SearchableTool("st_study_tt", "Study Master · Timetable", "Cloud-synced weekly study schedule", NexoraTab.STUDY, 3),
        SearchableTool("st_studio_ws", "Creator Studio · Ideas", "Video pipeline, Shorts planner & templates", NexoraTab.STUDIO, 0),
        SearchableTool("st_studio_sc", "Script Workspace", "Hooks, scripts, descriptions & thumbnail concepts", NexoraTab.STUDIO, 1),
        SearchableTool("st_studio_cal", "Content Calendar", "Weekly upload schedule & production status", NexoraTab.STUDIO, 2),
        SearchableTool("st_studio_yt", "YouTube Studio & Uploads", "OAuth channel link, approval & upload history", NexoraTab.STUDIO, 3),
        SearchableTool("st_tools_prod", "Productivity & Tasks", "Cloud-synced tasks, habits, goals & notes", NexoraTab.TOOLS, 0),
        SearchableTool("st_tools_dev", "Developer Lab", "HTML/CSS/JS editor & sandbox preview", NexoraTab.TOOLS, 1),
        SearchableTool("st_tools_cre", "Creative Lab", "Image gallery, aspect ratios & picker", NexoraTab.TOOLS, 2),
        SearchableTool("st_profile", "Profile & Cloud Sync", "Account summary & Stage roadmap", NexoraTab.PROFILE)
    )

    private val seedLocalState = localStore.loadState()
    private val navState = MutableStateFlow(LocalNavState())
    private val selectedConvoIdFlow = MutableStateFlow<String?>(null)
    private val galleryFlow = MutableStateFlow(seedLocalState.creativeGallery)
    private val youTubeSessionFlow = MutableStateFlow(YouTubeSessionState())

    private fun <T> Flow<T>.asStreamState(tagLabel: String, initial: StreamState<T>): StateFlow<StreamState<T>> =
        map<T, StreamState<T>> { StreamState.Data(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream failure ($tagLabel)", root)
                emit(StreamState.Error(root.extractFirestoreMessage("Failed to sync $tagLabel")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = initial
            )

    private val workspaceStream = repository.observeWorkspace(currentUserId)
        .asStreamState("workspace", StreamState.Loading)

    private val tasksStream = repository.observeTasks(currentUserId)
        .asStreamState("tasks", StreamState.Data(emptyList()))

    private val habitsStream = repository.observeHabits(currentUserId)
        .asStreamState("habits", StreamState.Data(emptyList()))

    private val goalsStream = repository.observeGoals(currentUserId)
        .asStreamState("goals", StreamState.Data(emptyList()))

    private val notesStream = repository.observeNotes(currentUserId)
        .asStreamState("notes", StreamState.Data(emptyList()))

    private val conversationsStream = repository.observeConversations(currentUserId)
        .asStreamState("conversations", StreamState.Data(emptyList()))

    private val activeMessagesStream: StateFlow<StreamState<List<ChatMessage>>> = selectedConvoIdFlow
        .flatMapLatest { convoId ->
            if (convoId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeConversationMessages(currentUserId, convoId)
        }
        .asStreamState("messages", StreamState.Data(emptyList()))

    private val timetableStream = repository.observeTimetable(currentUserId)
        .asStreamState("timetable", StreamState.Data(emptyList()))

    private val scriptsStream = repository.observeScripts(currentUserId)
        .asStreamState("scripts", StreamState.Data(emptyList()))

    private val ideasStream = repository.observeIdeas(currentUserId)
        .asStreamState("ideas", StreamState.Data(emptyList()))

    private val uploadsStream = repository.observeUploads(currentUserId)
        .asStreamState("uploads", StreamState.Data(emptyList()))

    private val activitiesStream = repository.observeActivities(currentUserId)
        .asStreamState("activities", StreamState.Data(emptyList()))

    private val coreStreamsFlow = combine(
        workspaceStream,
        tasksStream,
        habitsStream,
        goalsStream,
        notesStream
    ) { ws, tasks, habits, goals, notes ->
        CoreBundle(ws, tasks, habits, goals, notes)
    }

    private val contentStreamsFlow = combine(
        conversationsStream,
        activeMessagesStream,
        timetableStream,
        scriptsStream,
        ideasStream
    ) { convos, msgs, tt, scripts, ideas ->
        ContentBundle(convos, msgs, tt, scripts, ideas)
    }

    private val studioExtraFlow = combine(
        uploadsStream,
        activitiesStream,
        galleryFlow,
        youTubeSessionFlow
    ) { uploads, activities, gallery, yt ->
        StudioExtraBundle(uploads, activities, gallery, yt)
    }

    override val uiState: StateFlow<NexoraUiState> = combine(
        navState,
        coreStreamsFlow,
        contentStreamsFlow,
        studioExtraFlow
    ) { nav, core, content, extra ->
        val wsDoc = (core.workspace as? StreamState.Data)?.value
        val activeConvoId = nav.activeConversationId
            ?: (content.conversations as? StreamState.Data)?.value?.firstOrNull()?.id

        if (activeConvoId != selectedConvoIdFlow.value) {
            selectedConvoIdFlow.value = activeConvoId
        }

        val activeMessages = (content.activeMessages as? StreamState.Data)?.value ?: emptyList()
        val conversations = ((content.conversations as? StreamState.Data)?.value ?: emptyList()).map { c ->
            if (c.id == activeConvoId) c.copy(messages = activeMessages) else c
        }

        val language = AppLanguage.entries.firstOrNull { it.name == wsDoc?.language }
            ?: seedLocalState.language
        val provider = AiProviderOption.entries.firstOrNull { it.name == wsDoc?.aiProvider }
            ?: AiProviderOption.NONE

        val streamError = listOf(
            core.workspace, core.tasks, core.habits, core.goals, core.notes,
            content.conversations, content.activeMessages, content.timetable,
            content.scripts, content.ideas, extra.uploads, extra.activities
        ).filterIsInstance<StreamState.Error>().firstOrNull()?.message

        val yt = extra.youTubeSession

        NexoraUiState(
            showSplash = false,
            currentTab = nav.currentTab,
            inSettings = nav.inSettings,
            activeStudySubTab = nav.activeStudySubTab,
            activeStudioSubTab = nav.activeStudioSubTab,
            activeToolsSubTab = nav.activeToolsSubTab,
            isDarkTheme = wsDoc?.darkTheme ?: seedLocalState.isDarkTheme,
            language = language,
            notificationsEnabled = wsDoc?.notificationsEnabled ?: true,
            aiProvider = provider,
            selectedModelLabel = wsDoc?.selectedModelLabel ?: "Unconfigured (Stage 4)",
            localEndpointUrl = wsDoc?.localEndpointUrl ?: "",
            profile = UserProfile(
                displayName = wsDoc?.displayName?.ifBlank { initialDisplayName } ?: initialDisplayName,
                email = wsDoc?.email?.ifBlank { initialEmail } ?: initialEmail,
                roleLabel = wsDoc?.roleLabel?.ifBlank { "Student · Creator · Builder" } ?: "Student · Creator · Builder"
            ),
            searchQuery = nav.searchQuery,
            tasks = (core.tasks as? StreamState.Data)?.value ?: emptyList(),
            habits = (core.habits as? StreamState.Data)?.value ?: emptyList(),
            goals = (core.goals as? StreamState.Data)?.value ?: emptyList(),
            notes = (core.notes as? StreamState.Data)?.value ?: emptyList(),
            conversations = conversations,
            activeConversationId = activeConvoId,
            selectedClassLevel = (wsDoc?.selectedClassLevel?.toInt() ?: 10).coerceIn(6, 12),
            selectedSubject = wsDoc?.selectedSubject?.ifBlank { "Mathematics" } ?: "Mathematics",
            completedChapterIds = wsDoc?.completedChapterIds?.toSet() ?: emptySet(),
            timetableSlots = (content.timetable as? StreamState.Data)?.value ?: emptyList(),
            creatorScripts = (content.scripts as? StreamState.Data)?.value ?: emptyList(),
            creatorIdeas = (content.ideas as? StreamState.Data)?.value ?: emptyList(),
            creatorUploads = (extra.uploads as? StreamState.Data)?.value ?: emptyList(),
            youtubeChannel = yt.channel,
            isYouTubeConnected = yt.channel != null && !yt.accessToken.isNullOrBlank(),
            isYouTubeConnecting = yt.isConnecting,
            youtubeError = yt.error,
            uploadProgress = yt.uploadProgress,
            creativeGallery = extra.gallery,
            selectedAspectRatio = wsDoc?.selectedAspectRatio?.ifBlank { "16:9" } ?: "16:9",
            devCodeHtml = wsDoc?.devCodeHtml?.ifBlank { DEFAULT_DEV_CODE } ?: DEFAULT_DEV_CODE,
            devRunJsEnabled = nav.devRunJsEnabled,
            activityLog = (extra.activities as? StreamState.Data)?.value ?: emptyList(),
            statusMessage = nav.statusMessage ?: nav.syncError ?: streamError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = seedLocalState.copy(
            showSplash = false,
            profile = UserProfile(
                displayName = initialDisplayName.ifBlank { "Explorer" },
                email = initialEmail,
                roleLabel = "Student · Creator · Builder"
            )
        )
    )

    init {
        viewModelScope.launch {
            val res = repository.ensureWorkspaceInitialized(
                userId = currentUserId,
                displayName = initialDisplayName,
                email = initialEmail,
                seedLocalState = seedLocalState
            )
            res.onFailure { err ->
                navState.update { it.copy(syncError = err.extractFirestoreMessage("Failed to initialize cloud workspace")) }
            }
        }
    }

    // --- Navigation & Local UI ---

    override fun selectTab(tab: NexoraTab, subTab: Int?) {
        navState.update { state ->
            state.copy(
                currentTab = tab,
                inSettings = false,
                activeStudySubTab = if (tab == NexoraTab.STUDY && subTab != null) subTab else state.activeStudySubTab,
                activeStudioSubTab = if (tab == NexoraTab.STUDIO && subTab != null) subTab else state.activeStudioSubTab,
                activeToolsSubTab = if (tab == NexoraTab.TOOLS && subTab != null) subTab else state.activeToolsSubTab
            )
        }
    }

    override fun setStudySubTab(index: Int) = navState.update { it.copy(activeStudySubTab = index) }
    override fun setStudioSubTab(index: Int) = navState.update { it.copy(activeStudioSubTab = index) }
    override fun setToolsSubTab(index: Int) = navState.update { it.copy(activeToolsSubTab = index) }
    override fun openSettings() = navState.update { it.copy(inSettings = true) }
    override fun closeSettings() = navState.update { it.copy(inSettings = false) }
    override fun updateSearchQuery(query: String) = navState.update { it.copy(searchQuery = query) }
    override fun clearStatusMessage() = navState.update { it.copy(statusMessage = null, syncError = null) }

    // --- Workspace Preferences & Profile ---

    override fun setDarkTheme(dark: Boolean) {
        localStore.saveState(uiState.value.copy(isDarkTheme = dark))
        launchMutation("Switched theme", if (dark) "Dark obsidian mode" else "Light precision mode", "Settings") {
            repository.updateWorkspaceFields(currentUserId, mapOf("darkTheme" to dark))
        }
    }

    override fun setLanguage(language: AppLanguage) {
        launchMutation("Updated language", language.displayName, "Settings") {
            repository.updateWorkspaceFields(currentUserId, mapOf("language" to language.name))
        }
    }

    override fun setNotifications(enabled: Boolean) {
        launchMutation {
            repository.updateWorkspaceFields(currentUserId, mapOf("notificationsEnabled" to enabled))
        }
    }

    override fun setAiProvider(option: AiProviderOption, modelLabel: String, endpoint: String) {
        launchMutation("Updated AI provider selection", option.label, "Settings") {
            repository.updateWorkspaceFields(
                currentUserId,
                mapOf(
                    "aiProvider" to option.name,
                    "selectedModelLabel" to modelLabel.ifBlank { option.label }.take(100),
                    "localEndpointUrl" to endpoint.trim().take(300)
                )
            )
        }
    }

    override fun updateProfile(name: String, role: String) {
        val cleanName = name.trim().ifBlank { "Explorer" }.take(60)
        val cleanRole = role.trim().ifBlank { "Student · Creator · Builder" }.take(100)
        launchMutation("Updated profile", cleanName, "Profile", "Profile saved to cloud") {
            repository.updateWorkspaceFields(
                currentUserId,
                mapOf("displayName" to cleanName, "roleLabel" to cleanRole)
            )
        }
    }

    // --- AI Assistant Conversations (Cloud Persisted) ---

    override fun createNewConversation() {
        val current = uiState.value
        viewModelScope.launch {
            val res = repository.createConversation(
                userId = currentUserId,
                title = "New Conversation",
                modelLabel = current.selectedModelLabel,
                languageCode = current.language.shortCode,
                timeLabel = nowShort()
            )
            res.onSuccess { newId ->
                selectedConvoIdFlow.value = newId
                navState.update { it.copy(activeConversationId = newId) }
                repository.logActivity(currentUserId, "Started conversation draft", current.aiProvider.label, "AI", nowShort())
            }.onFailure { err ->
                reportError(err, "Failed to create conversation")
            }
        }
    }

    override fun selectConversation(id: String) {
        selectedConvoIdFlow.value = id
        navState.update { it.copy(activeConversationId = id) }
    }

    override fun renameConversation(id: String, newTitle: String) {
        if (newTitle.isBlank()) return
        launchMutation {
            repository.renameConversation(currentUserId, id, newTitle, nowShort())
        }
    }

    override fun deleteConversation(id: String) {
        launchMutation("Deleted conversation", "", "AI") {
            repository.deleteConversation(currentUserId, id)
        }
    }

    override fun sendPromptDraft(rawText: String) {
        val prompt = rawText.trim()
        if (prompt.isEmpty()) return
        val current = uiState.value
        val status = aiGateway.getStatus(current.aiProvider, current.selectedModelLabel)
        val noticeText = when (status) {
            is AiProviderStatus.Disconnected ->
                "Disconnected: ${status.reason} Your prompt is synced in your cloud history so you can retry once a live provider is connected in Stage 4."
            is AiProviderStatus.Ready -> "Provider ready."
        }
        val activeConvo = current.conversations.firstOrNull { it.id == current.activeConversationId }
        val shouldUpdateTitle = activeConvo == null || activeConvo.title == "New Conversation"

        viewModelScope.launch {
            val res = repository.appendPromptDraft(
                userId = currentUserId,
                conversationId = current.activeConversationId,
                promptText = prompt,
                noticeText = noticeText,
                modelLabel = current.selectedModelLabel,
                languageCode = current.language.shortCode,
                timeLabel = nowShort(),
                shouldUpdateTitle = shouldUpdateTitle
            )
            res.onSuccess { convoId ->
                selectedConvoIdFlow.value = convoId
                navState.update { it.copy(activeConversationId = convoId) }
                repository.logActivity(currentUserId, "Saved prompt draft", prompt.take(40), "AI", nowShort())
            }.onFailure { err ->
                reportError(err, "Failed to save prompt draft")
            }
        }
    }

    // --- Study Master (Cloud Persisted) ---

    override fun selectClassLevel(classLevel: Int) {
        val subjects = StudyCurriculum.subjectsForClass(classLevel)
        val currentSubj = uiState.value.selectedSubject
        val nextSubject = if (currentSubj in subjects) currentSubj else subjects.first()
        launchMutation {
            repository.updateWorkspaceFields(
                currentUserId,
                mapOf(
                    "selectedClassLevel" to classLevel.coerceIn(6, 12),
                    "selectedSubject" to nextSubject.take(60)
                )
            )
        }
    }

    override fun selectSubject(subject: String) {
        launchMutation {
            repository.updateWorkspaceFields(currentUserId, mapOf("selectedSubject" to subject.take(60)))
        }
    }

    override fun toggleChapterCompleted(chapterId: String, chapterTitle: String) {
        val next = uiState.value.completedChapterIds.toMutableSet()
        if (!next.add(chapterId)) next.remove(chapterId)
        launchMutation("Updated study progress", chapterTitle, "Study") {
            repository.updateWorkspaceFields(
                currentUserId,
                mapOf("completedChapterIds" to next.take(200))
            )
        }
    }

    override fun addTimetableSlot(day: String, time: String, subject: String, focus: String) {
        if (subject.isBlank() || time.isBlank()) return
        launchMutation("Added study slot", "$day · $subject", "Study") {
            repository.addTimetableSlot(currentUserId, day, time, subject, focus)
        }
    }

    override fun deleteTimetableSlot(id: String) {
        launchMutation { repository.deleteTimetableSlot(currentUserId, id) }
    }

    // --- Creator Studio & YouTube (Stage 3) ---

    override fun addCreatorIdea(title: String, format: String, plannedDay: String, notes: String) {
        if (title.isBlank()) return
        launchMutation("Added video idea", title.trim(), "Studio") {
            repository.addCreatorIdea(currentUserId, title, format, plannedDay, notes)
        }
    }

    override fun updateCreatorIdea(
        id: String,
        title: String,
        format: String,
        plannedDay: String,
        status: String,
        notes: String
    ) {
        if (title.isBlank()) return
        launchMutation("Updated video project", title.trim(), "Studio", "Project updated") {
            repository.updateCreatorIdea(currentUserId, id, title, format, plannedDay, status, notes)
        }
    }

    override fun cycleIdeaStatus(id: String) {
        val idea = uiState.value.creatorIdeas.firstOrNull { it.id == id } ?: return
        val next = when (idea.status) {
            "Idea" -> "Scripting"
            "Scripting" -> "Filming"
            "Filming" -> "Ready"
            else -> "Idea"
        }
        launchMutation { repository.updateIdeaStatus(currentUserId, id, next) }
    }

    override fun deleteCreatorIdea(id: String) {
        launchMutation { repository.deleteCreatorIdea(currentUserId, id) }
    }

    override fun saveCreatorScript(
        id: String?,
        title: String,
        format: String,
        hook: String,
        body: String,
        description: String,
        hashtags: String,
        thumbnailConcept: String
    ) {
        if (title.isBlank()) return
        launchMutation(
            if (id == null) "Created script draft" else "Updated script draft",
            title.trim(),
            "Studio",
            "Script synced to cloud"
        ) {
            repository.saveCreatorScript(
                userId = currentUserId,
                scriptId = id,
                title = title,
                format = format,
                hook = hook,
                body = body,
                description = description,
                hashtags = hashtags,
                timeLabel = nowShort(),
                thumbnailConcept = thumbnailConcept
            )
        }
    }

    override fun deleteCreatorScript(id: String) {
        launchMutation("Deleted script", "", "Studio") {
            repository.deleteCreatorScript(currentUserId, id)
        }
    }

    override fun setYouTubeConnecting(connecting: Boolean) {
        youTubeSessionFlow.update { it.copy(isConnecting = connecting, error = if (connecting) null else it.error) }
    }

    override fun setYouTubeError(message: String?) {
        youTubeSessionFlow.update { it.copy(isConnecting = false, error = message) }
    }

    override fun onYouTubeAuthorized(accessToken: String) {
        youTubeSessionFlow.update { it.copy(isConnecting = true, error = null) }
        viewModelScope.launch {
            val res = youTubeApi.fetchMyChannel(accessToken)
            res.onSuccess { channel ->
                youTubeSessionFlow.update {
                    it.copy(
                        accessToken = accessToken,
                        channel = channel,
                        isConnecting = false,
                        error = null
                    )
                }
                repository.logActivity(currentUserId, "Linked YouTube channel", channel.title, "Studio", nowShort())
                navState.update { it.copy(statusMessage = "Connected ${channel.title}") }
            }.onFailure { err ->
                youTubeSessionFlow.update {
                    it.copy(
                        accessToken = null,
                        channel = null,
                        isConnecting = false,
                        error = err.localizedMessage ?: "Failed to load YouTube channel details."
                    )
                }
            }
        }
    }

    override fun disconnectYouTube(context: Context) {
        val currentSession = youTubeSessionFlow.value
        youTubeSessionFlow.value = YouTubeSessionState()
        viewModelScope.launch {
            YouTubeOAuthHelper.disconnectYouTubeAccess(currentSession.accessToken)
            repository.logActivity(currentUserId, "Disconnected YouTube channel", "", "Studio", nowShort())
            navState.update { it.copy(statusMessage = "YouTube channel disconnected") }
        }
    }

    override fun clearUploadProgress() {
        youTubeSessionFlow.update { it.copy(uploadProgress = UploadProgressState.Idle) }
    }

    override fun approveAndUploadVideo(
        context: Context,
        videoUri: Uri,
        title: String,
        description: String,
        tags: String,
        privacyStatus: String,
        madeForKids: Boolean
    ) {
        val session = youTubeSessionFlow.value
        val token = session.accessToken
        val channel = session.channel
        if (token.isNullOrBlank() || channel == null) {
            youTubeSessionFlow.update { it.copy(error = "Connect your YouTube channel before uploading.") }
            return
        }
        if (session.uploadProgress is UploadProgressState.Uploading) {
            return
        }
        val cleanTitle = title.trim().take(100)
        if (cleanTitle.isEmpty()) return

        viewModelScope.launch {
            val videoMeta = youTubeApi.inspectPickedVideo(context, videoUri)
            val createRes = repository.createUploadRecord(
                userId = currentUserId,
                title = cleanTitle,
                description = description,
                tags = tags,
                privacyStatus = privacyStatus,
                madeForKids = madeForKids,
                channelId = channel.channelId,
                channelTitle = channel.title,
                videoDisplayName = videoMeta.displayName,
                videoSizeBytes = videoMeta.sizeBytes,
                approvedAtLabel = nowShort()
            )
            val recordId = createRes.getOrElse { err ->
                reportError(err, "Unable to create upload record")
                return@launch
            }

            repository.logActivity(currentUserId, "Approved YouTube upload", cleanTitle, "Studio", nowShort())
            youTubeSessionFlow.update {
                it.copy(
                    uploadProgress = UploadProgressState.Uploading(
                        recordId = recordId,
                        title = cleanTitle,
                        progress = 0f,
                        bytesSent = 0L,
                        totalBytes = videoMeta.sizeBytes
                    )
                )
            }

            val uploadRes = youTubeApi.uploadVideoResumable(
                context = context,
                accessToken = token,
                videoMeta = videoMeta,
                title = cleanTitle,
                description = description,
                tagsCsv = tags,
                privacyStatus = privacyStatus,
                madeForKids = madeForKids,
                onProgress = { sent, total ->
                    val pct = if (total > 0L) (sent.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                    youTubeSessionFlow.update { state ->
                        state.copy(
                            uploadProgress = UploadProgressState.Uploading(
                                recordId = recordId,
                                title = cleanTitle,
                                progress = pct,
                                bytesSent = sent,
                                totalBytes = total
                            )
                        )
                    }
                }
            )

            uploadRes.onSuccess { youtubeVideoId ->
                repository.updateUploadStatus(
                    userId = currentUserId,
                    uploadId = recordId,
                    status = "UPLOADED",
                    youtubeVideoId = youtubeVideoId
                )
                repository.logActivity(currentUserId, "Uploaded video to YouTube", "$cleanTitle ($youtubeVideoId)", "Studio", nowShort())
                youTubeSessionFlow.update {
                    it.copy(uploadProgress = UploadProgressState.Succeeded(recordId, cleanTitle, youtubeVideoId))
                }
                navState.update { it.copy(statusMessage = "Uploaded to YouTube ($privacyStatus)") }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "YouTube upload failed."
                repository.updateUploadStatus(
                    userId = currentUserId,
                    uploadId = recordId,
                    status = "FAILED",
                    errorMessage = msg
                )
                youTubeSessionFlow.update {
                    it.copy(uploadProgress = UploadProgressState.Failed(recordId, cleanTitle, msg))
                }
            }
        }
    }

    override fun deleteUploadRecord(id: String) {
        launchMutation { repository.deleteUploadRecord(currentUserId, id) }
    }

    // --- Productivity: Tasks, Habits, Goals, Notes (Cloud Persisted) ---

    override fun addTask(title: String, category: String, priority: TaskPriority) {
        if (title.isBlank()) return
        launchMutation("Added task", title.trim(), "Tools") {
            repository.addTask(currentUserId, title, category, priority)
        }
    }

    override fun toggleTask(id: String) {
        val task = uiState.value.tasks.firstOrNull { it.id == id } ?: return
        launchMutation {
            repository.toggleTask(currentUserId, id, !task.isDone)
        }
    }

    override fun deleteTask(id: String) {
        launchMutation { repository.deleteTask(currentUserId, id) }
    }

    override fun addHabit(title: String, schedule: String) {
        if (title.isBlank()) return
        launchMutation("Added habit", title.trim(), "Tools") {
            repository.addHabit(currentUserId, title, schedule)
        }
    }

    override fun toggleHabit(id: String) {
        val habit = uiState.value.habits.firstOrNull { it.id == id } ?: return
        launchMutation { repository.toggleHabit(currentUserId, habit) }
    }

    override fun addGoal(title: String, area: String, target: String) {
        if (title.isBlank()) return
        launchMutation("Added goal", title.trim(), "Tools") {
            repository.addGoal(currentUserId, title, area, target)
        }
    }

    override fun updateGoalProgress(id: String, delta: Int) {
        val goal = uiState.value.goals.firstOrNull { it.id == id } ?: return
        val next = (goal.progressPercent + delta).coerceIn(0, 100)
        launchMutation { repository.updateGoalProgress(currentUserId, id, next) }
    }

    override fun deleteGoal(id: String) {
        launchMutation { repository.deleteGoal(currentUserId, id) }
    }

    override fun addNote(title: String, content: String) {
        if (title.isBlank() && content.isBlank()) return
        launchMutation("Saved note", title.trim().ifBlank { "Untitled Note" }, "Tools") {
            repository.addNote(currentUserId, title, content, nowShort())
        }
    }

    override fun deleteNote(id: String) {
        launchMutation { repository.deleteNote(currentUserId, id) }
    }

    // --- Developer Lab & Creative Lab ---

    override fun updateDevCode(code: String) {
        launchMutation {
            repository.updateWorkspaceFields(currentUserId, mapOf("devCodeHtml" to code.take(20000)))
        }
    }

    override fun formatDevCode() {
        val current = uiState.value.devCodeHtml
        val formatted = current
            .replace(Regex(">\\s+<"), ">\n<")
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .trim()
        launchMutation("Formatted HTML snippet", "", "Tools", "Code formatted") {
            repository.updateWorkspaceFields(currentUserId, mapOf("devCodeHtml" to formatted.take(20000)))
        }
    }

    override fun selectAspectRatio(ratio: String) {
        launchMutation {
            repository.updateWorkspaceFields(currentUserId, mapOf("selectedAspectRatio" to ratio))
        }
    }

    override fun addCreativeAsset(uriString: String, label: String) {
        val currentRatio = uiState.value.selectedAspectRatio
        val updated = listOf(com.example.data.CreativeAssetRef(newId(), uriString, label, currentRatio)) + galleryFlow.value
        galleryFlow.value = updated
        localStore.saveState(uiState.value.copy(creativeGallery = updated))
    }

    override fun removeCreativeAsset(id: String) {
        val updated = galleryFlow.value.filterNot { it.id == id }
        galleryFlow.value = updated
        localStore.saveState(uiState.value.copy(creativeGallery = updated))
    }

    override fun exportDataJson(): String = localStore.exportAsJson(uiState.value)

    override fun resetAllLocalData() {
        localStore.clearAll()
        galleryFlow.value = emptyList()
        launchMutation(successToast = "Cloud workspace reset") {
            repository.resetUserWorkspaceData(currentUserId, initialDisplayName, initialEmail)
        }
    }

    private fun launchMutation(
        logTitle: String? = null,
        logDetail: String = "",
        logSection: String = "",
        successToast: String? = null,
        block: suspend () -> Result<Unit>
    ) {
        viewModelScope.launch {
            val res = block()
            res.onSuccess {
                if (logTitle != null) {
                    repository.logActivity(currentUserId, logTitle, logDetail, logSection, nowShort())
                }
                if (successToast != null) {
                    navState.update { it.copy(statusMessage = successToast) }
                }
            }.onFailure { err ->
                reportError(err, "Failed to sync change")
            }
        }
    }

    private fun reportError(err: Throwable, fallback: String) {
        navState.update { it.copy(syncError = err.extractFirestoreMessage(fallback)) }
    }

    private fun newId(): String = java.util.UUID.randomUUID().toString().take(8)
    private fun nowShort(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

    private data class CoreBundle(
        val workspace: StreamState<UserWorkspaceDoc?>,
        val tasks: StreamState<List<NexoraTask>>,
        val habits: StreamState<List<NexoraHabit>>,
        val goals: StreamState<List<NexoraGoal>>,
        val notes: StreamState<List<NexoraNote>>
    )

    private data class ContentBundle(
        val conversations: StreamState<List<ChatConversation>>,
        val activeMessages: StreamState<List<ChatMessage>>,
        val timetable: StreamState<List<TimetableSlot>>,
        val scripts: StreamState<List<CreatorScript>>,
        val ideas: StreamState<List<CreatorIdea>>
    )

    private data class StudioExtraBundle(
        val uploads: StreamState<List<YouTubeUploadRecord>>,
        val activities: StreamState<List<ActivityEntry>>,
        val gallery: List<com.example.data.CreativeAssetRef>,
        val youTubeSession: YouTubeSessionState
    )

    private companion object {
        const val TAG = "NexoraCloudVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
