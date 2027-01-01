package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityEntry
import com.example.data.AiProviderOption
import com.example.data.AiProviderStatus
import com.example.data.AppLanguage
import com.example.data.ChatConversation
import com.example.data.ChatMessage
import com.example.data.CreativeAssetRef
import com.example.data.CreatorIdea
import com.example.data.CreatorScript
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
import com.example.data.YouTubeUploadRecord
import com.example.youtube.YouTubeApiService
import com.example.youtube.YouTubeOAuthHelper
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
    private val localStore: NexoraLocalStore,
    private val youTubeApi: YouTubeApiService = YouTubeApiService()
) : ViewModel(), NexoraWorkspaceContract {

    override val aiGateway = StageOneAiProviderGateway()

    override val searchableTools: List<SearchableTool> = listOf(
        SearchableTool("st_ai", "AI Assistant", "Local prompt drafts & model setup", NexoraTab.AI),
        SearchableTool("st_study_ch", "Study Master · Chapters", "CBSE Class 6–12 outlines & progress", NexoraTab.STUDY, 0),
        SearchableTool("st_study_qz", "Study Master · Quiz", "Practice MCQs with hints & explanations", NexoraTab.STUDY, 1),
        SearchableTool("st_study_fc", "Study Master · Flashcards", "Interactive concept recall deck", NexoraTab.STUDY, 2),
        SearchableTool("st_study_tt", "Study Master · Timetable", "Weekly study schedule", NexoraTab.STUDY, 3),
        SearchableTool("st_studio_ws", "Creator Studio · Ideas", "Video pipeline, Shorts planner & templates", NexoraTab.STUDIO, 0),
        SearchableTool("st_studio_sc", "Script Workspace", "Hooks, scripts, descriptions & thumbnail concepts", NexoraTab.STUDIO, 1),
        SearchableTool("st_studio_cal", "Content Calendar", "Weekly upload schedule & production status", NexoraTab.STUDIO, 2),
        SearchableTool("st_studio_yt", "YouTube Studio & Uploads", "OAuth channel link, approval & upload history", NexoraTab.STUDIO, 3),
        SearchableTool("st_tools_prod", "Productivity & Tasks", "Tasks, habits, goals & notes", NexoraTab.TOOLS, 0),
        SearchableTool("st_tools_dev", "Developer Lab", "HTML/CSS/JS editor & sandbox preview", NexoraTab.TOOLS, 1),
        SearchableTool("st_tools_cre", "Creative Lab", "Image gallery, aspect ratios & picker", NexoraTab.TOOLS, 2),
        SearchableTool("st_profile", "Profile & Local Storage", "Account summary & Stage roadmap", NexoraTab.PROFILE)
    )

    private var youtubeAccessToken: String? = null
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
                activeStudySubTab = if (tab == NexoraTab.STUDY && subTab != null) subTab else state.activeStudySubTab,
                activeStudioSubTab = if (tab == NexoraTab.STUDIO && subTab != null) subTab else state.activeStudioSubTab,
                activeToolsSubTab = if (tab == NexoraTab.TOOLS && subTab != null) subTab else state.activeToolsSubTab
            )
        }
    }

    override fun setStudySubTab(index: Int) = _uiState.update { it.copy(activeStudySubTab = index) }
    override fun setStudioSubTab(index: Int) = _uiState.update { it.copy(activeStudioSubTab = index) }
    override fun setToolsSubTab(index: Int) = _uiState.update { it.copy(activeToolsSubTab = index) }
    override fun openSettings() = _uiState.update { it.copy(inSettings = true) }
    override fun closeSettings() = _uiState.update { it.copy(inSettings = false) }
    override fun updateSearchQuery(query: String) = _uiState.update { it.copy(searchQuery = query) }
    override fun clearStatusMessage() = _uiState.update { it.copy(statusMessage = null) }

    override fun setDarkTheme(dark: Boolean) = updateAndPersist("Switched theme", if (dark) "Dark mode" else "Light mode", "Settings") {
        it.copy(isDarkTheme = dark)
    }

    override fun setLanguage(language: AppLanguage) = updateAndPersist("Updated language", language.displayName, "Settings") {
        it.copy(language = language)
    }

    override fun setNotifications(enabled: Boolean) = updateAndPersist {
        it.copy(notificationsEnabled = enabled)
    }

    override fun setAiProvider(option: AiProviderOption, modelLabel: String, endpoint: String) =
        updateAndPersist("Updated AI provider selection", option.label, "Settings") {
            it.copy(
                aiProvider = option,
                selectedModelLabel = modelLabel.ifBlank { option.label }.take(100),
                localEndpointUrl = endpoint.trim().take(300)
            )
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

    override fun createNewConversation() {
        updateAndPersist("Started conversation draft", _uiState.value.aiProvider.label, "AI") { state ->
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

    override fun sendPromptDraft(rawText: String) {
        val prompt = rawText.trim()
        if (prompt.isEmpty()) return
        val status = aiGateway.getStatus(_uiState.value.aiProvider, _uiState.value.selectedModelLabel)
        val noticeText = when (status) {
            is AiProviderStatus.Disconnected ->
                "Disconnected: ${status.reason} Your prompt is saved locally so you can retry once a live provider is connected in Stage 4."
            is AiProviderStatus.Ready -> "Provider ready."
        }
        updateAndPersist("Saved prompt draft", prompt.take(40), "AI") { state ->
            val now = nowShort()
            val userMsg = ChatMessage(newId(), "user", prompt, now)
            val noticeMsg = ChatMessage(newId(), "system_notice", noticeText, now)
            val existing = state.conversations.firstOrNull { it.id == state.activeConversationId }
            val updatedConvos = if (existing == null) {
                val created = ChatConversation(
                    id = newId(),
                    title = prompt.take(28).ifBlank { "New Conversation" },
                    modelLabel = state.selectedModelLabel,
                    languageCode = state.language.shortCode,
                    updatedAt = now,
                    messages = listOf(userMsg, noticeMsg)
                )
                listOf(created) + state.conversations
            } else {
                state.conversations.map { c ->
                    if (c.id == existing.id) {
                        c.copy(
                            title = if (c.title == "New Conversation") prompt.take(28) else c.title,
                            updatedAt = now,
                            messages = c.messages + userMsg + noticeMsg
                        )
                    } else c
                }
            }
            state.copy(
                conversations = updatedConvos,
                activeConversationId = updatedConvos.firstOrNull {
                    it.id == (existing?.id ?: updatedConvos.first().id)
                }?.id
            )
        }
    }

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

    override fun setYouTubeConnecting(connecting: Boolean) {
        _uiState.update { it.copy(isYouTubeConnecting = connecting, youtubeError = if (connecting) null else it.youtubeError) }
    }

    override fun setYouTubeError(message: String?) {
        _uiState.update { it.copy(isYouTubeConnecting = false, youtubeError = message) }
    }

    override fun onYouTubeAuthorized(accessToken: String) {
        _uiState.update { it.copy(isYouTubeConnecting = true, youtubeError = null) }
        viewModelScope.launch {
            youTubeApi.fetchMyChannel(accessToken).onSuccess { channel ->
                youtubeAccessToken = accessToken
                _uiState.update {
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

    override fun disconnectYouTube(context: Context) {
        val token = youtubeAccessToken
        youtubeAccessToken = null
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
        if (token.isNullOrBlank() || channel == null) {
            _uiState.update { it.copy(youtubeError = "Connect your YouTube channel before uploading.") }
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

    override fun updateDevCode(code: String) = updateAndPersist { it.copy(devCodeHtml = code) }

    override fun formatDevCode() = updateAndPersist("Formatted HTML snippet", "", "Tools") { state ->
        val formatted = state.devCodeHtml.replace(Regex(">\\s+<"), ">\n<").lines().joinToString("\n") { it.trimEnd() }.trim()
        state.copy(devCodeHtml = formatted, statusMessage = "Code formatted")
    }

    override fun selectAspectRatio(ratio: String) = updateAndPersist { it.copy(selectedAspectRatio = ratio) }

    override fun addCreativeAsset(uriString: String, label: String) = updateAndPersist { state ->
        state.copy(creativeGallery = listOf(CreativeAssetRef(newId(), uriString, label, state.selectedAspectRatio)) + state.creativeGallery)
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
