package com.example.ui

import android.content.Context
import android.net.Uri
import com.example.data.AiProviderGateway
import com.example.data.AiProviderOption
import com.example.data.AppLanguage
import com.example.data.CreatorScript
import com.example.data.NexoraTab
import com.example.data.NexoraUiState
import com.example.data.SearchableTool
import com.example.data.TaskPriority
import kotlinx.coroutines.flow.StateFlow

interface NexoraWorkspaceContract {
    val uiState: StateFlow<NexoraUiState>
    val aiGateway: AiProviderGateway
    val searchableTools: List<SearchableTool>

    fun selectTab(tab: NexoraTab, subTab: Int? = null)
    fun setStudySubTab(index: Int)
    fun setStudioSubTab(index: Int)
    fun setToolsSubTab(index: Int)
    fun openSettings()
    fun closeSettings()
    fun openModelManager()
    fun closeModelManager()
    fun applyAndTestModel(option: AiProviderOption, baseUrl: String, modelId: String)
    fun updateSearchQuery(query: String)
    fun clearStatusMessage()

    fun setDarkTheme(dark: Boolean)
    fun setReducedMotion(enabled: Boolean)
    fun setLanguage(language: AppLanguage)
    fun setNotifications(enabled: Boolean)
    fun setAiProvider(option: AiProviderOption, modelLabel: String, endpoint: String = "")
    fun saveProviderConfig(
        option: AiProviderOption,
        apiKey: String,
        baseUrl: String,
        modelName: String,
        activate: Boolean = true
    )
    fun testProviderConnection(
        option: AiProviderOption,
        apiKey: String,
        baseUrl: String,
        modelName: String
    )
    fun clearConnectionTestFeedback()
    fun updateProfile(name: String, role: String)

    fun createNewConversation()
    fun selectConversation(id: String)
    fun renameConversation(id: String, newTitle: String)
    fun deleteConversation(id: String)
    fun attachPickedUri(uri: Uri, isImage: Boolean)
    fun removePendingAttachment(id: String)
    fun clearPendingAttachments()
    fun sendPromptDraft(rawText: String)
    fun stopAiGeneration()
    fun regenerateLastResponse()
    fun runWorkspaceAutomation(goal: String)
    fun clearAutomationReport()

    fun selectClassLevel(classLevel: Int)
    fun selectSubject(subject: String)
    fun toggleChapterCompleted(chapterId: String, chapterTitle: String)
    fun addTimetableSlot(day: String, time: String, subject: String, focus: String)
    fun deleteTimetableSlot(id: String)
    fun explainStudyTopic(topic: String)
    fun generateAiStudyQuiz(topic: String)
    fun generateAiStudyFlashcards(topic: String)
    fun clearStudyAiOutputs()

    fun addCreatorIdea(title: String, format: String, plannedDay: String, notes: String = "")
    fun updateCreatorIdea(id: String, title: String, format: String, plannedDay: String, status: String, notes: String)
    fun cycleIdeaStatus(id: String)
    fun deleteCreatorIdea(id: String)
    fun saveCreatorScript(
        id: String?,
        title: String,
        format: String,
        hook: String,
        body: String,
        description: String,
        hashtags: String,
        thumbnailConcept: String = ""
    )
    fun deleteCreatorScript(id: String)
    fun generateAiCreatorIdeas(niche: String, format: String)
    fun generateAiFullScript(topic: String, format: String, onScriptReady: (CreatorScript) -> Unit)

    fun setYouTubeConnecting(connecting: Boolean)
    fun setYouTubeError(message: String?)
    fun onYouTubeAuthorized(accessToken: String)
    fun connectYouTubeWithAccessToken(accessToken: String)
    fun connectYouTubeWithApiKey(apiKey: String, channelQuery: String)
    fun disconnectYouTube(context: Context)
    fun clearUploadProgress()
    fun approveAndUploadVideo(
        context: Context,
        videoUri: Uri,
        title: String,
        description: String,
        tags: String,
        privacyStatus: String,
        madeForKids: Boolean
    )
    fun deleteUploadRecord(id: String)

    fun addTask(title: String, category: String, priority: TaskPriority)
    fun toggleTask(id: String)
    fun deleteTask(id: String)
    fun addHabit(title: String, schedule: String)
    fun toggleHabit(id: String)
    fun addGoal(title: String, area: String, target: String)
    fun updateGoalProgress(id: String, delta: Int)
    fun deleteGoal(id: String)
    fun addNote(title: String, content: String)
    fun deleteNote(id: String)

    fun updateDevCode(code: String)
    fun formatDevCode()
    fun assistDevLabCode(instruction: String)
    fun setDevRunJsEnabled(enabled: Boolean)
    fun sendCodeToDevLab(htmlCode: String)
    fun selectAspectRatio(ratio: String)
    fun addCreativeAsset(uriString: String, label: String)
    fun generateCreativeAiImage(prompt: String)
    fun clearImageGenError()
    fun removeCreativeAsset(id: String)

    fun exportDataJson(): String
    fun resetAllLocalData()
}
