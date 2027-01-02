package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.NexoraAiService
import com.example.data.ActivityEntry
import com.example.data.AiAttachment
import com.example.data.AiProviderConfig
import com.example.data.AiProviderOption
import com.example.data.AppLanguage
import com.example.data.ChatConversation
import com.example.data.ChatMessage
import com.example.data.CreativeAssetRef
import com.example.data.CreatorIdea
import com.example.data.CreatorScript
import com.example.data.DEFAULT_DEV_CODE
import com.example.data.LiveAiProviderGateway
import com.example.data.NexoraGoal
import com.example.data.NexoraHabit
import com.example.data.NexoraLocalStore
import com.example.data.NexoraNote
import com.example.data.NexoraTab
import com.example.data.NexoraTask
import com.example.data.NexoraUiState
import com.example.data.SearchableTool
import com.example.data.StudyCurriculum
import com.example.data.StudyFlashcard
import com.example.data.StudyQuizQuestion
import com.example.data.TaskPriority
import com.example.data.TimetableSlot
import com.example.data.UploadProgressState
import com.example.data.UserProfile
import com.example.data.WorkspaceAutomationReport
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
import java.util.UUID

private sealed interface StreamState<out T> {
    data object Loading : StreamState<Nothing>
    data class Data<T>(val value: T) : StreamState<T>
    data class Error(val message: String) : StreamState<Nothing>
}

private data class LocalNavState(
    val currentTab: NexoraTab = NexoraTab.HOME,
    val inSettings: Boolean = false,
    val inModelManager: Boolean = false,
    val activeStudySubTab: Int = 0,
    val activeStudioSubTab: Int = 0,
    val activeToolsSubTab: Int = 0,
    val searchQuery: String = "",
    val activeConversationId: String? = null,
    val devRunJsEnabled: Boolean = false,
    val statusMessage: String? = null,
    val syncError: String? = null,
    val reducedMotionEnabled: Boolean = false
)

private data class AiSessionState(
    val providerConfigs: Map<AiProviderOption, AiProviderConfig> = emptyMap(),
    val localProviderOverride: AiProviderOption? = null,
    val localModelOverride: String? = null,
    val localEndpointOverride: String? = null,
    val pendingAttachments: List<AiAttachment> = emptyList(),
    val isAiStreaming: Boolean = false,
    val streamingDraftText: String = "",
    val streamingConvoId: String? = null,
    val pendingUserMessage: ChatMessage? = null,
    val isTestingConnection: Boolean = false,
    val connectionTestFeedback: String? = null,
    val isAutomating: Boolean = false,
    val lastAutomationReport: WorkspaceAutomationReport? = null,
    val isGeneratingStudyContent: Boolean = false,
    val aiStudyExplanation: String? = null,
    val aiStudyQuiz: List<StudyQuizQuestion> = emptyList(),
    val aiStudyFlashcards: List<StudyFlashcard> = emptyList(),
    val isAssistingCreator: Boolean = false,
    val isAssistingDevCode: Boolean = false,
    val isGeneratingImage: Boolean = false,
    val imageGenError: String? = null
)

