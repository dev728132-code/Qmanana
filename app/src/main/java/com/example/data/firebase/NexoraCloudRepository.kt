package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.ActivityEntry
import com.example.data.AiProviderOption
import com.example.data.AppLanguage
import com.example.data.ChatConversation
import com.example.data.ChatMessage
import com.example.data.CreatorIdea
import com.example.data.CreatorScript
import com.example.data.DEFAULT_DEV_CODE
import com.example.data.NexoraGoal
import com.example.data.NexoraHabit
import com.example.data.NexoraNote
import com.example.data.NexoraTask
import com.example.data.NexoraUiState
import com.example.data.TaskPriority
import com.example.data.TimetableSlot
import com.example.data.YouTubeUploadRecord
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NexoraCloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.guardFirestoreErrors(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    suspend fun ensureWorkspaceInitialized(
        userId: String,
        displayName: String,
        email: String,
        seedLocalState: NexoraUiState
    ): Result<Unit> = try {
        val uid = requireUserId(userId)
        val ref = userDoc(uid)
        val snap = ref.get().await()
        if (!snap.exists()) {
            val batch = db.batch()
            val safeName = displayName.trim().ifBlank { "Explorer" }.take(60)
            val safeEmail = email.trim().take(160)

            val workspacePayload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "email" to safeEmail,
                "roleLabel" to seedLocalState.profile.roleLabel.take(100),
                "darkTheme" to seedLocalState.isDarkTheme,
                "language" to seedLocalState.language.name,
                "notificationsEnabled" to seedLocalState.notificationsEnabled,
                "aiProvider" to seedLocalState.aiProvider.name,
                "selectedModelLabel" to seedLocalState.selectedModelLabel.take(100),
                "localEndpointUrl" to seedLocalState.localEndpointUrl.take(300),
                "selectedClassLevel" to seedLocalState.selectedClassLevel.coerceIn(6, 12),
                "selectedSubject" to seedLocalState.selectedSubject.take(60),
                "completedChapterIds" to seedLocalState.completedChapterIds.take(200),
                "selectedAspectRatio" to seedLocalState.selectedAspectRatio,
                "devCodeHtml" to seedLocalState.devCodeHtml.ifBlank { DEFAULT_DEV_CODE }.take(20000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(ref, workspacePayload)

            seedLocalState.tasks.take(15).forEach { t ->
                val docRef = ref.collection("tasks").document()
                batch.set(docRef, mapOf(
                    "userId" to uid,
                    "title" to t.title.take(200),
                    "category" to t.category.take(60),
                    "priority" to t.priority.name,
                    "done" to t.isDone,
                    "dueLabel" to t.dueLabel.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
            }

            seedLocalState.habits.take(10).forEach { h ->
                val docRef = ref.collection("habits").document()
                batch.set(docRef, mapOf(
                    "userId" to uid,
                    "title" to h.title.take(200),
                    "schedule" to h.schedule.take(80),
                    "completedToday" to h.completedToday,
                    "totalCheckIns" to h.totalCheckIns.coerceAtLeast(0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
            }

            seedLocalState.goals.take(10).forEach { g ->
                val docRef = ref.collection("goals").document()
                batch.set(docRef, mapOf(
                    "userId" to uid,
                    "title" to g.title.take(200),
                    "area" to g.area.take(80),
                    "progressPercent" to g.progressPercent.coerceIn(0, 100),
                    "targetLabel" to g.targetLabel.take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
            }

            seedLocalState.notes.take(10).forEach { n ->
                val docRef = ref.collection("notes").document()
                batch.set(docRef, mapOf(
                    "userId" to uid,
                    "title" to n.title.take(200),
                    "content" to n.content.take(10000),
                    "updatedLabel" to n.updatedAt.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
            }

            seedLocalState.timetableSlots.take(15).forEach { tt ->
                val docRef = ref.collection("timetable").document()
                batch.set(docRef, mapOf(
                    "userId" to uid,
                    "day" to tt.day.take(30),
                    "time" to tt.time.take(40),
                    "subject" to tt.subject.take(80),
                    "focus" to tt.focus.take(140),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
            }

            seedLocalState.creatorScripts.take(10).forEach { s ->
                val docRef = ref.collection("scripts").document()
                batch.set(docRef, mapOf(
                    "userId" to uid,
                    "title" to s.title.take(200),
                    "format" to s.format.take(40),
                    "hook" to s.hook.take(1000),
                    "body" to s.body.take(15000),
                    "description" to s.description.take(3000),
                    "hashtags" to s.hashtags.take(500),
                    "thumbnailConcept" to s.thumbnailConcept.take(1000),
                    "updatedLabel" to s.updatedAt.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
            }

            seedLocalState.creatorIdeas.take(10).forEach { idea ->
                val docRef = ref.collection("ideas").document()
                batch.set(docRef, mapOf(
                    "userId" to uid,
                    "title" to idea.title.take(200),
                    "format" to idea.format.take(40),
                    "plannedDay" to idea.plannedDay.take(40),
                    "status" to idea.status,
                    "notes" to idea.notes.take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
            }

            val actRef = ref.collection("activities").document()
            batch.set(actRef, mapOf(
                "userId" to uid,
                "title" to "Connected Stage 2 cloud workspace",
                "detail" to safeEmail.ifBlank { "Google Sign-In verified" },
                "section" to "Profile",
                "timestampLabel" to "Now",
                "createdAt" to FieldValue.serverTimestamp()
            ))

            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$userId")
        Result.failure(e)
    }

    fun observeWorkspace(userId: String): Flow<UserWorkspaceDoc?> = flow {
        val uid = requireUserId(userId)
        emitAll(
            userDoc(uid).snapshots()
                .map { it.toObject(UserWorkspaceDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestoreErrors(uid, OperationType.GET, "users/$uid")
        )
    }

    fun observeTasks(userId: String): Flow<List<NexoraTask>> = flow {
        val uid = requireUserId(userId)
        emitAll(
            userDoc(uid).collection("tasks")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TaskDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { d ->
                            NexoraTask(
                                id = d.id,
                                title = d.title,
                                category = d.category,
                                priority = TaskPriority.entries.firstOrNull { it.name == d.priority } ?: TaskPriority.MEDIUM,
                                isDone = d.done,
                                dueLabel = d.dueLabel
                            )
                        }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, "users/$uid/tasks")
        )
    }

    fun observeHabits(userId: String): Flow<List<NexoraHabit>> = flow {
        val uid = requireUserId(userId)
        emitAll(
            userDoc(uid).collection("habits")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(HabitDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { d ->
                            NexoraHabit(
                                id = d.id,
                                title = d.title,
                                schedule = d.schedule,
                                completedToday = d.completedToday,
                                totalCheckIns = d.totalCheckIns.toInt()
                            )
                        }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, "users/$uid/habits")
        )
    }

    fun observeGoals(userId: String): Flow<List<NexoraGoal>> = flow {
        val uid = requireUserId(userId)
        emitAll(
            userDoc(uid).collection("goals")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GoalDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { d ->
                            NexoraGoal(
                                id = d.id,
                                title = d.title,
                                area = d.area,
                                progressPercent = d.progressPercent.toInt().coerceIn(0, 100),
                                targetLabel = d.targetLabel
                            )
                        }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, "users/$uid/goals")
        )
    }

    fun observeNotes(userId: String): Flow<List<NexoraNote>> = flow {
        val uid = requireUserId(userId)
        emitAll(
            userDoc(uid).collection("notes")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(NoteDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { d ->
                            NexoraNote(
                                id = d.id,
                                title = d.title,
                                content = d.content,
                                updatedAt = d.updatedLabel.ifBlank { "Synced" }
                            )
                        }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, "users/$uid/notes")
        )
    }

    fun observeConversations(userId: String): Flow<List<ChatConversation>> = flow {
        val uid = requireUserId(userId)
        emitAll(
            userDoc(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ConversationDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { d ->
                            ChatConversation(
                                id = d.id,
                                title = d.title,
                                modelLabel = d.modelLabel,
                                languageCode = d.languageCode,
                                updatedAt = d.updatedLabel.ifBlank { "Synced" },
                                messages = emptyList()
                            )
                        }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, "users/$uid/conversations")
        )
    }

    fun observeConversationMessages(userId: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId(userId)
        require(conversationId.isNotBlank())
        emitAll(
            userDoc(uid).collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { d ->
                            ChatMessage(
                                id = d.id,
                                role = d.role,
                                text = d.text,
                                timestamp = d.timestampLabel
                            )
                        }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, "users/$uid/conversations/$conversationId/messages")
        )
    }

    fun observeTimetable(userId: String): Flow<List<TimetableSlot>> = flow {
        val uid = requireUserId(userId)
        emitAll(
            userDoc(uid).collection("timetable")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TimetableSlotDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { d ->
                            TimetableSlot(
                                id = d.id,
                                day = d.day,
                                time = d.time,
                                subject = d.subject,
                                focus = d.focus
                            )
                        }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, "users/$uid/timetable")
        )
    }

    fun observeScripts(userId: String): Flow<List<CreatorScript>> = flow {
        val uid = requireUserId(userId)
        emitAll(
            userDoc(uid).collection("scripts")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ScriptDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { d ->
                            CreatorScript(
                                id = d.id,
                                title = d.title,
                                format = d.format,
                                hook = d.hook,
                                body = d.body,
                                description = d.description,
                                hashtags = d.hashtags,
                                updatedAt = d.updatedLabel.ifBlank { "Synced" },
                                thumbnailConcept = d.thumbnailConcept
                            )
                        }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, "users/$uid/scripts")
        )
    }

    fun observeIdeas(userId: String): Flow<List<CreatorIdea>> = flow {
        val uid = requireUserId(userId)
        emitAll(
            userDoc(uid).collection("ideas")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(IdeaDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { d ->
                            CreatorIdea(
                                id = d.id,
                                title = d.title,
                                format = d.format,
                                plannedDay = d.plannedDay,
                                status = d.status,
                                notes = d.notes
                            )
                        }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, "users/$uid/ideas")
        )
    }

    fun observeUploads(userId: String): Flow<List<YouTubeUploadRecord>> = flow {
        val uid = requireUserId(userId)
        emitAll(
            userDoc(uid).collection("uploads")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UploadDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { d ->
                            YouTubeUploadRecord(
                                id = d.id,
                                title = d.title,
                                description = d.description,
                                tags = d.tags,
                                privacyStatus = d.privacyStatus,
                                madeForKids = d.madeForKids,
                                channelId = d.channelId,
                                channelTitle = d.channelTitle,
                                videoDisplayName = d.videoDisplayName,
                                videoSizeBytes = d.videoSizeBytes,
                                status = d.status,
                                youtubeVideoId = d.youtubeVideoId,
                                errorMessage = d.errorMessage,
                                approvedAtLabel = d.approvedAtLabel
                            )
                        }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, "users/$uid/uploads")
        )
    }

    fun observeActivities(userId: String): Flow<List<ActivityEntry>> = flow {
        val uid = requireUserId(userId)
        emitAll(
            userDoc(uid).collection("activities")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ActivityDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { d ->
                            ActivityEntry(
                                id = d.id,
                                title = d.title,
                                detail = d.detail,
                                section = d.section,
                                timestamp = d.timestampLabel
                            )
                        }
                }
                .guardFirestoreErrors(uid, OperationType.LIST, "users/$uid/activities")
        )
    }

    suspend fun updateWorkspaceFields(userId: String, updates: Map<String, Any>): Result<Unit> = try {
        val uid = requireUserId(userId)
        val payload = updates.toMutableMap().apply {
            put("updatedAt", FieldValue.serverTimestamp())
        }
        userDoc(uid).update(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun logActivity(userId: String, title: String, detail: String, section: String, timeLabel: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        val safeTitle = title.trim().take(200)
        if (safeTitle.isEmpty()) return Result.success(Unit)
        val ref = userDoc(uid).collection("activities").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "detail" to detail.trim().take(200),
                "section" to section.trim().ifBlank { "Home" }.take(40),
                "timestampLabel" to timeLabel.take(40),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId/activities")
        Result.failure(e)
    }

    suspend fun addTask(userId: String, title: String, category: String, priority: TaskPriority): Result<Unit> = try {
        val uid = requireUserId(userId)
        val cleanTitle = title.trim().take(200)
        require(cleanTitle.isNotEmpty()) { "Task title required" }
        val ref = userDoc(uid).collection("tasks").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "category" to category.trim().ifBlank { "General" }.take(60),
                "priority" to priority.name,
                "done" to false,
                "dueLabel" to "Today",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId/tasks")
        Result.failure(e)
    }

    suspend fun toggleTask(userId: String, taskId: String, nextDone: Boolean): Result<Unit> = try {
        val uid = requireUserId(userId)
        require(taskId.isNotBlank())
        userDoc(uid).collection("tasks").document(taskId)
            .update(mapOf("done" to nextDone, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId/tasks/$taskId")
        Result.failure(e)
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        require(taskId.isNotBlank())
        userDoc(uid).collection("tasks").document(taskId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/tasks/$taskId")
        Result.failure(e)
    }

    suspend fun addHabit(userId: String, title: String, schedule: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        val cleanTitle = title.trim().take(200)
        require(cleanTitle.isNotEmpty())
        val ref = userDoc(uid).collection("habits").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "schedule" to schedule.trim().ifBlank { "Daily" }.take(80),
                "completedToday" to false,
                "totalCheckIns" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId/habits")
        Result.failure(e)
    }

    suspend fun toggleHabit(userId: String, habit: NexoraHabit): Result<Unit> = try {
        val uid = requireUserId(userId)
        val nextCompleted = !habit.completedToday
        val nextCount = if (nextCompleted) habit.totalCheckIns + 1 else (habit.totalCheckIns - 1).coerceAtLeast(0)
        userDoc(uid).collection("habits").document(habit.id)
            .update(
                mapOf(
                    "completedToday" to nextCompleted,
                    "totalCheckIns" to nextCount.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId/habits/${habit.id}")
        Result.failure(e)
    }

    suspend fun addGoal(userId: String, title: String, area: String, target: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        val cleanTitle = title.trim().take(200)
        require(cleanTitle.isNotEmpty())
        val ref = userDoc(uid).collection("goals").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "area" to area.trim().ifBlank { "Personal" }.take(80),
                "progressPercent" to 0L,
                "targetLabel" to target.trim().take(120),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId/goals")
        Result.failure(e)
    }

    suspend fun updateGoalProgress(userId: String, goalId: String, nextProgress: Int): Result<Unit> = try {
        val uid = requireUserId(userId)
        userDoc(uid).collection("goals").document(goalId)
            .update(
                mapOf(
                    "progressPercent" to nextProgress.coerceIn(0, 100).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId/goals/$goalId")
        Result.failure(e)
    }

    suspend fun deleteGoal(userId: String, goalId: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        userDoc(uid).collection("goals").document(goalId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/goals/$goalId")
        Result.failure(e)
    }

    suspend fun addNote(userId: String, title: String, content: String, timeLabel: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        val cleanTitle = title.trim().ifBlank { "Untitled Note" }.take(200)
        val ref = userDoc(uid).collection("notes").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "content" to content.trim().take(10000),
                "updatedLabel" to timeLabel.take(40),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId/notes")
        Result.failure(e)
    }

    suspend fun deleteNote(userId: String, noteId: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        userDoc(uid).collection("notes").document(noteId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/notes/$noteId")
        Result.failure(e)
    }

    suspend fun createConversation(
        userId: String,
        title: String,
        modelLabel: String,
        languageCode: String,
        timeLabel: String
    ): Result<String> = try {
        val uid = requireUserId(userId)
        val ref = userDoc(uid).collection("conversations").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "New Conversation" }.take(120),
                "modelLabel" to modelLabel.take(100),
                "languageCode" to languageCode.take(12),
                "updatedLabel" to timeLabel.take(40),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId/conversations")
        Result.failure(e)
    }

    suspend fun renameConversation(userId: String, conversationId: String, title: String, timeLabel: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        val clean = title.trim().take(120)
        require(clean.isNotEmpty())
        userDoc(uid).collection("conversations").document(conversationId)
            .update(
                mapOf(
                    "title" to clean,
                    "updatedLabel" to timeLabel.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId/conversations/$conversationId")
        Result.failure(e)
    }

    suspend fun deleteConversation(userId: String, conversationId: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        val convoRef = userDoc(uid).collection("conversations").document(conversationId)
        val messages = convoRef.collection("messages").get().await()
        val batch = db.batch()
        messages.documents.forEach { batch.delete(it.reference) }
        batch.delete(convoRef)
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/conversations/$conversationId")
        Result.failure(e)
    }

    suspend fun appendPromptDraft(
        userId: String,
        conversationId: String?,
        promptText: String,
        noticeText: String,
        modelLabel: String,
        languageCode: String,
        timeLabel: String,
        shouldUpdateTitle: Boolean,
        replyRole: String = "system_notice"
    ): Result<String> = try {
        val uid = requireUserId(userId)
        val convoRef = if (conversationId.isNullOrBlank()) {
            userDoc(uid).collection("conversations").document()
        } else {
            userDoc(uid).collection("conversations").document(conversationId)
        }

        val batch = db.batch()
        if (conversationId.isNullOrBlank()) {
            batch.set(
                convoRef,
                mapOf(
                    "userId" to uid,
                    "title" to promptText.take(28).ifBlank { "New Conversation" },
                    "modelLabel" to modelLabel.take(100),
                    "languageCode" to languageCode.take(12),
                    "updatedLabel" to timeLabel.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            val updates = mutableMapOf<String, Any>(
                "updatedLabel" to timeLabel.take(40),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (shouldUpdateTitle) {
                updates["title"] = promptText.take(28).ifBlank { "New Conversation" }
            }
            batch.update(convoRef, updates)
        }

        val userMsgRef = convoRef.collection("messages").document()
        batch.set(
            userMsgRef,
            mapOf(
                "userId" to uid,
                "role" to "user",
                "text" to promptText.take(8000),
                "timestampLabel" to timeLabel.take(40),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )

        val safeReplyRole = if (replyRole == "assistant") "assistant" else "system_notice"
        val noticeRef = convoRef.collection("messages").document()
        batch.set(
            noticeRef,
            mapOf(
                "userId" to uid,
                "role" to safeReplyRole,
                "text" to noticeText.take(15000),
                "timestampLabel" to timeLabel.take(40),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )

        batch.commit().await()
        Result.success(convoRef.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/conversations")
        Result.failure(e)
    }

    suspend fun addTimetableSlot(userId: String, day: String, time: String, subject: String, focus: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        val ref = userDoc(uid).collection("timetable").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "day" to day.trim().ifBlank { "Mon" }.take(30),
                "time" to time.trim().take(40),
                "subject" to subject.trim().take(80),
                "focus" to focus.trim().take(140),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId/timetable")
        Result.failure(e)
    }

    suspend fun deleteTimetableSlot(userId: String, slotId: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        userDoc(uid).collection("timetable").document(slotId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/timetable/$slotId")
        Result.failure(e)
    }

    suspend fun addCreatorIdea(
        userId: String,
        title: String,
        format: String,
        plannedDay: String,
        notes: String = ""
    ): Result<Unit> = try {
        val uid = requireUserId(userId)
        val ref = userDoc(uid).collection("ideas").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "title" to title.trim().take(200),
                "format" to format.take(40),
                "plannedDay" to plannedDay.trim().ifBlank { "This week" }.take(40),
                "status" to "Idea",
                "notes" to notes.trim().take(1000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId/ideas")
        Result.failure(e)
    }

    suspend fun updateIdeaStatus(userId: String, ideaId: String, status: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        userDoc(uid).collection("ideas").document(ideaId)
            .update(mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId/ideas/$ideaId")
        Result.failure(e)
    }

    suspend fun updateCreatorIdea(
        userId: String,
        ideaId: String,
        title: String,
        format: String,
        plannedDay: String,
        status: String,
        notes: String
    ): Result<Unit> = try {
        val uid = requireUserId(userId)
        val cleanTitle = title.trim().take(200)
        require(cleanTitle.isNotEmpty())
        userDoc(uid).collection("ideas").document(ideaId)
            .update(
                mapOf(
                    "title" to cleanTitle,
                    "format" to format.take(40),
                    "plannedDay" to plannedDay.trim().ifBlank { "This week" }.take(40),
                    "status" to status,
                    "notes" to notes.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId/ideas/$ideaId")
        Result.failure(e)
    }

    suspend fun deleteCreatorIdea(userId: String, ideaId: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        userDoc(uid).collection("ideas").document(ideaId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/ideas/$ideaId")
        Result.failure(e)
    }

    suspend fun saveCreatorScript(
        userId: String,
        scriptId: String?,
        title: String,
        format: String,
        hook: String,
        body: String,
        description: String,
        hashtags: String,
        timeLabel: String,
        thumbnailConcept: String = ""
    ): Result<Unit> = try {
        val uid = requireUserId(userId)
        val cleanTitle = title.trim().take(200)
        require(cleanTitle.isNotEmpty())
        if (scriptId == null) {
            val ref = userDoc(uid).collection("scripts").document()
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "format" to format.take(40),
                    "hook" to hook.trim().take(1000),
                    "body" to body.trim().take(15000),
                    "description" to description.trim().take(3000),
                    "hashtags" to hashtags.trim().take(500),
                    "thumbnailConcept" to thumbnailConcept.trim().take(1000),
                    "updatedLabel" to timeLabel.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            userDoc(uid).collection("scripts").document(scriptId)
                .update(
                    mapOf(
                        "title" to cleanTitle,
                        "format" to format.take(40),
                        "hook" to hook.trim().take(1000),
                        "body" to body.trim().take(15000),
                        "description" to description.trim().take(3000),
                        "hashtags" to hashtags.trim().take(500),
                        "thumbnailConcept" to thumbnailConcept.trim().take(1000),
                        "updatedLabel" to timeLabel.take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/scripts")
        Result.failure(e)
    }

    suspend fun deleteCreatorScript(userId: String, scriptId: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        userDoc(uid).collection("scripts").document(scriptId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/scripts/$scriptId")
        Result.failure(e)
    }

    suspend fun createUploadRecord(
        userId: String,
        title: String,
        description: String,
        tags: String,
        privacyStatus: String,
        madeForKids: Boolean,
        channelId: String,
        channelTitle: String,
        videoDisplayName: String,
        videoSizeBytes: Long,
        approvedAtLabel: String
    ): Result<String> = try {
        val uid = requireUserId(userId)
        val cleanTitle = title.trim().take(100)
        require(cleanTitle.isNotEmpty()) { "Video title is required" }
        val cleanPrivacy = if (privacyStatus in setOf("private", "unlisted", "public")) privacyStatus else "private"
        val cleanName = videoDisplayName.trim().ifBlank { "video.mp4" }.take(200)
        val ref = userDoc(uid).collection("uploads").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "description" to description.trim().take(5000),
                "tags" to tags.trim().take(500),
                "privacyStatus" to cleanPrivacy,
                "madeForKids" to madeForKids,
                "channelId" to channelId.trim().take(100),
                "channelTitle" to channelTitle.trim().take(120),
                "videoDisplayName" to cleanName,
                "videoSizeBytes" to videoSizeBytes.coerceAtLeast(0L),
                "status" to "UPLOADING",
                "youtubeVideoId" to "",
                "errorMessage" to "",
                "approvedAtLabel" to approvedAtLabel.take(40),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId/uploads")
        Result.failure(e)
    }

    suspend fun updateUploadStatus(
        userId: String,
        uploadId: String,
        status: String,
        youtubeVideoId: String = "",
        errorMessage: String = ""
    ): Result<Unit> = try {
        val uid = requireUserId(userId)
        val safeStatus = if (status in setOf("APPROVED", "UPLOADING", "UPLOADED", "FAILED")) status else "FAILED"
        userDoc(uid).collection("uploads").document(uploadId)
            .update(
                mapOf(
                    "status" to safeStatus,
                    "youtubeVideoId" to youtubeVideoId.trim().take(64),
                    "errorMessage" to errorMessage.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId/uploads/$uploadId")
        Result.failure(e)
    }

    suspend fun deleteUploadRecord(userId: String, uploadId: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        userDoc(uid).collection("uploads").document(uploadId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/uploads/$uploadId")
        Result.failure(e)
    }

    suspend fun resetUserWorkspaceData(userId: String, displayName: String, email: String): Result<Unit> = try {
        val uid = requireUserId(userId)
        val ref = userDoc(uid)
        val subcollections = listOf("tasks", "habits", "goals", "notes", "timetable", "scripts", "ideas", "uploads", "activities")
        for (sub in subcollections) {
            val snap = ref.collection(sub).get().await()
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
        val convos = ref.collection("conversations").get().await()
        for (c in convos.documents) {
            val msgs = c.reference.collection("messages").get().await()
            val batch = db.batch()
            msgs.documents.forEach { batch.delete(it.reference) }
            batch.delete(c.reference)
            batch.commit().await()
        }
        ref.update(
            mapOf(
                "displayName" to displayName.ifBlank { "Explorer" }.take(60),
                "email" to email.take(160),
                "completedChapterIds" to emptyList<String>(),
                "selectedClassLevel" to 10L,
                "selectedSubject" to "Mathematics",
                "devCodeHtml" to DEFAULT_DEV_CODE,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId")
        Result.failure(e)
    }
}
