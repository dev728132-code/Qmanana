package com.example.data

import androidx.compose.runtime.Immutable

enum class NexoraTab(val label: String) {
    HOME("Home"),
    AI("AI"),
    STUDY("Study"),
    STUDIO("Studio"),
    TOOLS("Tools"),
    PROFILE("Profile")
}

enum class AppLanguage(val displayName: String, val shortCode: String) {
    ENGLISH("English", "EN"),
    HINDI("हिंदी (Hindi)", "HI"),
    HINGLISH("Hinglish", "HI-EN")
}

enum class OrbMotionState(val label: String) {
    IDLE("Standby"),
    LISTENING("Listening"),
    THINKING("Thinking"),
    SPEAKING("Speaking"),
    ERROR("Attention needed")
}

enum class AiProviderOption(
    val id: String,
    val label: String,
    val description: String,
    val requiresCredentials: Boolean,
    val stageTag: String,
    val defaultModel: String,
    val defaultBaseUrl: String
) {
    GEMINI_AI_LOGIC(
        id = "gemini_ai_logic",
        label = "Built-in Gemini (Firebase AI)",
        description = "No API key needed when Firebase is active. Uses Gemini 4 Hydrogen with fast 3.5 Flash Lite failover.",
        requiresCredentials = false,
        stageTag = "Built-in",
        defaultModel = "gemini-4-hydrogen",
        defaultBaseUrl = ""
    ),
    GEMINI_API_KEY(
        id = "gemini_api_key",
        label = "Google Gemini API Key",
        description = "Use your own Google AI Studio key (AIza...). Works in every build including GitHub APKs.",
        requiresCredentials = true,
        stageTag = "Gemini Key",
        defaultModel = "gemini-2.5-flash",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta"
    ),
    OPENAI_COMPATIBLE(
        id = "openai_compatible",
        label = "NVIDIA / OpenRouter / OpenAI / Groq",
        description = "Any OpenAI-compatible API key & URL — NVIDIA Nemotron free tier, OpenRouter :free, Groq, OpenAI, or DeepSeek.",
        requiresCredentials = true,
        stageTag = "Cloud API",
        defaultModel = "nvidia/llama-3.1-nemotron-70b-instruct",
        defaultBaseUrl = "https://integrate.api.nvidia.com/v1"
    ),
    LOCAL_OLLAMA(
        id = "local_ollama",
        label = "Ollama / Self-Hosted Link",
        description = "PC LAN Ollama server or HTTPS tunnel URL (e.g. qwen3.5:2b). On Android never use 127.0.0.1.",
        requiresCredentials = false,
        stageTag = "Local LAN",
        defaultModel = "qwen3.5:2b",
        defaultBaseUrl = ""
    ),
    NONE(
        id = "none",
        label = "Offline (AI Disabled)",
        description = "Keep all AI network calls turned off while using your local workspace.",
        requiresCredentials = false,
        stageTag = "Offline",
        defaultModel = "Offline",
        defaultBaseUrl = ""
    )
}

@Immutable
data class AiProviderConfig(
    val apiKey: String = "",
    val baseUrl: String = "",
    val modelName: String = "",
    val lastTestMessage: String = "",
    val lastTestedOk: Boolean? = null
)

@Immutable
data class AiAttachment(
    val id: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val isImage: Boolean,
    val uriString: String
)

@Immutable
data class WorkspaceAutomationReport(
    val goal: String,
    val summary: String,
    val createdTasks: Int,
    val createdHabits: Int,
    val createdNotes: Int,
    val createdSlots: Int,
    val createdIdeas: Int,
    val createdScripts: Int
)

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High")
}

@Immutable
data class NexoraTask(
    val id: String,
    val title: String,
    val category: String,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val isDone: Boolean = false,
    val dueLabel: String = "Today"
)

@Immutable
data class NexoraHabit(
    val id: String,
    val title: String,
    val schedule: String,
    val completedToday: Boolean = false,
    val totalCheckIns: Int = 0
)

@Immutable
data class NexoraGoal(
    val id: String,
    val title: String,
    val area: String,
    val progressPercent: Int = 0,
    val targetLabel: String = ""
)

@Immutable
data class NexoraNote(
    val id: String,
    val title: String,
    val content: String,
    val updatedAt: String
)

@Immutable
data class ChatMessage(
    val id: String,
    val role: String, // "user", "assistant", or "system_notice"
    val text: String,
    val timestamp: String,
    val attachmentSummary: String = ""
)

@Immutable
data class ChatConversation(
    val id: String,
    val title: String,
    val modelLabel: String,
    val languageCode: String,
    val updatedAt: String,
    val messages: List<ChatMessage>
)

@Immutable
data class CreatorScript(
    val id: String,
    val title: String,
    val format: String, // "Long Video" or "Short"
    val hook: String,
    val body: String,
    val description: String,
    val hashtags: String,
    val updatedAt: String,
    val thumbnailConcept: String = ""
)

@Immutable
data class CreatorIdea(
    val id: String,
    val title: String,
    val format: String,
    val plannedDay: String,
    val status: String, // "Idea", "Scripting", "Filming", "Ready"
    val notes: String = ""
)

@Immutable
data class YouTubeChannelInfo(
    val channelId: String,
    val title: String,
    val handle: String,
    val thumbnailUrl: String,
    val subscriberCount: String?,
    val videoCount: String?,
    val canUpload: Boolean = true,
    val connectionMode: String = "Google OAuth"
)