private data class YouTubeSessionState(
    val accessToken: String? = null,
    val channel: YouTubeChannelInfo? = null,
    val isConnecting: Boolean = false,
    val error: String? = null,
    val uploadProgress: UploadProgressState = UploadProgressState.Idle,
    val savedApiKey: String = "",
    val savedChannelQuery: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
class NexoraCloudViewModel(
    appContext: Context,
    private val repository: NexoraCloudRepository,
    private val localStore: NexoraLocalStore,
    private val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String,
    private val aiService: NexoraAiService = NexoraAiService(appContext.applicationContext),
    private val youTubeApi: YouTubeApiService = YouTubeApiService()
) : ViewModel(), NexoraWorkspaceContract {

    override val aiGateway = LiveAiProviderGateway(appContext.applicationContext)

    override val searchableTools: List<SearchableTool> = listOf(
        SearchableTool("st_ai", "AI Assistant", "Live multi-provider chat, files & automation", NexoraTab.AI),
        SearchableTool("st_study_ch", "Study Master · Chapters", "CBSE Class 6–12 outlines & AI Tutor", NexoraTab.STUDY, 0),
        SearchableTool("st_study_qz", "Study Master · Quiz", "Practice & AI-generated CBSE MCQs", NexoraTab.STUDY, 1),
        SearchableTool("st_study_fc", "Study Master · Flashcards", "Interactive & AI concept recall deck", NexoraTab.STUDY, 2),
        SearchableTool("st_study_tt", "Study Master · Timetable", "Cloud-synced weekly study schedule", NexoraTab.STUDY, 3),
        SearchableTool("st_studio_ws", "Creator Studio · Ideas", "Video pipeline, AI ideas & Shorts planner", NexoraTab.STUDIO, 0),
        SearchableTool("st_studio_sc", "Script Workspace", "AI script writer, hooks & thumbnail concepts", NexoraTab.STUDIO, 1),
        SearchableTool("st_studio_cal", "Content Calendar", "Weekly upload schedule & production status", NexoraTab.STUDIO, 2),
        SearchableTool("st_studio_yt", "YouTube Studio & Uploads", "OAuth, API Key & token channel link + uploads", NexoraTab.STUDIO, 3),
        SearchableTool("st_tools_prod", "Productivity & Tasks", "Cloud-synced tasks, habits, goals & notes", NexoraTab.TOOLS, 0),
        SearchableTool("st_tools_dev", "Developer Lab", "AI HTML/CSS/JS builder & live sandbox", NexoraTab.TOOLS, 1),
        SearchableTool("st_tools_cre", "Creative Lab", "AI image generator, gallery & aspect ratios", NexoraTab.TOOLS, 2),
        SearchableTool("st_profile", "Profile & Cloud Sync", "Account summary & workspace export", NexoraTab.PROFILE)
    )

    private var activeStreamJob: kotlinx.coroutines.Job? = null
    private val seedLocalState = localStore.loadState()
    private val navState = MutableStateFlow(
        LocalNavState(reducedMotionEnabled = seedLocalState.reducedMotionEnabled)
    )
    private val selectedConvoIdFlow = MutableStateFlow<String?>(null)
    private val galleryFlow = MutableStateFlow(seedLocalState.creativeGallery)
    private val aiSessionFlow = MutableStateFlow(
        AiSessionState(
            providerConfigs = localStore.loadProviderConfigs(),
            localProviderOverride = seedLocalState.aiProvider,
            localModelOverride = seedLocalState.selectedModelLabel,
            localEndpointOverride = seedLocalState.localEndpointUrl
        )
    )
    private val youTubeSessionFlow = MutableStateFlow(
        YouTubeSessionState(
            channel = localStore.loadVerifiedYouTubeChannel(),
            savedApiKey = localStore.loadYouTubeApiKey(),
            savedChannelQuery = localStore.loadYouTubeChannelQuery()
        )
    )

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
        youTubeSessionFlow,
        aiSessionFlow
    ) { uploads, activities, gallery, yt, aiSession ->
        StudioExtraBundle(uploads, activities, gallery, yt, aiSession)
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

        val ai = extra.aiSession
        val rawActiveMessages = (content.activeMessages as? StreamState.Data)?.value ?: emptyList()
        val activeMessages = if (ai.isAiStreaming && ai.pendingUserMessage != null &&
            (ai.streamingConvoId == null || ai.streamingConvoId == activeConvoId)
        ) {
            if (rawActiveMessages.any { it.id == ai.pendingUserMessage.id || it.text == ai.pendingUserMessage.text && it.timestamp == ai.pendingUserMessage.timestamp }) {
                rawActiveMessages
            } else {
                rawActiveMessages + ai.pendingUserMessage
            }
        } else {
            rawActiveMessages
        }

        val baseConvos = (content.conversations as? StreamState.Data)?.value ?: emptyList()
        val conversations = if (ai.isAiStreaming && activeConvoId == null && ai.pendingUserMessage != null) {
            listOf(
                ChatConversation(
                    id = "streaming_new",
                    title = ai.pendingUserMessage.text.take(30),
                    modelLabel = ai.localModelOverride ?: AiProviderOption.GEMINI_AI_LOGIC.defaultModel,
                    languageCode = seedLocalState.language.shortCode,
                    updatedAt = ai.pendingUserMessage.timestamp,
                    messages = listOf(ai.pendingUserMessage)
                )
            ) + baseConvos
        } else {
            baseConvos.map { c ->
                if (c.id == activeConvoId) c.copy(messages = activeMessages) else c
            }
        }

        val language = AppLanguage.entries.firstOrNull { it.name == wsDoc?.language }
            ?: seedLocalState.language

        val wsProvider = AiProviderOption.entries.firstOrNull { it.name == wsDoc?.aiProvider }
        val provider = ai.localProviderOverride
            ?: wsProvider?.takeIf { it != AiProviderOption.NONE }
            ?: AiProviderOption.GEMINI_AI_LOGIC

        val modelLabel = ai.localModelOverride?.takeIf { !it.contains("Stage 4", ignoreCase = true) }
            ?: wsDoc?.selectedModelLabel?.takeIf { it.isNotBlank() && !it.contains("Stage 4", ignoreCase = true) }
            ?: ai.providerConfigs[provider]?.modelName?.ifBlank { provider.defaultModel }
            ?: provider.defaultModel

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
            inModelManager = nav.inModelManager,
            activeStudySubTab = nav.activeStudySubTab,
            activeStudioSubTab = nav.activeStudioSubTab,
            activeToolsSubTab = nav.activeToolsSubTab,
            isDarkTheme = wsDoc?.darkTheme ?: seedLocalState.isDarkTheme,
            reducedMotionEnabled = nav.reducedMotionEnabled,
            language = language,
            notificationsEnabled = wsDoc?.notificationsEnabled ?: true,
            aiProvider = provider,
            selectedModelLabel = modelLabel,
            localEndpointUrl = ai.localEndpointOverride ?: wsDoc?.localEndpointUrl.orEmpty(),
            providerConfigs = ai.providerConfigs,
            pendingAttachments = ai.pendingAttachments,
            isAiStreaming = ai.isAiStreaming,
            streamingDraftText = ai.streamingDraftText,
            isTestingConnection = ai.isTestingConnection,
            connectionTestFeedback = ai.connectionTestFeedback,
            isAutomating = ai.isAutomating,
            lastAutomationReport = ai.lastAutomationReport,
            isGeneratingStudyContent = ai.isGeneratingStudyContent,
            aiStudyExplanation = ai.aiStudyExplanation,
            aiStudyQuiz = ai.aiStudyQuiz,
            aiStudyFlashcards = ai.aiStudyFlashcards,
            isAssistingCreator = ai.isAssistingCreator,
            isAssistingDevCode = ai.isAssistingDevCode,
            isGeneratingImage = ai.isGeneratingImage,
            imageGenError = ai.imageGenError,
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
            activeConversationId = if (ai.isAiStreaming && activeConvoId == null && ai.pendingUserMessage != null) "streaming_new" else activeConvoId,
            selectedClassLevel = (wsDoc?.selectedClassLevel?.toInt() ?: 10).coerceIn(6, 12),
            selectedSubject = wsDoc?.selectedSubject?.ifBlank { "Mathematics" } ?: "Mathematics",
            completedChapterIds = wsDoc?.completedChapterIds?.toSet() ?: emptySet(),
            timetableSlots = (content.timetable as? StreamState.Data)?.value ?: emptyList(),
            creatorScripts = (content.scripts as? StreamState.Data)?.value ?: emptyList(),
            creatorIdeas = (content.ideas as? StreamState.Data)?.value ?: emptyList(),
            creatorUploads = (extra.uploads as? StreamState.Data)?.value ?: emptyList(),
            youtubeChannel = yt.channel,
            isYouTubeConnected = yt.channel != null,
            isYouTubeConnecting = yt.isConnecting,
            youtubeError = yt.error,
            youtubeApiKeySaved = yt.savedApiKey,
            youtubeChannelQuerySaved = yt.savedChannelQuery,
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
                inModelManager = false,
                activeStudySubTab = if (tab == NexoraTab.STUDY && subTab != null) subTab else state.activeStudySubTab,
                activeStudioSubTab = if (tab == NexoraTab.STUDIO && subTab != null) subTab else state.activeStudioSubTab,
                activeToolsSubTab = if (tab == NexoraTab.TOOLS && subTab != null) subTab else state.activeToolsSubTab
            )
        }
    }

    override fun setStudySubTab(index: Int) = navState.update { it.copy(activeStudySubTab = index) }
    override fun setStudioSubTab(index: Int) = navState.update { it.copy(activeStudioSubTab = index) }
    override fun setToolsSubTab(index: Int) = navState.update { it.copy(activeToolsSubTab = index) }
    override fun openSettings() = navState.update { it.copy(inSettings = true, inModelManager = false) }
    override fun closeSettings() = navState.update { it.copy(inSettings = false) }
    override fun openModelManager() = navState.update { it.copy(inModelManager = true, inSettings = false) }
    override fun closeModelManager() = navState.update { it.copy(inModelManager = false) }
    override fun applyAndTestModel(option: AiProviderOption, baseUrl: String, modelId: String) {
        val existingKey = aiSessionFlow.value.providerConfigs[option]?.apiKey.orEmpty()
        val resolvedUrl = baseUrl.trim().ifBlank {
            aiSessionFlow.value.providerConfigs[option]?.baseUrl.orEmpty().ifBlank { option.defaultBaseUrl }
        }
        val resolvedModel = modelId.trim().ifBlank { option.defaultModel }
        if (option.requiresCredentials && existingKey.isBlank()) {
            saveProviderConfig(option, existingKey, resolvedUrl, resolvedModel, activate = true)
            navState.update {
                it.copy(
                    statusMessage = "Saved $resolvedModel. Add an API key in Settings → AI Provider to verify."
                )
            }
            return
        }
        testProviderConnection(option, existingKey, resolvedUrl, resolvedModel)
    }
    override fun updateSearchQuery(query: String) = navState.update { it.copy(searchQuery = query) }
    override fun clearStatusMessage() = navState.update { it.copy(statusMessage = null, syncError = null) }

    // --- Workspace Preferences & Per-Provider Credentials ---

    override fun setDarkTheme(dark: Boolean) {
        localStore.saveState(uiState.value.copy(isDarkTheme = dark))
        launchMutation("Switched theme", if (dark) "Dark obsidian mode" else "Light precision mode", "Settings") {
            repository.updateWorkspaceFields(currentUserId, mapOf("darkTheme" to dark))
        }
    }

    override fun setReducedMotion(enabled: Boolean) {
        navState.update { it.copy(reducedMotionEnabled = enabled) }
        localStore.saveState(uiState.value.copy(reducedMotionEnabled = enabled))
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
        val existing = aiSessionFlow.value.providerConfigs[option] ?: AiProviderConfig()
        val chosenModel = modelLabel.ifBlank { existing.modelName.ifBlank { option.defaultModel } }.take(100)
        val chosenUrl = endpoint.ifBlank { existing.baseUrl.ifBlank { option.defaultBaseUrl } }.trim().take(300)

        aiSessionFlow.update {
            it.copy(
                localProviderOverride = option,
                localModelOverride = chosenModel,
                localEndpointOverride = chosenUrl
            )
        }
        localStore.saveState(
            uiState.value.copy(
                aiProvider = option,
                selectedModelLabel = chosenModel,
                localEndpointUrl = chosenUrl
            )
        )
        launchMutation("Selected AI provider", "${option.label} ($chosenModel)", "Settings", "Active AI: ${option.label}") {
            repository.updateWorkspaceFields(
                currentUserId,
                mapOf(
                    "aiProvider" to option.name,
                    "selectedModelLabel" to chosenModel,
                    "localEndpointUrl" to chosenUrl
                )
            )
        }
    }

    override fun saveProviderConfig(
        option: AiProviderOption,
        apiKey: String,
        baseUrl: String,
        modelName: String,
        activate: Boolean
    ) {
        val cleanModel = modelName.trim().ifBlank { option.defaultModel }.take(100)
        val cleanUrl = baseUrl.trim().ifBlank { option.defaultBaseUrl }.take(300)
        val existing = aiSessionFlow.value.providerConfigs[option] ?: AiProviderConfig()
        val updatedCfg = existing.copy(
            apiKey = apiKey.trim(),
            baseUrl = cleanUrl,
            modelName = cleanModel
        )
        // Store credentials strictly locally on-device (never written to Firestore)
        val allConfigs = localStore.saveProviderConfig(option, updatedCfg)
        aiSessionFlow.update {
            it.copy(
                providerConfigs = allConfigs,
                localProviderOverride = if (activate) option else it.localProviderOverride,
                localModelOverride = if (activate) cleanModel else it.localModelOverride,
                localEndpointOverride = if (activate) cleanUrl else it.localEndpointOverride
            )
        }
        if (activate) {
            localStore.saveState(
                uiState.value.copy(
                    aiProvider = option,
                    selectedModelLabel = cleanModel,
                    localEndpointUrl = cleanUrl,
                    providerConfigs = allConfigs
                )
            )
            launchMutation("Saved AI credentials", "${option.label} · $cleanModel", "Settings", "${option.label} saved & activated") {
                repository.updateWorkspaceFields(
                    currentUserId,
                    mapOf(
                        "aiProvider" to option.name,
                        "selectedModelLabel" to cleanModel,
                        "localEndpointUrl" to cleanUrl
                    )
                )
            }
        } else {
            navState.update { it.copy(statusMessage = "${option.label} settings saved") }
        }
    }

    override fun testProviderConnection(
        option: AiProviderOption,
        apiKey: String,
        baseUrl: String,
        modelName: String
    ) {
        val cleanModel = modelName.trim().ifBlank { option.defaultModel }.take(100)
        val cleanUrl = baseUrl.trim().ifBlank { option.defaultBaseUrl }.take(300)
        val testCfg = AiProviderConfig(apiKey = apiKey.trim(), baseUrl = cleanUrl, modelName = cleanModel)
        val savedMap = localStore.saveProviderConfig(option, testCfg)
        aiSessionFlow.update {
            it.copy(
                providerConfigs = savedMap,
                localProviderOverride = option,
                localModelOverride = cleanModel,
                localEndpointOverride = cleanUrl,
                isTestingConnection = true,
                connectionTestFeedback = null
            )
        }
        localStore.saveState(
            uiState.value.copy(
                aiProvider = option,
                selectedModelLabel = cleanModel,
                localEndpointUrl = cleanUrl
            )
        )
        viewModelScope.launch {
            val res = aiService.testConnection(option, testCfg)
            res.onSuccess { msg ->
                val verifiedMap = localStore.saveProviderConfig(option, testCfg.copy(lastTestedOk = true, lastTestMessage = msg))
                aiSessionFlow.update {
                    it.copy(providerConfigs = verifiedMap, isTestingConnection = false, connectionTestFeedback = msg)
                }
                navState.update { it.copy(statusMessage = msg) }
                repository.updateWorkspaceFields(
                    currentUserId,
                    mapOf("aiProvider" to option.name, "selectedModelLabel" to cleanModel, "localEndpointUrl" to cleanUrl)
                )
            }.onFailure { err ->
                val errMsg = err.localizedMessage ?: "Connection failed."
                val failedMap = localStore.saveProviderConfig(option, testCfg.copy(lastTestedOk = false, lastTestMessage = errMsg))
                aiSessionFlow.update {
                    it.copy(providerConfigs = failedMap, isTestingConnection = false, connectionTestFeedback = errMsg)
                }
                navState.update { it.copy(statusMessage = errMsg) }
            }
        }
    }

    override fun clearConnectionTestFeedback() {
        aiSessionFlow.update { it.copy(connectionTestFeedback = null) }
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

    // --- AI Assistant Conversations, Attachments & Automation ---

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
                repository.logActivity(currentUserId, "Started conversation", current.aiProvider.label, "AI", nowShort())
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
        launchMutation { repository.renameConversation(currentUserId, id, newTitle, nowShort()) }
    }

    override fun deleteConversation(id: String) {
        launchMutation("Deleted conversation", "", "AI") {
            repository.deleteConversation(currentUserId, id)
        }
    }

    override fun attachPickedUri(uri: Uri, isImage: Boolean) {
        viewModelScope.launch {
            val att = aiService.inspectAttachment(uri, forceImage = isImage)
            aiSessionFlow.update { s ->
                s.copy(pendingAttachments = (s.pendingAttachments + att).take(5))
            }
        }
    }

    override fun removePendingAttachment(id: String) {
        aiSessionFlow.update { s ->
            s.copy(pendingAttachments = s.pendingAttachments.filterNot { it.id == id })
        }
    }

    override fun clearPendingAttachments() {
        aiSessionFlow.update { it.copy(pendingAttachments = emptyList()) }
    }

    override fun sendPromptDraft(rawText: String) {
        val current = uiState.value
        if (current.isAiStreaming) return
        val prompt = rawText.trim()
        val attachments = current.pendingAttachments
        if (prompt.isEmpty() && attachments.isEmpty()) return

        val effectivePrompt = if (prompt.isNotBlank()) prompt else "Analyze the attached file(s)."
        val attachmentLabel = if (attachments.isNotEmpty()) {
            "[Attached: ${attachments.joinToString(", ") { it.displayName }}]\n"
        } else ""
        val storedPrompt = "$attachmentLabel$effectivePrompt".trim()

        val activeConvoId = current.activeConversationId
        val activeConvo = current.conversations.firstOrNull { it.id == activeConvoId }
        val shouldUpdateTitle = activeConvo == null || activeConvo.title == "New Conversation"
        val historyBefore = activeConvo?.messages.orEmpty()

        val pendingUserMsg = ChatMessage(
            id = "pending_${newId()}",
            role = "user",
            text = storedPrompt,
            timestamp = nowShort(),
            attachmentSummary = attachments.joinToString(", ") { it.displayName }
        )

        aiSessionFlow.update {
            it.copy(
                pendingAttachments = emptyList(),
                isAiStreaming = true,
                streamingDraftText = "",
                streamingConvoId = activeConvoId,
                pendingUserMessage = pendingUserMsg
            )
        }

        val activeProvider = current.aiProvider
        val activeConfig = current.providerConfigs[activeProvider] ?: AiProviderConfig(
            baseUrl = current.localEndpointUrl,
            modelName = current.selectedModelLabel
        )

        activeStreamJob?.cancel()
        activeStreamJob = viewModelScope.launch {
            val acc = StringBuilder()
            var replyRole = "assistant"
            var finalReplyText: String
            try {
                aiService.streamChat(
                    option = activeProvider,
                    config = activeConfig,
                    language = current.language,
                    prompt = effectivePrompt,
                    history = historyBefore,
                    attachments = attachments
                ).collect { delta ->
                    acc.append(delta)
                    aiSessionFlow.update { it.copy(streamingDraftText = acc.toString()) }
                }
                finalReplyText = acc.toString().trim().ifBlank { "No response returned by provider." }
            } catch (e: CancellationException) {
                val partial = acc.toString().trim()
                val stoppedText = if (partial.isNotEmpty()) "$partial\n\n_(Generation stopped)_" else "Generation stopped."
                val stoppedRole = if (partial.isNotEmpty()) "assistant" else "system_notice"
                aiSessionFlow.update {
                    it.copy(
                        isAiStreaming = false,
                        streamingDraftText = "",
                        streamingConvoId = null,
                        pendingUserMessage = null
                    )
                }
                // Persist stopped message non-cancellably on separate scope only if user initiated stop
                viewModelScope.launch {
                    repository.appendPromptDraft(
                        userId = currentUserId,
                        conversationId = activeConvoId,
                        promptText = storedPrompt,
                        noticeText = stoppedText,
                        modelLabel = current.selectedModelLabel,
                        languageCode = current.language.shortCode,
                        timeLabel = nowShort(),
                        shouldUpdateTitle = shouldUpdateTitle,
                        replyRole = stoppedRole
                    ).onSuccess { convoId ->
                        selectedConvoIdFlow.value = convoId
                        navState.update { it.copy(activeConversationId = convoId) }
                    }
                }
                activeStreamJob = null
                throw e
            } catch (e: Exception) {
                replyRole = "system_notice"
                finalReplyText = e.localizedMessage ?: "Unable to reach AI provider."
                navState.update { it.copy(statusMessage = finalReplyText) }
            } finally {
                activeStreamJob = null
            }

            val res = repository.appendPromptDraft(
                userId = currentUserId,
                conversationId = activeConvoId,
                promptText = storedPrompt,
                noticeText = finalReplyText,
                modelLabel = current.selectedModelLabel,
                languageCode = current.language.shortCode,
                timeLabel = nowShort(),
                shouldUpdateTitle = shouldUpdateTitle,
                replyRole = replyRole
            )
            aiSessionFlow.update {
                it.copy(
                    isAiStreaming = false,
                    streamingDraftText = "",
                    streamingConvoId = null,
                    pendingUserMessage = null
                )
            }
            res.onSuccess { convoId ->
                selectedConvoIdFlow.value = convoId
                navState.update { it.copy(activeConversationId = convoId) }
                repository.logActivity(currentUserId, "AI chat message", effectivePrompt.take(40), "AI", nowShort())
            }.onFailure { err ->
                reportError(err, "Failed to save chat exchange")
            }
        }
    }

    override fun stopAiGeneration() {
        val job = activeStreamJob
        if (job != null && job.isActive) {
            job.cancel()
        } else {
            aiSessionFlow.update {
                it.copy(
                    isAiStreaming = false,
                    streamingDraftText = "",
                    streamingConvoId = null,
                    pendingUserMessage = null
                )
            }
        }
    }

    override fun regenerateLastResponse() {
        val current = uiState.value
        if (current.isAiStreaming) return
        val convo = current.conversations.firstOrNull { it.id == current.activeConversationId } ?: return
        val lastUserMsg = convo.messages.lastOrNull { it.role == "user" } ?: return
        sendPromptDraft(lastUserMsg.text)
    }

    override fun runWorkspaceAutomation(goal: String) {
        val cleanGoal = goal.trim()
        val current = uiState.value
        if (cleanGoal.isBlank() || current.isAutomating) return
        val attachments = current.pendingAttachments
        val activeConfig = current.providerConfigs[current.aiProvider] ?: AiProviderConfig(
            baseUrl = current.localEndpointUrl,
            modelName = current.selectedModelLabel
        )
        aiSessionFlow.update { it.copy(isAutomating = true) }

        viewModelScope.launch {
            val res = aiService.runWorkspaceAutomation(
                goal = cleanGoal,
                attachments = attachments,
                option = current.aiProvider,
                config = activeConfig,
                language = current.language,
                classLevel = current.selectedClassLevel,
                subject = current.selectedSubject
            )
            res.onSuccess { plan ->
                plan.tasks.forEach { repository.addTask(currentUserId, it.title, it.category, it.priority) }
                plan.habits.forEach { repository.addHabit(currentUserId, it.title, it.schedule) }
                plan.notes.forEach { repository.addNote(currentUserId, it.title, it.content, nowShort()) }
                plan.timetableSlots.forEach { repository.addTimetableSlot(currentUserId, it.day, it.time, it.subject, it.focus) }
                plan.creatorIdeas.forEach { repository.addCreatorIdea(currentUserId, it.title, it.format, it.plannedDay, it.notes) }
                plan.creatorScripts.forEach {
                    repository.saveCreatorScript(
                        userId = currentUserId,
                        scriptId = null,
                        title = it.title,
                        format = it.format,
                        hook = it.hook,
                        body = it.body,
                        description = it.description,
                        hashtags = it.hashtags,
                        timeLabel = nowShort(),
                        thumbnailConcept = it.thumbnailConcept
                    )
                }
                val report = WorkspaceAutomationReport(
                    goal = cleanGoal,
                    summary = plan.summary,
                    createdTasks = plan.tasks.size,
                    createdHabits = plan.habits.size,
                    createdNotes = plan.notes.size,
                    createdSlots = plan.timetableSlots.size,
                    createdIdeas = plan.creatorIdeas.size,
                    createdScripts = plan.creatorScripts.size
                )
                aiSessionFlow.update {
                    it.copy(isAutomating = false, pendingAttachments = emptyList(), lastAutomationReport = report)
                }
                repository.logActivity(currentUserId, "Ran AI automation", cleanGoal.take(40), "AI", nowShort())
                navState.update { it.copy(statusMessage = "Automation applied to cloud workspace") }
            }.onFailure { err ->
                aiSessionFlow.update { it.copy(isAutomating = false) }
                navState.update { it.copy(statusMessage = err.localizedMessage ?: "Automation failed.") }
            }
        }
    }

    override fun clearAutomationReport() {
        aiSessionFlow.update { it.copy(lastAutomationReport = null) }
    }

    // --- Study Master & AI Tutor ---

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
            repository.updateWorkspaceFields(currentUserId, mapOf("completedChapterIds" to next.take(200)))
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

    override fun explainStudyTopic(topic: String) {
        val state = uiState.value
        val clean = topic.trim()
        if (clean.isBlank() || state.isGeneratingStudyContent) return
        val activeConfig = state.providerConfigs[state.aiProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        aiSessionFlow.update { it.copy(isGeneratingStudyContent = true, aiStudyExplanation = null) }
        viewModelScope.launch {
            aiService.explainStudyConcept(clean, state.selectedClassLevel, state.selectedSubject, state.language, state.aiProvider, activeConfig)
                .onSuccess { exp ->
                    aiSessionFlow.update { it.copy(isGeneratingStudyContent = false, aiStudyExplanation = exp) }
                    repository.logActivity(currentUserId, "Study AI explanation", clean.take(40), "Study", nowShort())
                }
                .onFailure { err ->
                    aiSessionFlow.update { it.copy(isGeneratingStudyContent = false) }
                    navState.update { it.copy(statusMessage = err.localizedMessage ?: "Failed to explain topic.") }
                }
        }
    }

    override fun generateAiStudyQuiz(topic: String) {
        val state = uiState.value
        if (state.isGeneratingStudyContent) return
        val activeConfig = state.providerConfigs[state.aiProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        aiSessionFlow.update { it.copy(isGeneratingStudyContent = true) }
        viewModelScope.launch {
            aiService.generateStudyQuiz(topic.trim(), state.selectedClassLevel, state.selectedSubject, state.language, state.aiProvider, activeConfig)
                .onSuccess { quiz ->
                    aiSessionFlow.update { it.copy(isGeneratingStudyContent = false, aiStudyQuiz = quiz) }
                    navState.update { it.copy(statusMessage = "Generated ${quiz.size} AI practice questions") }
                }
                .onFailure { err ->
                    aiSessionFlow.update { it.copy(isGeneratingStudyContent = false) }
                    navState.update { it.copy(statusMessage = err.localizedMessage ?: "Quiz generation failed.") }
                }
        }
    }

    override fun generateAiStudyFlashcards(topic: String) {
        val state = uiState.value
        if (state.isGeneratingStudyContent) return
        val activeConfig = state.providerConfigs[state.aiProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        aiSessionFlow.update { it.copy(isGeneratingStudyContent = true) }
        viewModelScope.launch {
            aiService.generateStudyFlashcards(topic.trim(), state.selectedClassLevel, state.selectedSubject, state.language, state.aiProvider, activeConfig)
                .onSuccess { cards ->
                    aiSessionFlow.update { it.copy(isGeneratingStudyContent = false, aiStudyFlashcards = cards) }
                    navState.update { it.copy(statusMessage = "Generated ${cards.size} AI flashcards") }
                }
                .onFailure { err ->
                    aiSessionFlow.update { it.copy(isGeneratingStudyContent = false) }
                    navState.update { it.copy(statusMessage = err.localizedMessage ?: "Flashcard generation failed.") }
                }
        }
    }

    override fun clearStudyAiOutputs() {
        aiSessionFlow.update { it.copy(aiStudyExplanation = null, aiStudyQuiz = emptyList(), aiStudyFlashcards = emptyList()) }
    }

    // --- Creator Studio & YouTube ---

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

    override fun generateAiCreatorIdeas(niche: String, format: String) {
        val state = uiState.value
        val clean = niche.trim()
        if (clean.isBlank() || state.isAssistingCreator) return
        val activeConfig = state.providerConfigs[state.aiProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        aiSessionFlow.update { it.copy(isAssistingCreator = true) }
        viewModelScope.launch {
            aiService.generateCreatorIdeas(clean, format, state.language, state.aiProvider, activeConfig)
                .onSuccess { ideas ->
                    ideas.forEach { idea ->
                        repository.addCreatorIdea(currentUserId, idea.title, idea.format, idea.plannedDay, idea.notes)
                    }
                    aiSessionFlow.update { it.copy(isAssistingCreator = false) }
                    repository.logActivity(currentUserId, "Generated AI video ideas", "$format · ${ideas.size} ideas", "Studio", nowShort())
                    navState.update { it.copy(statusMessage = "Added ${ideas.size} AI video ideas") }
                }
                .onFailure { err ->
                    aiSessionFlow.update { it.copy(isAssistingCreator = false) }
                    navState.update { it.copy(statusMessage = err.localizedMessage ?: "Failed to generate ideas.") }
                }
        }
    }

    override fun generateAiFullScript(topic: String, format: String, onScriptReady: (CreatorScript) -> Unit) {
        val state = uiState.value
        val clean = topic.trim()
        if (clean.isBlank() || state.isAssistingCreator) return
        val activeConfig = state.providerConfigs[state.aiProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        aiSessionFlow.update { it.copy(isAssistingCreator = true) }
        viewModelScope.launch {
            aiService.generateFullScript(clean, format, state.language, state.aiProvider, activeConfig)
                .onSuccess { script ->
                    aiSessionFlow.update { it.copy(isAssistingCreator = false) }
                    onScriptReady(script.copy(id = ""))
                }
                .onFailure { err ->
                    aiSessionFlow.update { it.copy(isAssistingCreator = false) }
                    navState.update { it.copy(statusMessage = err.localizedMessage ?: "Script generation failed.") }
                }
        }
    }

    override fun setYouTubeConnecting(connecting: Boolean) {
        youTubeSessionFlow.update { it.copy(isConnecting = connecting, error = if (connecting) null else it.error) }
    }

    override fun setYouTubeError(message: String?) {
        youTubeSessionFlow.update { it.copy(isConnecting = false, error = message) }
    }

    override fun onYouTubeAuthorized(accessToken: String) {
        connectYouTubeWithTokenInternal(accessToken, "Google OAuth")
    }

    override fun connectYouTubeWithAccessToken(accessToken: String) {
        val clean = accessToken.trim()
        if (clean.isBlank()) {
            setYouTubeError("Paste your YouTube OAuth access token (ya29...) first.")
            return
        }
        connectYouTubeWithTokenInternal(clean, "Direct OAuth Token")
    }

    private fun connectYouTubeWithTokenInternal(accessToken: String, mode: String) {
        youTubeSessionFlow.update { it.copy(isConnecting = true, error = null) }
        viewModelScope.launch {
            val res = youTubeApi.fetchMyChannel(accessToken, connectionMode = mode)
            res.onSuccess { channel ->
                youTubeSessionFlow.update {
                    it.copy(
                        accessToken = accessToken,
                        channel = channel,
                        isConnecting = false,
                        error = null
                    )
                }
                repository.logActivity(currentUserId, "Linked YouTube channel", "${channel.title} ($mode)", "Studio", nowShort())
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

    override fun connectYouTubeWithApiKey(apiKey: String, channelQuery: String) {
        youTubeSessionFlow.update {
            it.copy(
                isConnecting = true,
                error = null,
                savedApiKey = apiKey.trim(),
                savedChannelQuery = channelQuery.trim()
            )
        }
        localStore.saveYouTubeQuickConfig(apiKey, channelQuery)
        viewModelScope.launch {
            youTubeApi.fetchChannelByApiKey(apiKey, channelQuery)
                .onSuccess { channel ->
                    localStore.saveVerifiedYouTubeChannel(channel)
                    youTubeSessionFlow.update {
                        it.copy(
                            accessToken = null,
                            channel = channel,
                            isConnecting = false,
                            error = null
                        )
                    }
                    repository.logActivity(currentUserId, "Linked YouTube channel", "${channel.title} (API Key)", "Studio", nowShort())
                    navState.update { it.copy(statusMessage = "Verified ${channel.title}") }
                }
                .onFailure { err ->
                    youTubeSessionFlow.update {
                        it.copy(
                            accessToken = null,
                            channel = null,
                            isConnecting = false,
                            error = err.localizedMessage ?: "Unable to verify YouTube channel."
                        )
                    }
                }
        }
    }

    override fun disconnectYouTube(context: Context) {
        val currentSession = youTubeSessionFlow.value
        localStore.saveVerifiedYouTubeChannel(null)
        youTubeSessionFlow.update {
            it.copy(accessToken = null, channel = null, isConnecting = false, error = null)
        }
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
        if (token.isNullOrBlank() || channel == null || !channel.canUpload) {
            youTubeSessionFlow.update {
                it.copy(error = "Video uploads require an OAuth Access Token (Google OAuth or Direct OAuth Token).")
            }
            return
        }
        if (session.uploadProgress is UploadProgressState.Uploading) return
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
                repository.updateUploadStatus(currentUserId, recordId, "UPLOADED", youtubeVideoId = youtubeVideoId)
                repository.logActivity(currentUserId, "Uploaded video to YouTube", "$cleanTitle ($youtubeVideoId)", "Studio", nowShort())
                youTubeSessionFlow.update {
                    it.copy(uploadProgress = UploadProgressState.Succeeded(recordId, cleanTitle, youtubeVideoId))
                }
                navState.update { it.copy(statusMessage = "Uploaded to YouTube ($privacyStatus)") }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "YouTube upload failed."
                repository.updateUploadStatus(currentUserId, recordId, "FAILED", errorMessage = msg)
                youTubeSessionFlow.update {
                    it.copy(uploadProgress = UploadProgressState.Failed(recordId, cleanTitle, msg))
                }
            }
        }
    }

    override fun deleteUploadRecord(id: String) {
        launchMutation { repository.deleteUploadRecord(currentUserId, id) }
    }

    // --- Productivity ---

    override fun addTask(title: String, category: String, priority: TaskPriority) {
        if (title.isBlank()) return
        launchMutation("Added task", title.trim(), "Tools") {
            repository.addTask(currentUserId, title, category, priority)
        }
    }

    override fun toggleTask(id: String) {
        val task = uiState.value.tasks.firstOrNull { it.id == id } ?: return
        launchMutation { repository.toggleTask(currentUserId, id, !task.isDone) }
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

    override fun assistDevLabCode(instruction: String) {
        val state = uiState.value
        val clean = instruction.trim()
        if (clean.isBlank() || state.isAssistingDevCode) return
        val activeConfig = state.providerConfigs[state.aiProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        aiSessionFlow.update { it.copy(isAssistingDevCode = true) }
        viewModelScope.launch {
            aiService.assistDevCode(clean, state.devCodeHtml, state.aiProvider, activeConfig)
                .onSuccess { updatedHtml ->
                    aiSessionFlow.update { it.copy(isAssistingDevCode = false) }
                    launchMutation("AI updated Dev Lab code", clean.take(40), "Tools", "AI updated code in Dev Lab") {
                        repository.updateWorkspaceFields(currentUserId, mapOf("devCodeHtml" to updatedHtml.take(20000)))
                    }
                }
                .onFailure { err ->
                    aiSessionFlow.update { it.copy(isAssistingDevCode = false) }
                    navState.update { it.copy(statusMessage = err.localizedMessage ?: "Code assist failed.") }
                }
        }
    }

    override fun setDevRunJsEnabled(enabled: Boolean) {
        navState.update { it.copy(devRunJsEnabled = enabled) }
    }

    override fun sendCodeToDevLab(htmlCode: String) {
        navState.update { it.copy(currentTab = NexoraTab.TOOLS, activeToolsSubTab = 1, statusMessage = "Loaded into Dev Lab") }
        launchMutation("Loaded code into Dev Lab", "", "Tools") {
            repository.updateWorkspaceFields(currentUserId, mapOf("devCodeHtml" to htmlCode.take(20000)))
        }
    }

    override fun selectAspectRatio(ratio: String) {
        launchMutation {
            repository.updateWorkspaceFields(currentUserId, mapOf("selectedAspectRatio" to ratio))
        }
    }

    override fun addCreativeAsset(uriString: String, label: String) {
        val currentRatio = uiState.value.selectedAspectRatio
        val updated = listOf(CreativeAssetRef(newId(), uriString, label, currentRatio)) + galleryFlow.value
        galleryFlow.value = updated
        localStore.saveState(uiState.value.copy(creativeGallery = updated))
    }

    override fun generateCreativeAiImage(prompt: String) {
        val state = uiState.value
        val clean = prompt.trim()
        if (clean.isBlank() || state.isGeneratingImage) return
        val activeConfig = state.providerConfigs[state.aiProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        aiSessionFlow.update { it.copy(isGeneratingImage = true, imageGenError = null) }
        viewModelScope.launch {
            aiService.generateCreativeImage(clean, state.selectedAspectRatio, state.aiProvider, activeConfig)
                .onSuccess { fileUri ->
                    val updated = listOf(
                        CreativeAssetRef(newId(), fileUri, "AI: ${clean.take(45)}", state.selectedAspectRatio)
                    ) + galleryFlow.value
                    galleryFlow.value = updated
                    localStore.saveState(uiState.value.copy(creativeGallery = updated))
                    aiSessionFlow.update { it.copy(isGeneratingImage = false, imageGenError = null) }
                    repository.logActivity(currentUserId, "Generated AI visual", clean.take(40), "Tools", nowShort())
                    navState.update { it.copy(statusMessage = "Image generated & saved to gallery") }
                }
                .onFailure { err ->
                    aiSessionFlow.update {
                        it.copy(
                            isGeneratingImage = false,
                            imageGenError = err.localizedMessage ?: "Image generation failed."
                        )
                    }
                }
        }
    }

    override fun clearImageGenError() {
        aiSessionFlow.update { it.copy(imageGenError = null) }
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

    private fun newId(): String = UUID.randomUUID().toString().take(8)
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
        val gallery: List<CreativeAssetRef>,
        val youTubeSession: YouTubeSessionState,
        val aiSession: AiSessionState
    )

    private companion object {
        const val TAG = "NexoraCloudVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
