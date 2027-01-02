package com.example.data

import android.content.Context
import com.google.firebase.FirebaseApp
import org.json.JSONArray
import org.json.JSONObject

/**
 * Device-local persistence for workspace state and per-provider AI credentials.
 * API keys and personal tokens stay strictly on-device in MODE_PRIVATE SharedPreferences.
 */
class NexoraLocalStore(private val context: Context) {

    private val prefs = context.getSharedPreferences("nexora_ai_stage1_store", Context.MODE_PRIVATE)
    private val secretsPrefs = context.getSharedPreferences("nexora_ai_provider_creds", Context.MODE_PRIVATE)

    fun loadProviderConfigs(): Map<AiProviderOption, AiProviderConfig> {
        val raw = secretsPrefs.getString("provider_configs_json", null)
        val parsed = mutableMapOf<AiProviderOption, AiProviderConfig>()
        if (!raw.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(raw)
                AiProviderOption.entries.forEach { option ->
                    val entry = obj.optJSONObject(option.id)
                    if (entry != null) {
                        val lastOk = if (entry.has("lastTestedOk") && !entry.isNull("lastTestedOk")) {
                            entry.optBoolean("lastTestedOk")
                        } else null
                        parsed[option] = AiProviderConfig(
                            apiKey = entry.optString("apiKey", ""),
                            baseUrl = entry.optString("baseUrl", option.defaultBaseUrl),
                            modelName = entry.optString("modelName", option.defaultModel),
                            lastTestMessage = entry.optString("lastTestMessage", ""),
                            lastTestedOk = lastOk
                        )
                    }
                }
            }
        }
        AiProviderOption.entries.forEach { option ->
            if (!parsed.containsKey(option)) {
                parsed[option] = AiProviderConfig(
                    baseUrl = option.defaultBaseUrl,
                    modelName = option.defaultModel
                )
            }
        }
        return parsed
    }

    fun saveProviderConfig(option: AiProviderOption, config: AiProviderConfig): Map<AiProviderOption, AiProviderConfig> {
        val current = loadProviderConfigs().toMutableMap()
        val prev = current[option]
        val cleanKey = config.apiKey.trim()
        val cleanUrl = config.baseUrl.trim()
        val cleanModel = config.modelName.trim().ifBlank { option.defaultModel }
        val credentialsChanged = prev == null ||
            prev.apiKey != cleanKey ||
            prev.baseUrl != cleanUrl ||
            prev.modelName != cleanModel
        // Clear stale verification if credentials, URL, or model changed
        val resolvedOk = if (credentialsChanged && config.lastTestedOk == prev?.lastTestedOk) null else config.lastTestedOk
        val resolvedMsg = if (credentialsChanged && config.lastTestMessage == prev?.lastTestMessage) "" else config.lastTestMessage
        current[option] = config.copy(
            apiKey = cleanKey,
            baseUrl = cleanUrl,
            modelName = cleanModel,
            lastTestedOk = resolvedOk,
            lastTestMessage = resolvedMsg
        )
        val root = JSONObject()
        current.forEach { (opt, cfg) ->
            root.put(opt.id, JSONObject().apply {
                put("apiKey", cfg.apiKey)
                put("baseUrl", cfg.baseUrl)
                put("modelName", cfg.modelName)
                put("lastTestMessage", cfg.lastTestMessage)
                if (cfg.lastTestedOk != null) {
                    put("lastTestedOk", cfg.lastTestedOk)
                }
            })
        }
        secretsPrefs.edit().putString("provider_configs_json", root.toString()).commit()
        return current
    }

    fun loadYouTubeApiKey(): String = secretsPrefs.getString("yt_api_key", "") ?: ""
    fun loadYouTubeChannelQuery(): String = secretsPrefs.getString("yt_channel_query", "") ?: ""

    fun saveYouTubeQuickConfig(apiKey: String, channelQuery: String) {
        secretsPrefs.edit()
            .putString("yt_api_key", apiKey.trim())
            .putString("yt_channel_query", channelQuery.trim())
            .commit()
    }

    /**
     * Persists verified public channel metadata only (NEVER stores OAuth access tokens).
     */
    fun saveVerifiedYouTubeChannel(channel: YouTubeChannelInfo?) {
        if (channel == null || channel.canUpload) {
            // Do not persist OAuth upload sessions; tokens remain in memory only.
            if (channel == null) {
                prefs.edit().remove("yt_verified_channel_json").commit()
            }
            return
        }
        val obj = JSONObject().apply {
            put("channelId", channel.channelId)
            put("title", channel.title)
            put("handle", channel.handle)
            put("thumbnailUrl", channel.thumbnailUrl)
            if (channel.subscriberCount != null) put("subscriberCount", channel.subscriberCount)
            if (channel.videoCount != null) put("videoCount", channel.videoCount)
            put("connectionMode", channel.connectionMode)
        }
        prefs.edit().putString("yt_verified_channel_json", obj.toString()).commit()
    }

    fun loadVerifiedYouTubeChannel(): YouTubeChannelInfo? {
        val raw = prefs.getString("yt_verified_channel_json", null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val id = o.optString("channelId")
            if (id.isBlank()) return@runCatching null
            YouTubeChannelInfo(
                channelId = id,
                title = o.optString("title", "YouTube Channel"),
                handle = o.optString("handle", ""),
                thumbnailUrl = o.optString("thumbnailUrl", ""),
                subscriberCount = o.optString("subscriberCount").takeIf { it.isNotBlank() },
                videoCount = o.optString("videoCount").takeIf { it.isNotBlank() },
                canUpload = false,
                connectionMode = o.optString("connectionMode", "API Key (Read-Only)")
            )
        }.getOrNull()
    }

    fun loadState(): NexoraUiState {
        val hasFirebase = FirebaseApp.getApps(context).isNotEmpty()
        val isDark = prefs.getBoolean("is_dark_theme", true)
        val reducedMotion = prefs.getBoolean("reduced_motion", false)
        val langName = prefs.getString("language", AppLanguage.ENGLISH.name) ?: AppLanguage.ENGLISH.name
        val language = AppLanguage.entries.firstOrNull { it.name == langName } ?: AppLanguage.ENGLISH
        val notifications = prefs.getBoolean("notifications", true)

        val defaultProvider = if (hasFirebase) AiProviderOption.GEMINI_AI_LOGIC else AiProviderOption.GEMINI_API_KEY
        val savedProviderId = prefs.getString("ai_provider", null)
        val provider = when {
            savedProviderId == null -> defaultProvider
            savedProviderId == AiProviderOption.NONE.id && hasFirebase && !prefs.getBoolean("explicit_ai_off", false) ->
                AiProviderOption.GEMINI_AI_LOGIC
            else -> AiProviderOption.entries.firstOrNull { it.id == savedProviderId } ?: defaultProvider
        }
        val configs = loadProviderConfigs()
        val activeCfg = configs[provider]
        val defaultModel = activeCfg?.modelName?.ifBlank { provider.defaultModel } ?: provider.defaultModel
        val modelLabel = prefs.getString("model_label", null)?.takeIf {
            it.isNotBlank() && !it.contains("Stage 4", ignoreCase = true)
        } ?: defaultModel
        val endpoint = prefs.getString("local_endpoint", "") ?: activeCfg?.baseUrl.orEmpty()
        val selectedClass = prefs.getInt("selected_class", 10)
        val selectedSubject = prefs.getString("selected_subject", "Mathematics") ?: "Mathematics"
        val aspectRatio = prefs.getString("aspect_ratio", "16:9") ?: "16:9"
        val devCode = prefs.getString("dev_code", DEFAULT_DEV_CODE) ?: DEFAULT_DEV_CODE
        val profile = UserProfile(
            displayName = prefs.getString("profile_name", "Explorer") ?: "Explorer",
            email = prefs.getString("profile_email", "Local workspace") ?: "Local workspace",
            roleLabel = prefs.getString("profile_role", "Student · Creator · Builder")
                ?: "Student · Creator · Builder"
        )

        val completedSet = prefs.getStringSet("completed_chapters", emptySet())?.toSet() ?: emptySet()
        val tasks = loadTasks()
        val habits = loadHabits()
        val goals = loadGoals()
        val notes = loadNotes()
        val conversations = loadConversations()
        val scripts = loadScripts()
        val ideas = loadIdeas()
        val timetable = loadTimetable()
        val activity = loadActivity()
        val gallery = loadGallery()

        val savedYtChannel = loadVerifiedYouTubeChannel()
        return NexoraUiState(
            showSplash = true,
            isDarkTheme = isDark,
            reducedMotionEnabled = reducedMotion,
            language = language,
            notificationsEnabled = notifications,
            aiProvider = provider,
            selectedModelLabel = modelLabel,
            localEndpointUrl = endpoint,
            providerConfigs = configs,
            profile = profile,
            tasks = tasks,
            habits = habits,
            goals = goals,
            notes = notes,
            conversations = conversations,
            activeConversationId = conversations.firstOrNull()?.id,
            selectedClassLevel = selectedClass,
            selectedSubject = selectedSubject,
            completedChapterIds = completedSet,
            timetableSlots = timetable,
            creatorScripts = scripts,
            creatorIdeas = ideas,
            youtubeChannel = savedYtChannel,
            isYouTubeConnected = savedYtChannel != null,
            youtubeApiKeySaved = loadYouTubeApiKey(),
            youtubeChannelQuerySaved = loadYouTubeChannelQuery(),
            creativeGallery = gallery,
            selectedAspectRatio = aspectRatio,
            devCodeHtml = devCode,
            activityLog = activity
        )
    }

    fun saveState(state: NexoraUiState) {
        prefs.edit()
            .putBoolean("is_dark_theme", state.isDarkTheme)
            .putBoolean("reduced_motion", state.reducedMotionEnabled)
            .putString("language", state.language.name)
            .putBoolean("notifications", state.notificationsEnabled)
            .putString("ai_provider", state.aiProvider.id)
            .putBoolean("explicit_ai_off", state.aiProvider == AiProviderOption.NONE)
            .putString("model_label", state.selectedModelLabel)
            .putString("local_endpoint", state.localEndpointUrl)
            .putInt("selected_class", state.selectedClassLevel)
            .putString("selected_subject", state.selectedSubject)
            .putString("aspect_ratio", state.selectedAspectRatio)
            .putString("dev_code", state.devCodeHtml)
            .putString("profile_name", state.profile.displayName)
            .putString("profile_email", state.profile.email)
            .putString("profile_role", state.profile.roleLabel)
            .putStringSet("completed_chapters", state.completedChapterIds)
            .putString("tasks_json", encodeTasks(state.tasks))
            .putString("habits_json", encodeHabits(state.habits))
            .putString("goals_json", encodeGoals(state.goals))
            .putString("notes_json", encodeNotes(state.notes))
            .putString("conversations_json", encodeConversations(state.conversations))
            .putString("scripts_json", encodeScripts(state.creatorScripts))
            .putString("ideas_json", encodeIdeas(state.creatorIdeas))
            .putString("timetable_json", encodeTimetable(state.timetableSlots))
            .putString("activity_json", encodeActivity(state.activityLog))
            .putString("gallery_json", encodeGallery(state.creativeGallery))
            .commit()
    }

    fun clearAll() {
        prefs.edit().clear().commit()
        secretsPrefs.edit().clear().commit()
    }

    fun exportAsJson(state: NexoraUiState): String {
        val root = JSONObject()
        root.put("app", "NEXORA AI")
        root.put("stage", "Stage 1 - Local Workspace")
        root.put("theme", if (state.isDarkTheme) "dark" else "light")
        root.put("language", state.language.shortCode)
        root.put("profileName", state.profile.displayName)
        root.put("completedChaptersCount", state.completedChapterIds.size)
        root.put("tasks", JSONArray(encodeTasks(state.tasks)))
        root.put("notes", JSONArray(encodeNotes(state.notes)))
        root.put("habits", JSONArray(encodeHabits(state.habits)))
        root.put("goals", JSONArray(encodeGoals(state.goals)))
        root.put("scripts", JSONArray(encodeScripts(state.creatorScripts)))
        root.put("ideas", JSONArray(encodeIdeas(state.creatorIdeas)))
        root.put("conversations", JSONArray(encodeConversations(state.conversations)))
        return root.toString(2)
    }

    private fun loadTasks(): List<NexoraTask> {
        val raw = prefs.getString("tasks_json", null) ?: return defaultTasks()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                NexoraTask(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    category = o.optString("category", "General"),
                    priority = TaskPriority.entries.firstOrNull { it.name == o.optString("priority") }
                        ?: TaskPriority.MEDIUM,
                    isDone = o.optBoolean("isDone", false),
                    dueLabel = o.optString("dueLabel", "Today")
                )
            }
        }.getOrElse { defaultTasks() }
    }

    private fun loadHabits(): List<NexoraHabit> {
        val raw = prefs.getString("habits_json", null) ?: return defaultHabits()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                NexoraHabit(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    schedule = o.optString("schedule", "Daily"),
                    completedToday = o.optBoolean("completedToday", false),
                    totalCheckIns = o.optInt("totalCheckIns", 0)
                )
            }
        }.getOrElse { defaultHabits() }
    }

    private fun loadGoals(): List<NexoraGoal> {
        val raw = prefs.getString("goals_json", null) ?: return defaultGoals()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                NexoraGoal(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    area = o.optString("area", "Personal"),
                    progressPercent = o.optInt("progressPercent", 0),
                    targetLabel = o.optString("targetLabel", "")
                )
            }
        }.getOrElse { defaultGoals() }
    }

    private fun loadNotes(): List<NexoraNote> {
        val raw = prefs.getString("notes_json", null) ?: return defaultNotes()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                NexoraNote(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    content = o.getString("content"),
                    updatedAt = o.optString("updatedAt", "Local")
                )
            }
        }.getOrElse { defaultNotes() }
    }

    private fun loadConversations(): List<ChatConversation> {
        val raw = prefs.getString("conversations_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val msgArr = o.optJSONArray("messages") ?: JSONArray()
                val msgs = List(msgArr.length()) { j ->
                    val m = msgArr.getJSONObject(j)
                    ChatMessage(
                        id = m.getString("id"),
                        role = m.getString("role"),
                        text = m.getString("text"),
                        timestamp = m.optString("timestamp", "")
                    )
                }
                ChatConversation(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    modelLabel = o.optString("modelLabel", "Unconfigured"),
                    languageCode = o.optString("languageCode", "EN"),
                    updatedAt = o.optString("updatedAt", ""),
                    messages = msgs
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun loadScripts(): List<CreatorScript> {
        val raw = prefs.getString("scripts_json", null) ?: return defaultScripts()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                CreatorScript(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    format = o.optString("format", "Long Video"),
                    hook = o.optString("hook", ""),
                    body = o.optString("body", ""),
                    description = o.optString("description", ""),
                    hashtags = o.optString("hashtags", ""),
                    updatedAt = o.optString("updatedAt", "Local draft"),
                    thumbnailConcept = o.optString("thumbnailConcept", "")
                )
            }
        }.getOrElse { defaultScripts() }
    }

    private fun loadIdeas(): List<CreatorIdea> {
        val raw = prefs.getString("ideas_json", null) ?: return defaultIdeas()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                CreatorIdea(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    format = o.optString("format", "Short"),
                    plannedDay = o.optString("plannedDay", "This week"),
                    status = o.optString("status", "Idea"),
                    notes = o.optString("notes", "")
                )
            }
        }.getOrElse { defaultIdeas() }
    }

    private fun loadTimetable(): List<TimetableSlot> {
        val raw = prefs.getString("timetable_json", null) ?: return defaultTimetable()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                TimetableSlot(
                    id = o.getString("id"),
                    day = o.getString("day"),
                    time = o.getString("time"),
                    subject = o.getString("subject"),
                    focus = o.optString("focus", "")
                )
            }
        }.getOrElse { defaultTimetable() }
    }

    private fun loadActivity(): List<ActivityEntry> {
        val raw = prefs.getString("activity_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                ActivityEntry(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    detail = o.optString("detail", ""),
                    section = o.optString("section", "Home"),
                    timestamp = o.optString("timestamp", "")
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun loadGallery(): List<CreativeAssetRef> {
        val raw = prefs.getString("gallery_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                CreativeAssetRef(
                    id = o.getString("id"),
                    uriString = o.getString("uriString"),
                    label = o.optString("label", "Uploaded image"),
                    aspectRatio = o.optString("aspectRatio", "1:1")
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun encodeTasks(list: List<NexoraTask>) = JSONArray().apply {
        list.forEach {
            put(JSONObject().apply {
                put("id", it.id); put("title", it.title); put("category", it.category)
                put("priority", it.priority.name); put("isDone", it.isDone); put("dueLabel", it.dueLabel)
            })
        }
    }.toString()

    private fun encodeHabits(list: List<NexoraHabit>) = JSONArray().apply {
        list.forEach {
            put(JSONObject().apply {
                put("id", it.id); put("title", it.title); put("schedule", it.schedule)
                put("completedToday", it.completedToday); put("totalCheckIns", it.totalCheckIns)
            })
        }
    }.toString()

    private fun encodeGoals(list: List<NexoraGoal>) = JSONArray().apply {
        list.forEach {
            put(JSONObject().apply {
                put("id", it.id); put("title", it.title); put("area", it.area)
                put("progressPercent", it.progressPercent); put("targetLabel", it.targetLabel)
            })
        }
    }.toString()

    private fun encodeNotes(list: List<NexoraNote>) = JSONArray().apply {
        list.forEach {
            put(JSONObject().apply {
                put("id", it.id); put("title", it.title); put("content", it.content); put("updatedAt", it.updatedAt)
            })
        }
    }.toString()

    private fun encodeConversations(list: List<ChatConversation>) = JSONArray().apply {
        list.forEach { c ->
            put(JSONObject().apply {
                put("id", c.id); put("title", c.title); put("modelLabel", c.modelLabel)
                put("languageCode", c.languageCode); put("updatedAt", c.updatedAt)
                put("messages", JSONArray().apply {
                    c.messages.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id); put("role", m.role); put("text", m.text); put("timestamp", m.timestamp)
                        })
                    }
                })
            })
        }
    }.toString()

    private fun encodeScripts(list: List<CreatorScript>) = JSONArray().apply {
        list.forEach {
            put(JSONObject().apply {
                put("id", it.id); put("title", it.title); put("format", it.format)
                put("hook", it.hook); put("body", it.body); put("description", it.description)
                put("hashtags", it.hashtags); put("updatedAt", it.updatedAt)
                put("thumbnailConcept", it.thumbnailConcept)
            })
        }
    }.toString()

    private fun encodeIdeas(list: List<CreatorIdea>) = JSONArray().apply {
        list.forEach {
            put(JSONObject().apply {
                put("id", it.id); put("title", it.title); put("format", it.format)
                put("plannedDay", it.plannedDay); put("status", it.status)
                put("notes", it.notes)
            })
        }
    }.toString()

    private fun encodeTimetable(list: List<TimetableSlot>) = JSONArray().apply {
        list.forEach {
            put(JSONObject().apply {
                put("id", it.id); put("day", it.day); put("time", it.time)
                put("subject", it.subject); put("focus", it.focus)
            })
        }
    }.toString()

    private fun encodeActivity(list: List<ActivityEntry>) = JSONArray().apply {
        list.forEach {
            put(JSONObject().apply {
                put("id", it.id); put("title", it.title); put("detail", it.detail)
                put("section", it.section); put("timestamp", it.timestamp)
            })
        }
    }.toString()

    private fun encodeGallery(list: List<CreativeAssetRef>) = JSONArray().apply {
        list.forEach {
            put(JSONObject().apply {
                put("id", it.id); put("uriString", it.uriString)
                put("label", it.label); put("aspectRatio", it.aspectRatio)
            })
        }
    }.toString()

    companion object {
        private fun defaultTasks() = listOf(
            NexoraTask("t1", "Review CBSE Class 10 Quadratic Equations outline", "Study", TaskPriority.HIGH, false, "Today"),
            NexoraTask("t2", "Draft hook for next YouTube Short", "Creator", TaskPriority.MEDIUM, false, "Today"),
            NexoraTask("t3", "Customize NEXORA theme & language in Settings", "Setup", TaskPriority.LOW, false, "Today")
        )

        private fun defaultHabits() = listOf(
            NexoraHabit("h1", "30-minute focused revision block", "Daily · Evening", false, 0),
            NexoraHabit("h2", "Write one video or project idea", "Daily · Morning", false, 0)
        )

        private fun defaultGoals() = listOf(
            NexoraGoal("g1", "Finish core revision chapters", "Study Master", 0, "Track via chapter toggles"),
            NexoraGoal("g2", "Build first creator script backlog", "Creator Studio", 0, "3 ready drafts")
        )

        private fun defaultNotes() = listOf(
            NexoraNote(
                "n1",
                "Welcome to NEXORA AI (Stage 1)",
                "This local workspace runs offline with real navigation, saved notes, tasks, scripts, and CBSE study outlines. Cloud Auth, Firestore sync, YouTube OAuth, and live AI providers are planned for Stages 2–4.",
                "Local template"
            )
        )

        private fun defaultScripts() = listOf(
            CreatorScript(
                id = "s1",
                title = "How to Plan a 60-Second Explainer Short",
                format = "Short",
                hook = "Start with the single surprising question viewers want answered.",
                body = "0-3s: Strong visual hook\n3-20s: Core concept in simple language\n20-45s: One concrete example\n45-60s: Clear recap and next step",
                description = "A structured template for crisp educational Shorts.",
                hashtags = "#Shorts #Learning #CreatorWorkflow",
                updatedAt = "Starter template"
            )
        )

        private fun defaultIdeas() = listOf(
            CreatorIdea("i1", "3 Study Habits That Actually Stick", "Short", "Mon", "Idea"),
            CreatorIdea("i2", "Building Your First HTML Card Layout", "Long Video", "Thu", "Scripting")
        )

        private fun defaultTimetable() = listOf(
            TimetableSlot("tt1", "Mon", "17:00 – 17:45", "Mathematics", "Quadratic Equations practice"),
            TimetableSlot("tt2", "Tue", "17:00 – 17:45", "Science", "Electricity numericals"),
            TimetableSlot("tt3", "Wed", "17:00 – 17:45", "English", "Formal writing drill"),
            TimetableSlot("tt4", "Thu", "17:00 – 17:45", "Social Science", "Concept mind map")
        )
    }
}
