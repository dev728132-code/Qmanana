package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.NexoraAiService
import com.example.data.ActivityEntry
import com.example.data.AiProviderConfig
import com.example.data.AiProviderOption
import com.example.data.AppLanguage
import com.example.data.ChatConversation
import com.example.data.ChatMessage
import com.example.data.CreativeAssetRef
import com.example.data.CreatorIdea
import com.example.data.CreatorScript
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
import com.example.data.TaskPriority
import com.example.data.TimetableSlot
import com.example.data.UploadProgressState
import com.example.data.WorkspaceAutomationReport
import com.example.data.YouTubeUploadRecord
import com.example.youtube.YouTubeApiService
import com.example.youtube.YouTubeOAuthHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class NexoraLocalViewModel(
    appContext: Context,
    private val localStore: NexoraLocalStore,
    private val aiService: NexoraAiService = NexoraAiService(appContext.applicationContext),
    private val youTubeApi: YouTubeApiService = YouTubeApiService()
) : ViewModel(), NexoraWorkspaceContract {

    override val aiGateway = LiveAiProviderGateway(appContext.applicationContext)

    override val searchableTools: List<SearchableTool> = listOf(
        SearchableTool("st_ai", "AI Assistant", "Live multi-provider chat, files & automation", NexoraTab.AI),
        SearchableTool("st_study_ch", "Study Master · Chapters", "CBSE Class 6–12 outlines & AI Tutor", NexoraTab.STUDY, 0),
        SearchableTool("st_study_qz", "Study Master · Quiz", "Practice & AI-generated CBSE MCQs", NexoraTab.STUDY, 1),
        SearchableTool("st_study_fc", "Study Master · Flashcards", "Interactive & AI concept recall deck", NexoraTab.STUDY, 2),
        SearchableTool("st_study_tt", "Study Master · Timetable", "Weekly study schedule", NexoraTab.STUDY, 3),
        SearchableTool("st_studio_ws", "Creator Studio · Ideas", "Video pipeline, AI ideas & Shorts planner", NexoraTab.STUDIO, 0),
        SearchableTool("st_studio_sc", "Script Workspace", "AI script writer, hooks & thumbnail concepts", NexoraTab.STUDIO, 1),
        SearchableTool("st_studio_cal", "Content Calendar", "Weekly upload schedule & production status", NexoraTab.STUDIO, 2),
        SearchableTool("st_studio_yt", "YouTube Studio & Uploads", "OAuth, API Key & token channel link + uploads", NexoraTab.STUDIO, 3),
        SearchableTool("st_tools_prod", "Productivity & Tasks", "Tasks, habits, goals & notes", NexoraTab.TOOLS, 0),
        SearchableTool("st_tools_dev", "Developer Lab", "AI HTML/CSS/JS builder & live sandbox", NexoraTab.TOOLS, 1),
        SearchableTool("st_tools_cre", "Creative Lab", "AI image generator, gallery & aspect ratios", NexoraTab.TOOLS, 2),
        SearchableTool("st_profile", "Profile & Workspace", "Account summary & export", NexoraTab.PROFILE)
    )

    private var youtubeAccessToken: String? = null
    private var activeStreamJob: kotlinx.coroutines.Job? = null
    private val _uiState = MutableStateFlow(
        localStore.loadState().copy(
            showSplash = false,
            profile = localStore.loadState().profile.copy(
                email = OFFLINE_EMAIL_LABEL
            )
        )
    )
    override val uiState: StateFlow<NexoraUiState> = _uiState.asStateFlow()

    private fun updateAndPersist(
        logTitle: String? = null,
        logDetail: String = "",
        logSection: String = "",
        transform: (NexoraUiState) -> NexoraUiState
    ) {
        _uiState.update { prev ->
            var next = transform(prev)
            if (logTitle != null) {
                val entry = ActivityEntry(newId(), logTitle, logDetail, logSection, nowShort())
                next = next.copy(activityLog = (listOf(entry) + next.activityLog).take(25))
            }
            localStore.saveState(next)
            next
        }
    }

    override fun selectTab(tab: NexoraTab, subTab: Int?) {
        _uiState.update { state ->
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

    override fun setStudySubTab(index: Int) = _uiState.update { it.copy(activeStudySubTab = index) }
    override fun setStudioSubTab(index: Int) = _uiState.update { it.copy(activeStudioSubTab = index) }
    override fun setToolsSubTab(index: Int) = _uiState.update { it.copy(activeToolsSubTab = index) }
    override fun openSettings() = _uiState.update { it.copy(inSettings = true, inModelManager = false) }
    override fun closeSettings() = _uiState.update { it.copy(inSettings = false) }
    override fun openModelManager() = _uiState.update { it.copy(inModelManager = true, inSettings = false) }
    override fun closeModelManager() = _uiState.update { it.copy(inModelManager = false) }
    override fun applyAndTestModel(option: AiProviderOption, baseUrl: String, modelId: String) {
        val existingKey = _uiState.value.providerConfigs[option]?.apiKey.orEmpty()
        val resolvedUrl = baseUrl.trim().ifBlank {
            _uiState.value.providerConfigs[option]?.baseUrl.orEmpty().ifBlank { option.defaultBaseUrl }
        }
        val resolvedModel = modelId.trim().ifBlank { option.defaultModel }
        if (option.requiresCredentials && existingKey.isBlank()) {
            saveProviderConfig(option, existingKey, resolvedUrl, resolvedModel, activate = true)
            _uiState.update {
                it.copy(
                    statusMessage = "Saved $resolvedModel. Add an API key in Settings → AI Provider to verify."
                )
            }
            return
        }
        testProviderConnection(option, existingKey, resolvedUrl, resolvedModel)
    }
    override fun updateSearchQuery(query: String) = _uiState.update { it.copy(searchQuery = query) }
    override fun clearStatusMessage() = _uiState.update { it.copy(statusMessage = null) }

    override fun setDarkTheme(dark: Boolean) = updateAndPersist("Switched theme", if (dark) "Dark mode" else "Light mode", "Settings") {
        it.copy(isDarkTheme = dark)
    }

    override fun setReducedMotion(enabled: Boolean) = updateAndPersist(
        "Updated orb motion",
        if (enabled) "Reduced motion enabled" else "Full orb motion enabled",
        "Settings"
    ) {
        it.copy(reducedMotionEnabled = enabled)
    }

    override fun setLanguage(language: AppLanguage) = updateAndPersist("Updated language", language.displayName, "Settings") {
        it.copy(language = language)
    }

    override fun setNotifications(enabled: Boolean) = updateAndPersist {
        it.copy(notificationsEnabled = enabled)
    }

    override fun setAiProvider(option: AiProviderOption, modelLabel: String, endpoint: String) {
        val existingCfg = _uiState.value.providerConfigs[option] ?: AiProviderConfig()
        val chosenModel = modelLabel.ifBlank { existingCfg.modelName.ifBlank { option.defaultModel } }.take(100)
        val chosenUrl = endpoint.ifBlank { existingCfg.baseUrl.ifBlank { option.defaultBaseUrl } }.trim().take(300)
        updateAndPersist("Selected AI provider", "${option.label} ($chosenModel)", "Settings") {
            it.copy(
                aiProvider = option,
                selectedModelLabel = chosenModel,
                localEndpointUrl = chosenUrl,
                statusMessage = "Active AI: ${option.label}"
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
        val cleanKey = apiKey.trim()
        val existing = _uiState.value.providerConfigs[option] ?: AiProviderConfig()
        val updatedCfg = existing.copy(
            apiKey = cleanKey,
            baseUrl = cleanUrl,
            modelName = cleanModel
        )
        val allConfigs = localStore.saveProviderConfig(option, updatedCfg)
        updateAndPersist("Saved AI credentials", "${option.label} · $cleanModel", "Settings") { state ->
            state.copy(
                providerConfigs = allConfigs,
                aiProvider = if (activate) option else state.aiProvider,
                selectedModelLabel = if (activate) cleanModel else state.selectedModelLabel,
                localEndpointUrl = if (activate) cleanUrl else state.localEndpointUrl,
                statusMessage = if (activate) "${option.label} saved & activated" else "${option.label} settings saved"
            )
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
        val testCfg = AiProviderConfig(
            apiKey = apiKey.trim(),
            baseUrl = cleanUrl,
            modelName = cleanModel
        )
        val savedMap = localStore.saveProviderConfig(option, testCfg)
        _uiState.update {
            it.copy(
                providerConfigs = savedMap,
                aiProvider = option,
                selectedModelLabel = cleanModel,
                localEndpointUrl = cleanUrl,
                isTestingConnection = true,
                connectionTestFeedback = null
            )
        }
        viewModelScope.launch {
            val res = aiService.testConnection(option, testCfg)
            res.onSuccess { msg ->
                val verifiedMap = localStore.saveProviderConfig(
                    option,
                    testCfg.copy(lastTestedOk = true, lastTestMessage = msg)
                )
                updateAndPersist("Verified AI connection", msg.take(60), "Settings") {
                    it.copy(
                        providerConfigs = verifiedMap,
                        isTestingConnection = false,
                        connectionTestFeedback = msg,
                        statusMessage = msg
                    )
                }
            }.onFailure { err ->
                val errMsg = err.localizedMessage ?: "Connection failed."
                val failedMap = localStore.saveProviderConfig(
                    option,
                    testCfg.copy(lastTestedOk = false, lastTestMessage = errMsg)
                )
                _uiState.update {
                    it.copy(
                        providerConfigs = failedMap,
                        isTestingConnection = false,
                        connectionTestFeedback = errMsg,
                        statusMessage = errMsg
                    )
                }
            }
        }
    }

    override fun clearConnectionTestFeedback() {
        _uiState.update { it.copy(connectionTestFeedback = null) }
    }

    override fun updateProfile(name: String, role: String) {
        val cleanName = name.trim().ifBlank { "Explorer" }.take(60)
        val cleanRole = role.trim().ifBlank { "Student · Creator · Builder" }.take(100)
        updateAndPersist("Updated profile", cleanName, "Profile") {
            it.copy(
                profile = it.profile.copy(displayName = cleanName, roleLabel = cleanRole),
                statusMessage = "Profile saved locally"
            )
        }
    }

    // --- AI Assistant Conversations + Attachments + Live Streaming ---

    override fun createNewConversation() {
        updateAndPersist("Started conversation", _uiState.value.aiProvider.label, "AI") { state ->
            val convo = ChatConversation(
                id = newId(),
                title = "New Conversation",
                modelLabel = state.selectedModelLabel,
                languageCode = state.language.shortCode,
                updatedAt = nowShort(),
                messages = emptyList()
            )
            state.copy(
                conversations = listOf(convo) + state.conversations,
                activeConversationId = convo.id
            )
        }
    }

    override fun selectConversation(id: String) = _uiState.update { it.copy(activeConversationId = id) }

    override fun renameConversation(id: String, newTitle: String) {
        if (newTitle.isBlank()) return
        updateAndPersist { state ->
            state.copy(
                conversations = state.conversations.map {
                    if (it.id == id) it.copy(title = newTitle.trim().take(120), updatedAt = nowShort()) else it
                }
            )
        }
    }

    override fun deleteConversation(id: String) = updateAndPersist("Deleted conversation", "", "AI") { state ->
        val nextList = state.conversations.filterNot { it.id == id }
        val nextActive = if (state.activeConversationId == id) nextList.firstOrNull()?.id else state.activeConversationId
        state.copy(conversations = nextList, activeConversationId = nextActive)
    }

    override fun attachPickedUri(uri: Uri, isImage: Boolean) {
        viewModelScope.launch {
            val att = aiService.inspectAttachment(uri, forceImage = isImage)
            _uiState.update { state ->
                state.copy(pendingAttachments = (state.pendingAttachments + att).take(5))
            }
        }
    }

    override fun removePendingAttachment(id: String) {
        _uiState.update { state ->
            state.copy(pendingAttachments = state.pendingAttachments.filterNot { it.id == id })
        }
    }

    override fun clearPendingAttachments() {
        _uiState.update { it.copy(pendingAttachments = emptyList()) }
    }

    override fun sendPromptDraft(rawText: String) {
        val current = _uiState.value
        if (current.isAiStreaming) return
        val prompt = rawText.trim()
        val attachments = current.pendingAttachments
        if (prompt.isEmpty() && attachments.isEmpty()) return

        val effectivePrompt = if (prompt.isNotBlank()) prompt else "Analyze the attached file(s)."
        val attachmentSummary = if (attachments.isNotEmpty()) {
            attachments.joinToString(", ") { it.displayName }
        } else ""

        val now = nowShort()
        val userMsg = ChatMessage(
            id = newId(),
            role = "user",
            text = effectivePrompt,
            timestamp = now,
            attachmentSummary = attachmentSummary
        )

        var targetConvoId = current.activeConversationId
        val historyBeforeTurn = current.conversations
            .firstOrNull { it.id == targetConvoId }
            ?.messages
            .orEmpty()

        updateAndPersist { state ->
            val existing = state.conversations.firstOrNull { it.id == state.activeConversationId }
            val updatedConvos = if (existing == null) {
                val created = ChatConversation(
                    id = newId(),
                    title = effectivePrompt.take(30).ifBlank { "New Conversation" },
                    modelLabel = state.selectedModelLabel,
                    languageCode = state.language.shortCode,
                    updatedAt = now,
                    messages = listOf(userMsg)
                )
                targetConvoId = created.id
                listOf(created) + state.conversations
            } else {
                targetConvoId = existing.id
                state.conversations.map { c ->
                    if (c.id == existing.id) {
                        c.copy(
                            title = if (c.title == "New Conversation") effectivePrompt.take(30) else c.title,
                            updatedAt = now,
                            messages = c.messages + userMsg
                        )
                    } else c
                }
            }
            state.copy(
                conversations = updatedConvos,
                activeConversationId = targetConvoId,
                pendingAttachments = emptyList(),
                isAiStreaming = true,
                streamingDraftText = ""
            )
        }

        val activeProvider = current.aiProvider
        val activeConfig = current.providerConfigs[activeProvider] ?: AiProviderConfig(
            baseUrl = current.localEndpointUrl,
            modelName = current.selectedModelLabel
        )
        val convoIdFinal = targetConvoId ?: return

        activeStreamJob?.cancel()
        activeStreamJob = viewModelScope.launch {
            val acc = StringBuilder()
            try {
                aiService.streamChat(
                    option = activeProvider,
                    config = activeConfig,
                    language = current.language,
                    prompt = effectivePrompt,
                    history = historyBeforeTurn,
                    attachments = attachments
                ).collect { delta ->
                    acc.append(delta)
                    _uiState.update { it.copy(streamingDraftText = acc.toString()) }
                }
                val finalReply = acc.toString().trim().ifBlank { "No response text returned by provider." }
                val replyMsg = ChatMessage(newId(), "assistant", finalReply, nowShort())
                updateAndPersist("AI chat reply", effectivePrompt.take(40), "AI") { s ->
                    s.copy(
                        isAiStreaming = false,
                        streamingDraftText = "",
                        conversations = s.conversations.map { c ->
                            if (c.id == convoIdFinal) {
                                c.copy(messages = c.messages + replyMsg, updatedAt = nowShort())
                            } else c
                        }
                    )
                }
            } catch (e: CancellationException) {
                val partial = acc.toString().trim()
                val stoppedMsg = if (partial.isNotEmpty()) {
                    ChatMessage(newId(), "assistant", "$partial\n\n_(Generation stopped)_", nowShort())
                } else {
                    ChatMessage(newId(), "system_notice", "Generation stopped.", nowShort())
                }
                updateAndPersist { s ->
                    s.copy(
                        isAiStreaming = false,
                        streamingDraftText = "",
                        conversations = s.conversations.map { c ->
                            if (c.id == convoIdFinal) {
                                c.copy(messages = c.messages + stoppedMsg, updatedAt = nowShort())
                            } else c
                        }
                    )
                }
                throw e
            } catch (e: Exception) {
                val errText = e.localizedMessage ?: "Unable to reach AI provider."
                val errMsg = ChatMessage(newId(), "system_notice", errText, nowShort())
                updateAndPersist { s ->
                    s.copy(
                        isAiStreaming = false,
                        streamingDraftText = "",
                        conversations = s.conversations.map { c ->
                            if (c.id == convoIdFinal) {
                                c.copy(messages = c.messages + errMsg, updatedAt = nowShort())
                            } else c
                        },
                        statusMessage = errText
                    )
                }
            } finally {
                activeStreamJob = null
            }
        }
    }

    override fun stopAiGeneration() {
        val job = activeStreamJob
        if (job != null && job.isActive) {
            job.cancel()
        } else {
            _uiState.update { it.copy(isAiStreaming = false, streamingDraftText = "") }
        }
    }

    override fun regenerateLastResponse() {
        val state = _uiState.value
        if (state.isAiStreaming) return
        val convo = state.conversations.firstOrNull { it.id == state.activeConversationId } ?: return
        val lastUserIdx = convo.messages.indexOfLast { it.role == "user" }
        if (lastUserIdx < 0) return
        val lastUserMsg = convo.messages[lastUserIdx]
        val historyBefore = convo.messages.take(lastUserIdx)

        updateAndPersist { s ->
            s.copy(
                conversations = s.conversations.map { c ->
                    if (c.id == convo.id) c.copy(messages = historyBefore + lastUserMsg) else c
                },
                isAiStreaming = true,
                streamingDraftText = ""
            )
        }

        val activeProvider = state.aiProvider
        val activeConfig = state.providerConfigs[activeProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        viewModelScope.launch {
            val acc = StringBuilder()
            try {
                aiService.streamChat(
                    option = activeProvider,
                    config = activeConfig,
                    language = state.language,
                    prompt = lastUserMsg.text,
                    history = historyBefore,
                    attachments = emptyList()
                ).collect { delta ->
                    acc.append(delta)
                    _uiState.update { it.copy(streamingDraftText = acc.toString()) }
                }
                val finalReply = acc.toString().trim().ifBlank { "No response text returned." }
                val replyMsg = ChatMessage(newId(), "assistant", finalReply, nowShort())
                updateAndPersist { s ->
                    s.copy(
                        isAiStreaming = false,
                        streamingDraftText = "",
                        conversations = s.conversations.map { c ->
                            if (c.id == convo.id) c.copy(messages = c.messages + replyMsg, updatedAt = nowShort()) else c
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errText = e.localizedMessage ?: "Regeneration failed."
                val errMsg = ChatMessage(newId(), "system_notice", errText, nowShort())
                updateAndPersist { s ->
                    s.copy(
                        isAiStreaming = false,
                        streamingDraftText = "",
                        conversations = s.conversations.map { c ->
                            if (c.id == convo.id) c.copy(messages = c.messages + errMsg, updatedAt = nowShort()) else c
                        },
                        statusMessage = errText
                    )
                }
            }
        }
    }

    override fun runWorkspaceAutomation(goal: String) {
        val cleanGoal = goal.trim()
        val state = _uiState.value
        if (cleanGoal.isBlank() || state.isAutomating) return
        val attachments = state.pendingAttachments
        val activeProvider = state.aiProvider
        val activeConfig = state.providerConfigs[activeProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        _uiState.update { it.copy(isAutomating = true) }
        viewModelScope.launch {
            val res = aiService.runWorkspaceAutomation(
                goal = cleanGoal,
                attachments = attachments,
                option = activeProvider,
                config = activeConfig,
                language = state.language,
                classLevel = state.selectedClassLevel,
                subject = state.selectedSubject
            )
            res.onSuccess { plan ->
                val newTasks = plan.tasks.map { NexoraTask(newId(), it.title, it.category, it.priority, false, "Today") }
                val newHabits = plan.habits.map { NexoraHabit(newId(), it.title, it.schedule, false, 0) }
                val newNotes = plan.notes.map { NexoraNote(newId(), it.title, it.content, nowShort()) }
                val newSlots = plan.timetableSlots.map { TimetableSlot(newId(), it.day, it.time, it.subject, it.focus) }
                val newIdeas = plan.creatorIdeas.map { CreatorIdea(newId(), it.title, it.format, it.plannedDay, "Idea", it.notes) }
                val newScripts = plan.creatorScripts

                val report = WorkspaceAutomationReport(
                    goal = cleanGoal,
                    summary = plan.summary,
                    createdTasks = newTasks.size,
                    createdHabits = newHabits.size,
                    createdNotes = newNotes.size,
                    createdSlots = newSlots.size,
                    createdIdeas = newIdeas.size,
                    createdScripts = newScripts.size
                )
                updateAndPersist("Ran AI automation", cleanGoal.take(40), "AI") { s ->
                    s.copy(
                        isAutomating = false,
                        pendingAttachments = emptyList(),
                        lastAutomationReport = report,
                        tasks = newTasks + s.tasks,
                        habits = s.habits + newHabits,
                        notes = newNotes + s.notes,
                        timetableSlots = s.timetableSlots + newSlots,
                        creatorIdeas = newIdeas + s.creatorIdeas,
                        creatorScripts = newScripts + s.creatorScripts,
                        statusMessage = "Automation applied to workspace"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isAutomating = false,
                        statusMessage = err.localizedMessage ?: "Automation failed."
                    )
                }
            }
        }
    }

    override fun clearAutomationReport() {
        _uiState.update { it.copy(lastAutomationReport = null) }
    }

    // --- Study Master & AI Tutor ---

    override fun selectClassLevel(classLevel: Int) = updateAndPersist { state ->
        val subjects = StudyCurriculum.subjectsForClass(classLevel)
        val nextSubject = if (state.selectedSubject in subjects) state.selectedSubject else subjects.first()
        state.copy(selectedClassLevel = classLevel.coerceIn(6, 12), selectedSubject = nextSubject)
    }

    override fun selectSubject(subject: String) = updateAndPersist { it.copy(selectedSubject = subject) }

    override fun toggleChapterCompleted(chapterId: String, chapterTitle: String) =
        updateAndPersist("Updated study progress", chapterTitle, "Study") { state ->
            val next = state.completedChapterIds.toMutableSet()
            if (!next.add(chapterId)) next.remove(chapterId)
            state.copy(completedChapterIds = next)
        }

    override fun addTimetableSlot(day: String, time: String, subject: String, focus: String) {
        if (subject.isBlank() || time.isBlank()) return
        updateAndPersist("Added study slot", "$day · $subject", "Study") { state ->
            state.copy(timetableSlots = state.timetableSlots + TimetableSlot(newId(), day, time, subject, focus))
        }
    }

    override fun deleteTimetableSlot(id: String) = updateAndPersist { state ->
        state.copy(timetableSlots = state.timetableSlots.filterNot { it.id == id })
    }

    override fun explainStudyTopic(topic: String) {
        val state = _uiState.value
        val clean = topic.trim()
        if (clean.isBlank() || state.isGeneratingStudyContent) return
        val activeConfig = state.providerConfigs[state.aiProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        _uiState.update { it.copy(isGeneratingStudyContent = true, aiStudyExplanation = null) }
        viewModelScope.launch {
            aiService.explainStudyConcept(clean, state.selectedClassLevel, state.selectedSubject, state.language, state.aiProvider, activeConfig)
                .onSuccess { explanation ->
                    updateAndPersist("Study AI explanation", clean.take(40), "Study") {
                        it.copy(isGeneratingStudyContent = false, aiStudyExplanation = explanation)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isGeneratingStudyContent = false, statusMessage = err.localizedMessage ?: "Failed to explain topic.")
                    }
                }
        }
    }

    override fun generateAiStudyQuiz(topic: String) {
        val state = _uiState.value
        if (state.isGeneratingStudyContent) return
        val activeConfig = state.providerConfigs[state.aiProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        _uiState.update { it.copy(isGeneratingStudyContent = true) }
        viewModelScope.launch {
            aiService.generateStudyQuiz(topic.trim(), state.selectedClassLevel, state.selectedSubject, state.language, state.aiProvider, activeConfig)
                .onSuccess { quiz ->
                    updateAndPersist("Generated AI quiz", "${state.selectedSubject} (${quiz.size} Qs)", "Study") {
                        it.copy(isGeneratingStudyContent = false, aiStudyQuiz = quiz, statusMessage = "Generated ${quiz.size} AI practice questions")
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isGeneratingStudyContent = false, statusMessage = err.localizedMessage ?: "Quiz generation failed.")
                    }
                }
        }
    }

    override fun generateAiStudyFlashcards(topic: String) {
        val state = _uiState.value
        if (state.isGeneratingStudyContent) return
        val activeConfig = state.providerConfigs[state.aiProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        _uiState.update { it.copy(isGeneratingStudyContent = true) }
        viewModelScope.launch {
            aiService.generateStudyFlashcards(topic.trim(), state.selectedClassLevel, state.selectedSubject, state.language, state.aiProvider, activeConfig)
                .onSuccess { cards ->
                    updateAndPersist("Generated AI flashcards", "${state.selectedSubject} (${cards.size} cards)", "Study") {
                        it.copy(isGeneratingStudyContent = false, aiStudyFlashcards = cards, statusMessage = "Generated ${cards.size} AI flashcards")
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isGeneratingStudyContent = false, statusMessage = err.localizedMessage ?: "Flashcard generation failed.")
                    }
                }
        }
    }

    override fun clearStudyAiOutputs() {
        _uiState.update { it.copy(aiStudyExplanation = null, aiStudyQuiz = emptyList(), aiStudyFlashcards = emptyList()) }
    }

    // --- Creator Studio & YouTube ---

    override fun addCreatorIdea(title: String, format: String, plannedDay: String, notes: String) {
        if (title.isBlank()) return
        updateAndPersist("Added video idea", title.trim(), "Studio") { state ->
            val idea = CreatorIdea(newId(), title.trim(), format, plannedDay.ifBlank { "This week" }, "Idea", notes.trim())
            state.copy(creatorIdeas = listOf(idea) + state.creatorIdeas)
        }
    }

    override fun updateCreatorIdea(id: String, title: String, format: String, plannedDay: String, status: String, notes: String) {
        if (title.isBlank()) return
        updateAndPersist("Updated video project", title.trim(), "Studio") { state ->
            state.copy(
                creatorIdeas = state.creatorIdeas.map {
                    if (it.id == id) it.copy(
                        title = title.trim(),
                        format = format,
                        plannedDay = plannedDay.ifBlank { "This week" },
                        status = status,
                        notes = notes.trim()
                    ) else it
                },
                statusMessage = "Project updated"
            )
        }
    }

    override fun cycleIdeaStatus(id: String) = updateAndPersist { state ->
        state.copy(
            creatorIdeas = state.creatorIdeas.map {
                if (it.id == id) {
                    val next = when (it.status) {
                        "Idea" -> "Scripting"
                        "Scripting" -> "Filming"
                        "Filming" -> "Ready"
                        else -> "Idea"
                    }
                    it.copy(status = next)
                } else it
            }
        )
    }

    override fun deleteCreatorIdea(id: String) = updateAndPersist { state ->
        state.copy(creatorIdeas = state.creatorIdeas.filterNot { it.id == id })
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
        updateAndPersist(if (id == null) "Created script draft" else "Updated script draft", title.trim(), "Studio") { state ->
            val item = CreatorScript(
                id = id ?: newId(),
                title = title.trim(),
                format = format,
                hook = hook.trim(),
                body = body.trim(),
                description = description.trim(),
                hashtags = hashtags.trim(),
                updatedAt = nowShort(),
                thumbnailConcept = thumbnailConcept.trim()
            )
            val nextList = if (id == null) listOf(item) + state.creatorScripts
            else state.creatorScripts.map { if (it.id == id) item else it }
            state.copy(creatorScripts = nextList, statusMessage = "Script saved locally")
        }
    }

    override fun deleteCreatorScript(id: String) = updateAndPersist("Deleted script", "", "Studio") { state ->
        state.copy(creatorScripts = state.creatorScripts.filterNot { it.id == id })
    }

    override fun generateAiCreatorIdeas(niche: String, format: String) {
        val state = _uiState.value
        val clean = niche.trim()
        if (clean.isBlank() || state.isAssistingCreator) return
        val activeConfig = state.providerConfigs[state.aiProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        _uiState.update { it.copy(isAssistingCreator = true) }
        viewModelScope.launch {
            aiService.generateCreatorIdeas(clean, format, state.language, state.aiProvider, activeConfig)
                .onSuccess { ideas ->
                    updateAndPersist("Generated AI video ideas", "$format · ${ideas.size} ideas", "Studio") {
                        it.copy(
                            isAssistingCreator = false,
                            creatorIdeas = ideas + it.creatorIdeas,
                            statusMessage = "Added ${ideas.size} AI video ideas"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isAssistingCreator = false, statusMessage = err.localizedMessage ?: "Failed to generate ideas.")
                    }
                }
        }
    }

    override fun generateAiFullScript(topic: String, format: String, onScriptReady: (CreatorScript) -> Unit) {
        val state = _uiState.value
        val clean = topic.trim()
        if (clean.isBlank() || state.isAssistingCreator) return
        val activeConfig = state.providerConfigs[state.aiProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        _uiState.update { it.copy(isAssistingCreator = true) }
        viewModelScope.launch {
            aiService.generateFullScript(clean, format, state.language, state.aiProvider, activeConfig)
                .onSuccess { script ->
                    _uiState.update { it.copy(isAssistingCreator = false) }
                    onScriptReady(script.copy(id = "")) // open pre-filled editor so user can tweak/save
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isAssistingCreator = false, statusMessage = err.localizedMessage ?: "Script generation failed.")
                    }
                }
        }
    }

    override fun setYouTubeConnecting(connecting: Boolean) {
        _uiState.update { it.copy(isYouTubeConnecting = connecting, youtubeError = if (connecting) null else it.youtubeError) }
    }

    override fun setYouTubeError(message: String?) {
        _uiState.update { it.copy(isYouTubeConnecting = false, youtubeError = message) }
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
        _uiState.update { it.copy(isYouTubeConnecting = true, youtubeError = null) }
        viewModelScope.launch {
            youTubeApi.fetchMyChannel(accessToken, connectionMode = mode).onSuccess { channel ->
                youtubeAccessToken = accessToken
                updateAndPersist("Connected YouTube", "${channel.title} ($mode)", "Studio") {
                    it.copy(
                        youtubeChannel = channel,
                        isYouTubeConnected = true,
                        isYouTubeConnecting = false,
                        youtubeError = null,
                        statusMessage = "Connected ${channel.title}"
                    )
                }
            }.onFailure { err ->
                youtubeAccessToken = null
                _uiState.update {
                    it.copy(
                        youtubeChannel = null,
                        isYouTubeConnected = false,
                        isYouTubeConnecting = false,
                        youtubeError = err.localizedMessage ?: "Failed to load YouTube channel."
                    )
                }
            }
        }
    }

    override fun connectYouTubeWithApiKey(apiKey: String, channelQuery: String) {
        _uiState.update { it.copy(isYouTubeConnecting = true, youtubeError = null) }
        localStore.saveYouTubeQuickConfig(apiKey, channelQuery)
        viewModelScope.launch {
            youTubeApi.fetchChannelByApiKey(apiKey, channelQuery).onSuccess { channel ->
                youtubeAccessToken = null
                localStore.saveVerifiedYouTubeChannel(channel)
                updateAndPersist("Linked YouTube channel", "${channel.title} (API Key)", "Studio") {
                    it.copy(
                        youtubeChannel = channel,
                        isYouTubeConnected = true,
                        isYouTubeConnecting = false,
                        youtubeError = null,
                        youtubeApiKeySaved = apiKey.trim(),
                        youtubeChannelQuerySaved = channelQuery.trim(),
                        statusMessage = "Verified ${channel.title}"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isYouTubeConnected = false,
                        isYouTubeConnecting = false,
                        youtubeApiKeySaved = apiKey.trim(),
                        youtubeChannelQuerySaved = channelQuery.trim(),
                        youtubeError = err.localizedMessage ?: "Unable to verify channel with API key."
                    )
                }
            }
        }
    }

    override fun disconnectYouTube(context: Context) {
        val token = youtubeAccessToken
        youtubeAccessToken = null
        localStore.saveVerifiedYouTubeChannel(null)
        _uiState.update {
            it.copy(
                youtubeChannel = null,
                isYouTubeConnected = false,
                isYouTubeConnecting = false,
                youtubeError = null,
                statusMessage = "YouTube channel disconnected"
            )
        }
        viewModelScope.launch { YouTubeOAuthHelper.disconnectYouTubeAccess(token) }
    }

    override fun clearUploadProgress() = _uiState.update { it.copy(uploadProgress = UploadProgressState.Idle) }

    override fun approveAndUploadVideo(
        context: Context,
        videoUri: Uri,
        title: String,
        description: String,
        tags: String,
        privacyStatus: String,
        madeForKids: Boolean
    ) {
        val token = youtubeAccessToken
        val channel = _uiState.value.youtubeChannel
        if (token.isNullOrBlank() || channel == null || !channel.canUpload) {
            _uiState.update {
                it.copy(youtubeError = "Video uploads require an OAuth Access Token (Google OAuth or Direct OAuth Token).")
            }
            return
        }
        val cleanTitle = title.trim().take(100)
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            val videoMeta = youTubeApi.inspectPickedVideo(context, videoUri)
            val recordId = newId()
            val record = YouTubeUploadRecord(
                id = recordId,
                title = cleanTitle,
                description = description,
                tags = tags,
                privacyStatus = privacyStatus,
                madeForKids = madeForKids,
                channelId = channel.channelId,
                channelTitle = channel.title,
                videoDisplayName = videoMeta.displayName,
                videoSizeBytes = videoMeta.sizeBytes,
                status = "UPLOADING",
                youtubeVideoId = "",
                errorMessage = "",
                approvedAtLabel = nowShort()
            )
            _uiState.update {
                it.copy(
                    creatorUploads = listOf(record) + it.creatorUploads,
                    uploadProgress = UploadProgressState.Uploading(recordId, cleanTitle, 0f, 0L, videoMeta.sizeBytes)
                )
            }
            youTubeApi.uploadVideoResumable(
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
                    _uiState.update { s ->
                        s.copy(uploadProgress = UploadProgressState.Uploading(recordId, cleanTitle, pct, sent, total))
                    }
                }
            ).onSuccess { ytId ->
                _uiState.update { s ->
                    s.copy(
                        creatorUploads = s.creatorUploads.map {
                            if (it.id == recordId) it.copy(status = "UPLOADED", youtubeVideoId = ytId) else it
                        },
                        uploadProgress = UploadProgressState.Succeeded(recordId, cleanTitle, ytId),
                        statusMessage = "Uploaded to YouTube ($privacyStatus)"
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "YouTube upload failed."
                _uiState.update { s ->
                    s.copy(
                        creatorUploads = s.creatorUploads.map {
                            if (it.id == recordId) it.copy(status = "FAILED", errorMessage = msg) else it
                        },
                        uploadProgress = UploadProgressState.Failed(recordId, cleanTitle, msg)
                    )
                }
            }
        }
    }

    override fun deleteUploadRecord(id: String) = _uiState.update {
        it.copy(creatorUploads = it.creatorUploads.filterNot { rec -> rec.id == id })
    }

    // --- Productivity ---

    override fun addTask(title: String, category: String, priority: TaskPriority) {
        if (title.isBlank()) return
        updateAndPersist("Added task", title.trim(), "Tools") { state ->
            state.copy(tasks = listOf(NexoraTask(newId(), title.trim(), category.ifBlank { "General" }, priority)) + state.tasks)
        }
    }

    override fun toggleTask(id: String) = updateAndPersist { state ->
        state.copy(tasks = state.tasks.map { if (it.id == id) it.copy(isDone = !it.isDone) else it })
    }

    override fun deleteTask(id: String) = updateAndPersist { state ->
        state.copy(tasks = state.tasks.filterNot { it.id == id })
    }

    override fun addHabit(title: String, schedule: String) {
        if (title.isBlank()) return
        updateAndPersist("Added habit", title.trim(), "Tools") { state ->
            state.copy(habits = state.habits + NexoraHabit(newId(), title.trim(), schedule.ifBlank { "Daily" }))
        }
    }

    override fun toggleHabit(id: String) = updateAndPersist { state ->
        state.copy(habits = state.habits.map {
            if (it.id == id) {
                val nextDone = !it.completedToday
                it.copy(completedToday = nextDone, totalCheckIns = if (nextDone) it.totalCheckIns + 1 else (it.totalCheckIns - 1).coerceAtLeast(0))
            } else it
        })
    }

    override fun addGoal(title: String, area: String, target: String) {
        if (title.isBlank()) return
        updateAndPersist("Added goal", title.trim(), "Tools") { state ->
            state.copy(goals = state.goals + NexoraGoal(newId(), title.trim(), area.ifBlank { "Personal" }, 0, target.trim()))
        }
    }

    override fun updateGoalProgress(id: String, delta: Int) = updateAndPersist { state ->
        state.copy(goals = state.goals.map {
            if (it.id == id) it.copy(progressPercent = (it.progressPercent + delta).coerceIn(0, 100)) else it
        })
    }

    override fun deleteGoal(id: String) = updateAndPersist { state ->
        state.copy(goals = state.goals.filterNot { it.id == id })
    }

    override fun addNote(title: String, content: String) {
        if (title.isBlank() && content.isBlank()) return
        updateAndPersist("Saved note", title.trim().ifBlank { "Untitled Note" }, "Tools") { state ->
            val note = NexoraNote(newId(), title.trim().ifBlank { "Untitled Note" }, content.trim(), nowShort())
            state.copy(notes = listOf(note) + state.notes)
        }
    }

    override fun deleteNote(id: String) = updateAndPersist { state ->
        state.copy(notes = state.notes.filterNot { it.id == id })
    }

    // --- Developer Lab & Creative Lab ---

    override fun updateDevCode(code: String) = updateAndPersist { it.copy(devCodeHtml = code) }

    override fun formatDevCode() = updateAndPersist("Formatted HTML snippet", "", "Tools") { state ->
        val formatted = state.devCodeHtml.replace(Regex(">\\s+<"), ">\n<").lines().joinToString("\n") { it.trimEnd() }.trim()
        state.copy(devCodeHtml = formatted, statusMessage = "Code formatted")
    }

    override fun assistDevLabCode(instruction: String) {
        val state = _uiState.value
        val clean = instruction.trim()
        if (clean.isBlank() || state.isAssistingDevCode) return
        val activeConfig = state.providerConfigs[state.aiProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        _uiState.update { it.copy(isAssistingDevCode = true) }
        viewModelScope.launch {
            aiService.assistDevCode(clean, state.devCodeHtml, state.aiProvider, activeConfig)
                .onSuccess { updatedHtml ->
                    updateAndPersist("AI updated Dev Lab code", clean.take(40), "Tools") {
                        it.copy(
                            isAssistingDevCode = false,
                            devCodeHtml = updatedHtml,
                            statusMessage = "AI updated code in Dev Lab"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isAssistingDevCode = false, statusMessage = err.localizedMessage ?: "Code assist failed.")
                    }
                }
        }
    }

    override fun setDevRunJsEnabled(enabled: Boolean) {
        _uiState.update { it.copy(devRunJsEnabled = enabled) }
    }

    override fun sendCodeToDevLab(htmlCode: String) {
        updateAndPersist("Loaded code into Dev Lab", "", "Tools") {
            it.copy(
                devCodeHtml = htmlCode,
                currentTab = NexoraTab.TOOLS,
                activeToolsSubTab = 1,
                statusMessage = "Opened in Dev Lab"
            )
        }
    }

    override fun selectAspectRatio(ratio: String) = updateAndPersist { it.copy(selectedAspectRatio = ratio) }

    override fun addCreativeAsset(uriString: String, label: String) = updateAndPersist { state ->
        state.copy(creativeGallery = listOf(CreativeAssetRef(newId(), uriString, label, state.selectedAspectRatio)) + state.creativeGallery)
    }

    override fun generateCreativeAiImage(prompt: String) {
        val state = _uiState.value
        val clean = prompt.trim()
        if (clean.isBlank() || state.isGeneratingImage) return
        val activeConfig = state.providerConfigs[state.aiProvider] ?: AiProviderConfig(
            baseUrl = state.localEndpointUrl,
            modelName = state.selectedModelLabel
        )
        _uiState.update { it.copy(isGeneratingImage = true, imageGenError = null) }
        viewModelScope.launch {
            aiService.generateCreativeImage(clean, state.selectedAspectRatio, state.aiProvider, activeConfig)
                .onSuccess { fileUri ->
                    updateAndPersist("Generated AI visual", clean.take(40), "Tools") {
                        it.copy(
                            isGeneratingImage = false,
                            imageGenError = null,
                            creativeGallery = listOf(
                                CreativeAssetRef(newId(), fileUri, "AI: ${clean.take(45)}", it.selectedAspectRatio)
                            ) + it.creativeGallery,
                            statusMessage = "Image generated & saved to gallery"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isGeneratingImage = false,
                            imageGenError = err.localizedMessage ?: "Image generation failed."
                        )
                    }
                }
        }
    }

    override fun clearImageGenError() {
        _uiState.update { it.copy(imageGenError = null) }
    }

    override fun removeCreativeAsset(id: String) = updateAndPersist { state ->
        state.copy(creativeGallery = state.creativeGallery.filterNot { it.id == id })
    }

    override fun exportDataJson(): String = localStore.exportAsJson(_uiState.value)

    override fun resetAllLocalData() {
        localStore.clearAll()
        val fresh = localStore.loadState()
        _uiState.value = fresh.copy(
            showSplash = false,
            profile = fresh.profile.copy(email = OFFLINE_EMAIL_LABEL),
            statusMessage = "Local workspace reset"
        )
    }

    private fun newId(): String = UUID.randomUUID().toString().take(8)
    private fun nowShort(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

    private companion object {
        const val OFFLINE_EMAIL_LABEL = "Local Offline Workspace (GitHub APK)"
    }
}
