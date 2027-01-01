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

enum class AiProviderOption(
    val id: String,
    val label: String,
    val description: String,
    val requiresCredentials: Boolean,
    val stageTag: String
) {
    NONE(
        id = "none",
        label = "Not Connected",
        description = "Offline Stage 1 mode. No API calls are made and no fake responses are returned.",
        requiresCredentials = false,
        stageTag = "Active"
    ),
    GEMINI_AI_LOGIC(
        id = "gemini_ai_logic",
        label = "Gemini via Firebase AI Logic",
        description = "Recommended secure cloud provider for Android without shipping client API keys.",
        requiresCredentials = true,
        stageTag = "Stage 4"
    ),
    LOCAL_OLLAMA(
        id = "local_ollama",
        label = "Local Model Endpoint (Ollama / LAN)",
        description = "Self-hosted open-weight model on your own hardware for private free-tier inference.",
        requiresCredentials = false,
        stageTag = "Stage 4"
    ),
    OPENAI_COMPATIBLE(
        id = "openai_compatible",
        label = "Custom Provider (Server Proxy)",
        description = "Connect through your own backend proxy using user-configured credentials.",
        requiresCredentials = true,
        stageTag = "Stage 4"
    )
}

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
    val role: String, // "user" or "system_notice"
    val text: String,
    val timestamp: String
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
    val videoCount: String?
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
    val email: String = "Local Stage 1 profile (sign-in in Stage 2)",
    val roleLabel: String = "Student · Creator · Builder"
)

@Immutable
data class NexoraUiState(
    val showSplash: Boolean = true,
    val currentTab: NexoraTab = NexoraTab.HOME,
    val inSettings: Boolean = false,
    val activeStudySubTab: Int = 0,
    val activeStudioSubTab: Int = 0,
    val activeToolsSubTab: Int = 0,
    val isDarkTheme: Boolean = true,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val notificationsEnabled: Boolean = true,
    val aiProvider: AiProviderOption = AiProviderOption.NONE,
    val selectedModelLabel: String = "Unconfigured (Stage 4)",
    val localEndpointUrl: String = "",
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
    <p>Edit this HTML/CSS snippet and tap Format or Preview.</p>
  </div>
</body>
</html>"""