@Immutable
data class YouTubeUploadRecord(
    val id: String,
    val title: String,
    val description: String,
    val tags: String,
    val privacyStatus: String,
    val madeForKids: Boolean,
    val channelId: String,
    val channelTitle: String,
    val videoDisplayName: String,
    val videoSizeBytes: Long,
    val status: String, // "APPROVED", "UPLOADING", "UPLOADED", "FAILED"
    val youtubeVideoId: String,
    val errorMessage: String,
    val approvedAtLabel: String
)

sealed interface UploadProgressState {
    data object Idle : UploadProgressState
    data class Uploading(
        val recordId: String,
        val title: String,
        val progress: Float,
        val bytesSent: Long,
        val totalBytes: Long
    ) : UploadProgressState
    data class Succeeded(val recordId: String, val title: String, val youtubeVideoId: String) : UploadProgressState
    data class Failed(val recordId: String, val title: String, val message: String) : UploadProgressState
}

@Immutable
data class TimetableSlot(
    val id: String,
    val day: String,
    val time: String,
    val subject: String,
    val focus: String
)

@Immutable
data class ActivityEntry(
    val id: String,
    val title: String,
    val detail: String,
    val section: String,
    val timestamp: String
)

@Immutable
data class CreativeAssetRef(
    val id: String,
    val uriString: String,
    val label: String,
    val aspectRatio: String
)

@Immutable
data class StudyChapter(
    val id: String,
    val classLevel: Int,
    val subject: String,
    val title: String,
    val summary: String,
    val keyPoints: List<String>
)

@Immutable
data class StudyQuizQuestion(
    val id: String,
    val classLevel: Int,
    val subject: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val hint: String,
    val explanation: String
)

@Immutable
data class StudyFlashcard(
    val id: String,
    val classLevel: Int,
    val subject: String,
    val front: String,
    val back: String
)

@Immutable
data class SearchableTool(
    val id: String,
    val title: String,
    val subtitle: String,
    val targetTab: NexoraTab,
    val targetSubTab: Int = 0
)

@Immutable
data class UserProfile(
    val displayName: String = "Explorer",
    val email: String = "Local workspace",
    val roleLabel: String = "Student · Creator · Builder"
)

@Immutable
data class NexoraUiState(
    val showSplash: Boolean = true,
    val currentTab: NexoraTab = NexoraTab.HOME,
    val inSettings: Boolean = false,
    val inModelManager: Boolean = false,
    val activeStudySubTab: Int = 0,
    val activeStudioSubTab: Int = 0,
    val activeToolsSubTab: Int = 0,
    val isDarkTheme: Boolean = true,
    val reducedMotionEnabled: Boolean = false,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val notificationsEnabled: Boolean = true,
    val aiProvider: AiProviderOption = AiProviderOption.GEMINI_AI_LOGIC,
    val selectedModelLabel: String = "gemini-4-hydrogen",
    val localEndpointUrl: String = "",
    val providerConfigs: Map<AiProviderOption, AiProviderConfig> = emptyMap(),
    val pendingAttachments: List<AiAttachment> = emptyList(),
    val isAiStreaming: Boolean = false,
    val streamingDraftText: String = "",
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
    val imageGenError: String? = null,
    val profile: UserProfile = UserProfile(),
    val searchQuery: String = "",
    val tasks: List<NexoraTask> = emptyList(),
    val habits: List<NexoraHabit> = emptyList(),
    val goals: List<NexoraGoal> = emptyList(),
    val notes: List<NexoraNote> = emptyList(),
    val conversations: List<ChatConversation> = emptyList(),
    val activeConversationId: String? = null,
    val selectedClassLevel: Int = 10,
    val selectedSubject: String = "Mathematics",
    val completedChapterIds: Set<String> = emptySet(),
    val timetableSlots: List<TimetableSlot> = emptyList(),
    val creatorScripts: List<CreatorScript> = emptyList(),
    val creatorIdeas: List<CreatorIdea> = emptyList(),
    val creatorUploads: List<YouTubeUploadRecord> = emptyList(),
    val youtubeChannel: YouTubeChannelInfo? = null,
    val isYouTubeConnected: Boolean = false,
    val isYouTubeConnecting: Boolean = false,
    val youtubeError: String? = null,
    val youtubeApiKeySaved: String = "",
    val youtubeChannelQuerySaved: String = "",
    val uploadProgress: UploadProgressState = UploadProgressState.Idle,
    val creativeGallery: List<CreativeAssetRef> = emptyList(),
    val selectedAspectRatio: String = "16:9",
    val devCodeHtml: String = DEFAULT_DEV_CODE,
    val devRunJsEnabled: Boolean = false,
    val activityLog: List<ActivityEntry> = emptyList(),
    val statusMessage: String? = null
)

const val DEFAULT_DEV_CODE = """<!DOCTYPE html>
<html>
<head>
<style>
  body {
    margin: 0;
    padding: 20px;
    background: #0F1420;
    color: #F1F5F9;
    font-family: sans-serif;
  }
  .card {
    border: 1px solid #2A3550;
    border-radius: 14px;
    padding: 16px;
    background: #171D2C;
  }
  h2 { color: #60A5FA; margin: 0 0 8px 0; }
  p { color: #94A3B8; margin: 0; line-height: 1.5; }
</style>
</head>
<body>
  <div class="card">
    <h2>NEXORA Sandbox</h2>
    <p>Edit this HTML/CSS/JS snippet or ask AI to build & fix code live.</p>
  </div>
</body>
</html>"""
