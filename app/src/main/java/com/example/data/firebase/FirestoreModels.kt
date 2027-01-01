package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserWorkspaceDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Explorer",
    val email: String = "",
    val roleLabel: String = "Student · Creator · Builder",
    val darkTheme: Boolean = true,
    val language: String = "ENGLISH",
    val notificationsEnabled: Boolean = true,
    val aiProvider: String = "NONE",
    val selectedModelLabel: String = "Unconfigured (Stage 4)",
    val localEndpointUrl: String = "",
    val selectedClassLevel: Long = 10L,
    val selectedSubject: String = "Mathematics",
    val completedChapterIds: List<String> = emptyList(),
    val selectedAspectRatio: String = "16:9",
    val devCodeHtml: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaskDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "General",
    val priority: String = "MEDIUM",
    val done: Boolean = false,
    val dueLabel: String = "Today",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HabitDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val schedule: String = "Daily",
    val completedToday: Boolean = false,
    val totalCheckIns: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GoalDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val area: String = "Personal",
    val progressPercent: Long = 0L,
    val targetLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NoteDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val updatedLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Conversation",
    val modelLabel: String = "Unconfigured (Stage 4)",
    val languageCode: String = "EN",
    val updatedLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val timestampLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TimetableSlotDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val day: String = "Mon",
    val time: String = "",
    val subject: String = "",
    val focus: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScriptDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val format: String = "Short",
    val hook: String = "",
    val body: String = "",
    val description: String = "",
    val hashtags: String = "",
    val thumbnailConcept: String = "",
    val updatedLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IdeaDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val format: String = "Short",
    val plannedDay: String = "This week",
    val status: String = "Idea",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UploadDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val tags: String = "",
    val privacyStatus: String = "private",
    val madeForKids: Boolean = false,
    val channelId: String = "",
    val channelTitle: String = "",
    val videoDisplayName: String = "",
    val videoSizeBytes: Long = 0L,
    val status: String = "APPROVED",
    val youtubeVideoId: String = "",
    val errorMessage: String = "",
    val approvedAtLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val detail: String = "",
    val section: String = "Home",
    val timestampLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
