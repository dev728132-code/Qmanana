package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.data.AiAttachment
import com.example.data.AiProviderConfig
import com.example.data.AiProviderOption
import com.example.data.AppLanguage
import com.example.data.ChatMessage
import com.example.data.CreatorIdea
import com.example.data.CreatorScript
import com.example.data.StudyFlashcard
import com.example.data.StudyQuizQuestion
import com.example.data.TaskPriority
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

data class AutomationPlanResult(
    val summary: String,
    val tasks: List<PlannedTask>,
    val habits: List<PlannedHabit>,
    val notes: List<PlannedNote>,
    val timetableSlots: List<PlannedSlot>,
    val creatorIdeas: List<PlannedIdea>,
    val creatorScripts: List<CreatorScript>
) {
    data class PlannedTask(val title: String, val category: String, val priority: TaskPriority)
    data class PlannedHabit(val title: String, val schedule: String)
    data class PlannedNote(val title: String, val content: String)
    data class PlannedSlot(val day: String, val time: String, val subject: String, val focus: String)
    data class PlannedIdea(val title: String, val format: String, val plannedDay: String, val notes: String)
}

private data class LoadedAttachment(
    val meta: AiAttachment,
    val bitmap: Bitmap? = null,
    val jpegBytes: ByteArray? = null,
    val rawBytes: ByteArray? = null,
    val textExtract: String? = null
)

class NexoraAiService(private val context: Context) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    // -------------------------------------------------------------------------
    // Attachment Inspection & Loading (Zero broad storage permissions)
    // -------------------------------------------------------------------------

    suspend fun inspectAttachment(uri: Uri, forceImage: Boolean = false): AiAttachment =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val detectedMime = resolver.getType(uri) ?: if (forceImage) "image/jpeg" else "application/octet-stream"
            val isImage = forceImage || detectedMime.startsWith("image/")
            var displayName = if (isImage) "image.jpg" else "document"
            var sizeBytes = 0L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: displayName
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                        }
                    }
                }
            if (sizeBytes <= 0L) {
                sizeBytes = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length.coerceAtLeast(0L) } ?: 0L
            }

            AiAttachment(
                id = UUID.randomUUID().toString().take(8),
                displayName = displayName.take(120),
                mimeType = detectedMime,
                sizeBytes = sizeBytes,
                isImage = isImage,
                uriString = uri.toString()
            )
        }

    private suspend fun loadAttachments(attachments: List<AiAttachment>): List<LoadedAttachment> =
        withContext(Dispatchers.IO) {
            attachments.mapNotNull { att ->
                runCatching {
                    val uri = Uri.parse(att.uriString)
                    val resolver = context.contentResolver
                    if (att.isImage) {
                        val original = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                            ?: return@runCatching null
                        val scaled = scaleBitmapDown(original, 1280)
                        val out = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
                        LoadedAttachment(meta = att, bitmap = scaled, jpegBytes = out.toByteArray())
                    } else {
                        val bytes = resolver.openInputStream(uri)?.use { input ->
                            val buf = ByteArrayOutputStream()
                            val chunk = ByteArray(16 * 1024)
                            var total = 0
                            while (total < MAX_INLINE_FILE_BYTES) {
                                val read = input.read(chunk)
                                if (read <= 0) break
                                val toWrite = minOf(read, MAX_INLINE_FILE_BYTES - total)
                                buf.write(chunk, 0, toWrite)
                                total += toWrite
                            }
                            buf.toByteArray()
                        } ?: return@runCatching null

                        val isTextLike = att.mimeType.startsWith("text/") ||
                            att.mimeType in TEXT_MIME_TYPES ||
                            TEXT_EXTENSIONS.any { att.displayName.lowercase().endsWith(it) }

                        val textExtract = if (isTextLike) {
                            bytes.toString(Charsets.UTF_8).take(MAX_TEXT_CHARS)
                        } else null

                        LoadedAttachment(meta = att, rawBytes = bytes, textExtract = textExtract)
                    }
                }.getOrNull()
            }
        }

    private fun scaleBitmapDown(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(
            src,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    // -------------------------------------------------------------------------
    // Real Connection Tester
    // -------------------------------------------------------------------------

    suspend fun testConnection(option: AiProviderOption, config: AiProviderConfig): Result<String> =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            try {
                when (option) {
                    AiProviderOption.NONE -> {
                        Result.failure(IllegalStateException("AI is disabled. Choose an AI provider above."))
                    }
                    AiProviderOption.GEMINI_AI_LOGIC -> {
                        if (FirebaseApp.getApps(context).isEmpty()) {
                            return@withContext Result.failure(
                                IllegalStateException("Firebase is not bundled in this APK. Use Google Gemini API Key or OpenAI/OpenRouter/Groq instead.")
                            )
                        }
                        val reply = generateUnaryFirebaseAiLogic(
                            prompt = "Reply with strictly one word: OK",
                            systemPrompt = "You are a connectivity probe.",
                            history = emptyList(),
                            attachments = emptyList(),
                            jsonMode = false
                        )
                        val ms = System.currentTimeMillis() - start
                        Result.success("Built-in Gemini connected (${ms}ms): ${reply.take(40)}")
                    }
                    AiProviderOption.GEMINI_API_KEY -> {
                        val key = config.apiKey.trim()
                        if (key.isBlank()) {
                            return@withContext Result.failure(IllegalStateException("Paste your Gemini API key (AIza...) first."))
                        }
                        val model = config.modelName.ifBlank { option.defaultModel }.trim()
                        val reply = generateUnaryGeminiRest(
                            config = config.copy(apiKey = key, modelName = model),
                            prompt = "Reply with strictly one word: OK",
                            systemPrompt = "Connectivity test.",
                            history = emptyList(),
                            attachments = emptyList(),
                            jsonMode = false
                        )
                        val ms = System.currentTimeMillis() - start
                        Result.success("Gemini Key ($model) ready in ${ms}ms: ${reply.take(40)}")
                    }
                    AiProviderOption.OPENAI_COMPATIBLE -> {
                        val key = config.apiKey.trim()
                        val url = config.baseUrl.trim()
                        if (url.isBlank()) {
                            return@withContext Result.failure(IllegalStateException("Enter an API endpoint URL first."))
                        }
                        if (com.example.data.AiEndpointRules.isLoopbackUrl(url)) {
                            return@withContext Result.failure(
                                IllegalStateException("On Android, 127.0.0.1/localhost refers to this phone, not your PC. Use your PC's LAN IP (e.g. http://192.168.1.25:20128/v1) or an HTTPS cloud URL.")
                            )
                        }
                        if (key.isBlank()) {
                            return@withContext Result.failure(IllegalStateException("Paste your API key first."))
                        }
                        val model = config.modelName.ifBlank { option.defaultModel }.trim()
                        val reply = generateUnaryOpenAi(
                            config = config.copy(apiKey = key, baseUrl = url, modelName = model),
                            prompt = "Reply with strictly one word: OK",
                            systemPrompt = "Connectivity test.",
                            history = emptyList(),
                            attachments = emptyList(),
                            jsonMode = false
                        )
                        val ms = System.currentTimeMillis() - start
                        val providerLabel = com.example.data.AiEndpointRules.inferProviderName(url)
                        Result.success("$providerLabel · $model verified in ${ms}ms: ${reply.take(40)}")
                    }
                    AiProviderOption.LOCAL_OLLAMA -> {
                        val url = config.baseUrl.trim()
                        if (url.isBlank()) {
                            return@withContext Result.failure(IllegalStateException("Enter your Ollama / self-hosted LAN URL first (e.g. http://192.168.1.25:11434)."))
                        }
                        if (com.example.data.AiEndpointRules.isLoopbackUrl(url)) {
                            return@withContext Result.failure(
                                IllegalStateException("On Android, 127.0.0.1/localhost refers to this phone, not your PC. Use your PC's LAN IP (e.g. http://192.168.1.25:11434) with OLLAMA_HOST=0.0.0.0, or an HTTPS tunnel.")
                            )
                        }
                        if (com.example.data.AiEndpointRules.isDefaultPlaceholderOllamaUrl(url)) {
                            return@withContext Result.failure(
                                IllegalStateException("Replace the example IP with your actual PC LAN IP or HTTPS tunnel URL.")
                            )
                        }
                        val model = config.modelName.ifBlank { option.defaultModel }.trim()
                        val reply = generateUnaryOllama(
                            config = config.copy(baseUrl = url, modelName = model),
                            prompt = "Reply with strictly one word: OK",
                            systemPrompt = "Connectivity test.",
                            history = emptyList(),
                            attachments = emptyList()
                        )
                        val ms = System.currentTimeMillis() - start
                        Result.success("Local LAN ($model) verified in ${ms}ms: ${reply.take(40)}")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(cleanErrorMessage(e), e))
            }
        }

    // -------------------------------------------------------------------------
    // Real Streaming Chat
    // -------------------------------------------------------------------------

    fun streamChat(
        option: AiProviderOption,
        config: AiProviderConfig,
        language: AppLanguage,
        prompt: String,
        history: List<ChatMessage>,
        attachments: List<AiAttachment>
    ): Flow<String> = flow {
        val loaded = loadAttachments(attachments)
        val systemPrompt = buildChatSystemPrompt(language)

        when (option) {
            AiProviderOption.NONE -> {
                throw IllegalStateException("AI is disabled. Select Built-in Gemini or save an API key/link in Settings.")
            }
            AiProviderOption.GEMINI_AI_LOGIC -> {
                if (FirebaseApp.getApps(context).isEmpty()) {
                    throw IllegalStateException("Built-in Firebase is not included in this build. Switch to 'Google Gemini API Key' or 'OpenAI / OpenRouter / Groq / Link' in Settings.")
                }
                streamFirebaseAiLogic(prompt, systemPrompt, history, loaded).collect { emit(it) }
            }
            AiProviderOption.GEMINI_API_KEY -> {
                if (config.apiKey.isBlank()) {
                    throw IllegalStateException("Google Gemini API key is empty. Open Settings and save your key.")
                }
                streamGeminiRest(config, prompt, systemPrompt, history, loaded).collect { emit(it) }
            }
            AiProviderOption.OPENAI_COMPATIBLE -> {
                if (config.baseUrl.isBlank() || config.apiKey.isBlank()) {
                    throw IllegalStateException("API key or endpoint link is missing. Configure it in Settings.")
                }
                streamOpenAi(config, prompt, systemPrompt, history, loaded).collect { emit(it) }
            }
            AiProviderOption.LOCAL_OLLAMA -> {
                if (config.baseUrl.isBlank()) {
                    throw IllegalStateException("Self-hosted endpoint URL is empty. Enter your Ollama or tunnel URL in Settings.")
                }
                streamOllama(config, prompt, systemPrompt, history, loaded).collect { emit(it) }
            }
        }
    }.flowOn(Dispatchers.IO)

    // -------------------------------------------------------------------------
    // Real Workspace Automation (Structured JSON -> Tasks/Habits/Notes/Slots/Studio)
    // -------------------------------------------------------------------------

    suspend fun runWorkspaceAutomation(
        goal: String,
        attachments: List<AiAttachment>,
        option: AiProviderOption,
        config: AiProviderConfig,
        language: AppLanguage,
        classLevel: Int,
        subject: String
    ): Result<AutomationPlanResult> = withContext(Dispatchers.IO) {
        try {
            val loaded = loadAttachments(attachments)
            val langInstruction = languageInstruction(language)
            val systemPrompt = """
                You are NEXORA Workspace Automation Engine.
                Convert the user's goal (and any attached files/images) into real, concrete items to add directly to their NEXORA workspace.
                $langInstruction
                Active student context: Class $classLevel, Subject $subject.
                Respond ONLY with valid JSON (no markdown fences, no commentary) using this exact object structure:
                {
                  "summary": "Short 1-2 sentence summary of what was planned and added.",
                  "tasks": [{"title": "...", "category": "Study|Creator|Personal|Build", "priority": "HIGH|MEDIUM|LOW"}],
                  "habits": [{"title": "...", "schedule": "Daily · Morning|Daily · Evening"}],
                  "notes": [{"title": "...", "content": "..."}],
                  "timetableSlots": [{"day": "Mon|Tue|Wed|Thu|Fri|Sat|Sun", "time": "17:00 - 17:45", "subject": "...", "focus": "..."}],
                  "creatorIdeas": [{"title": "...", "format": "Short|Long Video", "plannedDay": "Mon|Wed|Fri", "notes": "..."}],
                  "creatorScripts": [{"title": "...", "format": "Short|Long Video", "hook": "...", "body": "...", "description": "...", "hashtags": "...", "thumbnailConcept": "..."}]
                }
                Include only relevant arrays (empty [] for categories not needed). Create concise, genuinely helpful items.
            """.trimIndent()

            val rawJson = generateJsonResponse(
                option = option,
                config = config,
                prompt = "Automate this goal into workspace items: $goal",
                systemPrompt = systemPrompt,
                attachments = loaded
            )
            val obj = extractJsonObject(rawJson)
            Result.success(parseAutomationJson(obj))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(cleanErrorMessage(e), e))
        }
    }

    // -------------------------------------------------------------------------
    // Study Master AI Actions
    // -------------------------------------------------------------------------

    suspend fun explainStudyConcept(
        topic: String,
        classLevel: Int,
        subject: String,
        language: AppLanguage,
        option: AiProviderOption,
        config: AiProviderConfig
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val system = "You are a clear, encouraging CBSE Class $classLevel $subject tutor. ${languageInstruction(language)} Explain step by step with concrete examples and formulas, without inventing fake textbook page numbers."
            val reply = generateUnary(
                option = option,
                config = config,
                prompt = "Explain clearly for Class $classLevel $subject: $topic",
                systemPrompt = system
            )
            Result.success(reply)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(cleanErrorMessage(e), e))
        }
    }

    suspend fun generateStudyQuiz(
        topic: String,
        classLevel: Int,
        subject: String,
        language: AppLanguage,
        option: AiProviderOption,
        config: AiProviderConfig
    ): Result<List<StudyQuizQuestion>> = withContext(Dispatchers.IO) {
        try {
            val focus = topic.ifBlank { "core Class $classLevel $subject concepts" }
            val system = """
                Create 4 original CBSE-aligned MCQs for Class $classLevel $subject on "$focus".
                ${languageInstruction(language)}
                Return ONLY JSON:
                {"questions":[{"question":"...","options":["A","B","C","D"],"correctIndex":0,"hint":"...","explanation":"..."}]}
            """.trimIndent()
            val raw = generateJsonResponse(option, config, "Generate 4 practice MCQs now.", system, emptyList())
            val arr = extractJsonObject(raw).optJSONArray("questions") ?: JSONArray()
            val questions = (0 until arr.length()).mapNotNull { i ->
                val q = arr.optJSONObject(i) ?: return@mapNotNull null
                val optsJson = q.optJSONArray("options") ?: return@mapNotNull null
                val opts = (0 until optsJson.length()).map { optsJson.optString(it) }.filter { it.isNotBlank() }
                if (opts.size < 2) return@mapNotNull null
                StudyQuizQuestion(
                    id = "aiq_${UUID.randomUUID().toString().take(6)}",
                    classLevel = classLevel,
                    subject = subject,
                    question = q.optString("question"),
                    options = opts,
                    correctIndex = q.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex),
                    hint = q.optString("hint", "Break the problem into smaller steps."),
                    explanation = q.optString("explanation", "")
                )
            }
            if (questions.isEmpty()) {
                Result.failure(IllegalStateException("AI returned no valid quiz questions. Try again."))
            } else {
                Result.success(questions)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(cleanErrorMessage(e), e))
        }
    }

    suspend fun generateStudyFlashcards(
        topic: String,
        classLevel: Int,
        subject: String,
        language: AppLanguage,
        option: AiProviderOption,
        config: AiProviderConfig
    ): Result<List<StudyFlashcard>> = withContext(Dispatchers.IO) {
        try {
            val focus = topic.ifBlank { "key definitions and formulas in Class $classLevel $subject" }
            val system = """
                Create 5 concise revision flashcards for Class $classLevel $subject on "$focus".
                ${languageInstruction(language)}
                Return ONLY JSON: {"cards":[{"front":"...","back":"..."}]}
            """.trimIndent()
            val raw = generateJsonResponse(option, config, "Generate 5 flashcards now.", system, emptyList())
            val arr = extractJsonObject(raw).optJSONArray("cards") ?: JSONArray()
            val cards = (0 until arr.length()).mapNotNull { i ->
                val c = arr.optJSONObject(i) ?: return@mapNotNull null
                val front = c.optString("front").trim()
                val back = c.optString("back").trim()
                if (front.isBlank() || back.isBlank()) null
                else StudyFlashcard(
                    id = "aifc_${UUID.randomUUID().toString().take(6)}",
                    classLevel = classLevel,
                    subject = subject,
                    front = front,
                    back = back
                )
            }
            if (cards.isEmpty()) Result.failure(IllegalStateException("AI returned no valid flashcards. Try again."))
            else Result.success(cards)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(cleanErrorMessage(e), e))
        }
    }

    // -------------------------------------------------------------------------
    // Creator Studio AI Actions
    // -------------------------------------------------------------------------

    suspend fun generateCreatorIdeas(
        niche: String,
        format: String,
        language: AppLanguage,
        option: AiProviderOption,
        config: AiProviderConfig
    ): Result<List<CreatorIdea>> = withContext(Dispatchers.IO) {
        try {
            val system = """
                Generate 4 engaging YouTube $format ideas for the niche/topic "$niche".
                ${languageInstruction(language)}
                Return ONLY JSON: {"ideas":[{"title":"...","format":"$format","plannedDay":"Mon|Tue|Wed|Thu|Fri|Sat|Sun","notes":"..."}]}
            """.trimIndent()
            val raw = generateJsonResponse(option, config, "Generate 4 video ideas.", system, emptyList())
            val arr = extractJsonObject(raw).optJSONArray("ideas") ?: JSONArray()
            val ideas = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val t = o.optString("title").trim()
                if (t.isBlank()) null
                else CreatorIdea(
                    id = UUID.randomUUID().toString().take(8),
                    title = t,
                    format = o.optString("format", format).ifBlank { format },
                    plannedDay = o.optString("plannedDay", "Wed"),
                    status = "Idea",
                    notes = o.optString("notes", "")
                )
            }
            if (ideas.isEmpty()) Result.failure(IllegalStateException("No ideas returned by AI."))
            else Result.success(ideas)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(cleanErrorMessage(e), e))
        }
    }

    suspend fun generateFullScript(
        topic: String,
        format: String,
        language: AppLanguage,
        option: AiProviderOption,
        config: AiProviderConfig
    ): Result<CreatorScript> = withContext(Dispatchers.IO) {
        try {
            val system = """
                Write a complete high-retention YouTube $format script for "$topic".
                ${languageInstruction(language)}
                Return ONLY JSON:
                {"title":"...","format":"$format","hook":"...","body":"...","description":"...","hashtags":"#... #...","thumbnailConcept":"..."}
            """.trimIndent()
            val raw = generateJsonResponse(option, config, "Write full script JSON now.", system, emptyList())
            val o = extractJsonObject(raw)
            val title = o.optString("title").trim().ifBlank { topic.take(90) }
            Result.success(
                CreatorScript(
                    id = UUID.randomUUID().toString().take(8),
                    title = title,
                    format = o.optString("format", format).ifBlank { format },
                    hook = o.optString("hook", ""),
                    body = o.optString("body", ""),
                    description = o.optString("description", ""),
                    hashtags = o.optString("hashtags", ""),
                    updatedAt = "AI Generated",
                    thumbnailConcept = o.optString("thumbnailConcept", "")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(cleanErrorMessage(e), e))
        }
    }

    // -------------------------------------------------------------------------
    // Developer Lab AI Action
    // -------------------------------------------------------------------------

    suspend fun assistDevCode(
        instruction: String,
        currentHtml: String,
        option: AiProviderOption,
        config: AiProviderConfig
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val system = """
                You are an expert front-end web developer.
                Given the user's request and current HTML/CSS/JS snippet, return ONLY a complete, self-contained HTML5 document ready for an Android WebView.
                Do not wrap in markdown code fences or explanations. Output pure HTML starting with <!DOCTYPE html>.
            """.trimIndent()
            val prompt = "Request: $instruction\n\nCurrent code:\n$currentHtml"
            val raw = generateUnary(option, config, prompt, system)
            val cleaned = raw
                .trim()
                .removePrefix("```html")
                .removePrefix("```HTML")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            if (cleaned.isBlank()) Result.failure(IllegalStateException("AI returned empty code."))
            else Result.success(cleaned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(cleanErrorMessage(e), e))
        }
    }

    // -------------------------------------------------------------------------
    // Creative Lab Real AI Image Generation (gemini-nano-banana-2.1 / Gemini Image API)
    // -------------------------------------------------------------------------

    suspend fun generateCreativeImage(
        prompt: String,
        aspectRatio: String,
        option: AiProviderOption,
        config: AiProviderConfig
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanPrompt = "${prompt.trim()} (Composition aspect ratio $aspectRatio, high detail, crisp visual)"
            val bitmap: Bitmap = when {
                option == AiProviderOption.GEMINI_AI_LOGIC && FirebaseApp.getApps(context).isNotEmpty() -> {
                    val model = Firebase.ai.generativeModel(
                        modelName = IMAGE_MODEL,
                        generationConfig = generationConfig {
                            responseModalities = listOf(ResponseModality.IMAGE)
                        }
                    )
                    val response = withTimeout(IMAGE_TIMEOUT_MS) {
                        model.generateContent(cleanPrompt)
                    }
                    val imgPart = response.candidates.firstOrNull()
                        ?.content?.parts?.filterIsInstance<com.google.firebase.ai.type.ImagePart>()
                        ?.firstOrNull()
                    imgPart?.image ?: throw IllegalStateException("Gemini image model did not return an image.")
                }

                option == AiProviderOption.GEMINI_API_KEY && config.apiKey.isNotBlank() -> {
                    generateImageViaGeminiRest(config, cleanPrompt)
                }

                else -> {
                    val msg = if (FirebaseApp.getApps(context).isEmpty()) {
                        "Image generation needs either Built-in Gemini (Firebase) or a Google Gemini API Key selected in Settings."
                    } else {
                        "Switch AI provider in Settings to 'Built-in Gemini' or 'Google Gemini API Key' for image generation."
                    }
                    return@withContext Result.failure(IllegalStateException(msg))
                }
            }

            val dir = File(context.filesDir, "generated_images").apply { mkdirs() }
            val file = File(dir, "nexora_gen_${UUID.randomUUID().toString().take(8)}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            Result.success(Uri.fromFile(file).toString())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(cleanErrorMessage(e), e))
        }
    }

    private fun generateImageViaGeminiRest(config: AiProviderConfig, prompt: String): Bitmap {
        val baseUrl = config.baseUrl.ifBlank { AiProviderOption.GEMINI_API_KEY.defaultBaseUrl }.trimEnd('/')
        val candidateModels = listOf("gemini-2.0-flash-exp-image-generation", "gemini-2.5-flash-image")
        var lastErr: Exception? = null
        for (model in candidateModels) {
            val url = "$baseUrl/models/$model:generateContent"
            val payload = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("responseModalities", JSONArray(listOf("IMAGE", "TEXT")))
                })
            }.toString()

            val req = Request.Builder()
                .url(url)
                .header("x-goog-api-key", config.apiKey.trim())
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    lastErr = IllegalStateException(extractRestError(resp.code, bodyStr))
                    return@use
                }
                val root = JSONObject(bodyStr)
                val parts = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        val inline = parts.optJSONObject(i)?.optJSONObject("inlineData")
                            ?: parts.optJSONObject(i)?.optJSONObject("inline_data")
                        val b64 = inline?.optString("data")
                        if (!b64.isNullOrBlank()) {
                            val decoded = Base64.decode(b64, Base64.DEFAULT)
                            val bmp = BitmapFactory.decodeByteArray(decoded, 0, decoded.size)
                            if (bmp != null) return bmp
                        }
                    }
                }
                lastErr = IllegalStateException("No image bytes returned from Gemini REST API.")
            }
        }
        throw lastErr ?: IllegalStateException("Image generation failed.")
    }

    // -------------------------------------------------------------------------
    // Internal Provider Execution: Firebase AI Logic (Primary + Failover)
    // -------------------------------------------------------------------------

    private fun buildFirebaseContentList(history: List<ChatMessage>): List<Content> =
        history
            .filter { it.role == "user" || it.role == "assistant" }
            .takeLast(14)
            .map { msg ->
                content(role = if (msg.role == "user") "user" else "model") {
                    text(msg.text)
                }
            }

    private fun buildFirebaseUserContent(prompt: String, attachments: List<LoadedAttachment>): Content =
        content(role = "user") {
            val extraText = StringBuilder()
            attachments.forEach { att ->
                when {
                    att.bitmap != null -> image(att.bitmap)
                    att.textExtract != null -> extraText.append("\n[File: ${att.meta.displayName}]\n${att.textExtract}\n")
                    att.rawBytes != null -> inlineData(att.rawBytes, att.meta.mimeType)
                }
            }
            val combined = if (extraText.isNotEmpty()) "$prompt\n$extraText" else prompt
            text(combined.ifBlank { "Analyze the attached content." })
        }

    private fun streamFirebaseAiLogic(
        prompt: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        attachments: List<LoadedAttachment>
    ): Flow<String> = flow {
        val sysContent = content { text(systemPrompt) }
        val userMsg = buildFirebaseUserContent(prompt, attachments)
        val chatHistory = buildFirebaseContentList(history)

        var emittedAny = false
        try {
            val primaryModel = Firebase.ai.generativeModel(
                modelName = PRIMARY_FIREBASE_MODEL,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                },
                systemInstruction = sysContent
            )
            val chat = primaryModel.startChat(history = chatHistory)
            withTimeout(PRIMARY_TIMEOUT_MS) {
                chat.sendMessageStream(userMsg).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) {
                        emittedAny = true
                        emit(piece)
                    }
                }
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException && !emittedAny) {
                val fallbackModel = Firebase.ai.generativeModel(
                    modelName = FALLBACK_FIREBASE_MODEL,
                    generationConfig = generationConfig {
                        thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                    },
                    systemInstruction = sysContent
                )
                val chat = fallbackModel.startChat(history = chatHistory)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    chat.sendMessageStream(userMsg).collect { chunk ->
                        val piece = chunk.text
                        if (!piece.isNullOrEmpty()) emit(piece)
                    }
                }
            } else {
                throw e
            }
        } catch (e: Exception) {
            if (!emittedAny && shouldFallbackFirebaseError(e)) {
                val fallbackModel = Firebase.ai.generativeModel(
                    modelName = FALLBACK_FIREBASE_MODEL,
                    generationConfig = generationConfig {
                        thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                    },
                    systemInstruction = sysContent
                )
                val chat = fallbackModel.startChat(history = chatHistory)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    chat.sendMessageStream(userMsg).collect { chunk ->
                        val piece = chunk.text
                        if (!piece.isNullOrEmpty()) emit(piece)
                    }
                }
            } else {
                throw e
            }
        }
    }

    private suspend fun generateUnaryFirebaseAiLogic(
        prompt: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        attachments: List<LoadedAttachment>,
        jsonMode: Boolean
    ): String {
        val sysContent = content { text(systemPrompt) }
        val userMsg = buildFirebaseUserContent(prompt, attachments)
        val contents = buildFirebaseContentList(history) + userMsg

        return try {
            val primary = Firebase.ai.generativeModel(
                modelName = PRIMARY_FIREBASE_MODEL,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                    if (jsonMode) responseMimeType = "application/json"
                },
                systemInstruction = sysContent
            )
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primary.generateContent(contents).text.orEmpty()
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                val fallback = Firebase.ai.generativeModel(
                    modelName = FALLBACK_FIREBASE_MODEL,
                    generationConfig = generationConfig {
                        thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                        if (jsonMode) responseMimeType = "application/json"
                    },
                    systemInstruction = sysContent
                )
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    fallback.generateContent(contents).text.orEmpty()
                }
            } else throw e
        } catch (e: Exception) {
            if (shouldFallbackFirebaseError(e)) {
                val fallback = Firebase.ai.generativeModel(
                    modelName = FALLBACK_FIREBASE_MODEL,
                    generationConfig = generationConfig {
                        thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                        if (jsonMode) responseMimeType = "application/json"
                    },
                    systemInstruction = sysContent
                )
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    fallback.generateContent(contents).text.orEmpty()
                }
            } else throw e
        }
    }

    private fun shouldFallbackFirebaseError(e: Exception): Boolean {
        if (e is QuotaExceededException || e is RequestTimeoutException) return true
        if (e is ServerException) {
            val msg = (e.message ?: "").lowercase()
            return "429" in msg || "503" in msg || "504" in msg || "unavailable" in msg || "timeout" in msg
        }
        return false
    }

    // -------------------------------------------------------------------------
    // Internal Provider Execution: Google Gemini Direct REST (User API Key)
    // -------------------------------------------------------------------------

    private fun buildGeminiRestBody(
        prompt: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        attachments: List<LoadedAttachment>,
        jsonMode: Boolean
    ): String {
        val contents = JSONArray()
        history.filter { it.role == "user" || it.role == "assistant" }.takeLast(14).forEach { msg ->
            contents.put(JSONObject().apply {
                put("role", if (msg.role == "user") "user" else "model")
                put("parts", JSONArray().apply {
                    put(JSONObject().apply { put("text", msg.text) })
                })
            })
        }

        val userParts = JSONArray()
        val extraText = StringBuilder()
        attachments.forEach { att ->
            when {
                att.jpegBytes != null -> {
                    userParts.put(JSONObject().apply {
                        put("inline_data", JSONObject().apply {
                            put("mime_type", "image/jpeg")
                            put("data", Base64.encodeToString(att.jpegBytes, Base64.NO_WRAP))
                        })
                    })
                }
                att.textExtract != null -> {
                    extraText.append("\n[File: ${att.meta.displayName}]\n${att.textExtract}\n")
                }
                att.rawBytes != null -> {
                    userParts.put(JSONObject().apply {
                        put("inline_data", JSONObject().apply {
                            put("mime_type", att.meta.mimeType)
                            put("data", Base64.encodeToString(att.rawBytes, Base64.NO_WRAP))
                        })
                    })
                }
            }
        }
        val combinedText = if (extraText.isNotEmpty()) "$prompt\n$extraText" else prompt
        userParts.put(JSONObject().apply {
            put("text", combinedText.ifBlank { "Analyze the attached content." })
        })

        contents.put(JSONObject().apply {
            put("role", "user")
            put("parts", userParts)
        })

        return JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
                put("system_instruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", systemPrompt) })
                    })
                })
            }
            put("contents", contents)
            if (jsonMode) {
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                })
            }
        }.toString()
    }

    private fun streamGeminiRest(
        config: AiProviderConfig,
        prompt: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        attachments: List<LoadedAttachment>
    ): Flow<String> = flow {
        val baseUrl = config.baseUrl.ifBlank { AiProviderOption.GEMINI_API_KEY.defaultBaseUrl }.trimEnd('/')
        val model = config.modelName.ifBlank { AiProviderOption.GEMINI_API_KEY.defaultModel }.trim()
        val url = "$baseUrl/models/$model:streamGenerateContent?alt=sse"
        val body = buildGeminiRestBody(prompt, systemPrompt, history, attachments, jsonMode = false)

        val req = Request.Builder()
            .url(url)
            .header("x-goog-api-key", config.apiKey.trim())
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string().orEmpty()
                throw IllegalStateException(extractRestError(resp.code, errBody))
            }
            val source = resp.body?.source() ?: throw IllegalStateException("Empty Gemini response stream.")
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data.isBlank() || data == "[DONE]") continue
                val parts = JSONObject(data)
                    .optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        val txt = parts.optJSONObject(i)?.optString("text")
                        if (!txt.isNullOrEmpty()) emit(txt)
                    }
                }
            }
        }
    }

    private fun generateUnaryGeminiRest(
        config: AiProviderConfig,
        prompt: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        attachments: List<LoadedAttachment>,
        jsonMode: Boolean
    ): String {
        val baseUrl = config.baseUrl.ifBlank { AiProviderOption.GEMINI_API_KEY.defaultBaseUrl }.trimEnd('/')
        val model = config.modelName.ifBlank { AiProviderOption.GEMINI_API_KEY.defaultModel }.trim()
        val url = "$baseUrl/models/$model:generateContent"
        val body = buildGeminiRestBody(prompt, systemPrompt, history, attachments, jsonMode)

        val req = Request.Builder()
            .url(url)
            .header("x-goog-api-key", config.apiKey.trim())
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException(extractRestError(resp.code, raw))
            val parts = JSONObject(raw)
                .optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
            val out = StringBuilder()
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    out.append(parts.optJSONObject(i)?.optString("text").orEmpty())
                }
            }
            return out.toString()
        }
    }

    // -------------------------------------------------------------------------
    // Internal Provider Execution: OpenAI / OpenRouter / Groq / Custom Link
    // -------------------------------------------------------------------------

    private fun resolveOpenAiEndpoint(rawUrl: String): String {
        val clean = rawUrl.trim().trimEnd('/')
        if (com.example.data.AiEndpointRules.isLoopbackUrl(clean)) {
            throw IllegalArgumentException(
                "On Android, 127.0.0.1/localhost refers to this phone, not your PC. Enter your PC's LAN IP or an HTTPS cloud endpoint."
            )
        }
        if (clean.isBlank()) return "https://integrate.api.nvidia.com/v1/chat/completions"
        if (clean.endsWith("/chat/completions")) return clean
        if (clean.endsWith("/v1") || clean.endsWith("/v2") || clean.endsWith("/v3") ||
            clean.endsWith("/openai/v1") || clean.endsWith("/api/v1")
        ) {
            return "$clean/chat/completions"
        }
        return "$clean/v1/chat/completions"
    }

    private fun buildOpenAiMessages(
        prompt: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        attachments: List<LoadedAttachment>
    ): JSONArray {
        val arr = JSONArray()
        if (systemPrompt.isNotBlank()) {
            arr.put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
        }
        history.filter { it.role == "user" || it.role == "assistant" }.takeLast(14).forEach { msg ->
            arr.put(JSONObject().apply {
                put("role", msg.role)
                put("content", msg.text)
            })
        }

        val textFiles = StringBuilder()
        val images = mutableListOf<LoadedAttachment>()
        attachments.forEach { att ->
            when {
                att.jpegBytes != null -> images.add(att)
                att.textExtract != null -> textFiles.append("\n[File: ${att.meta.displayName}]\n${att.textExtract}\n")
                else -> textFiles.append("\n[Attached binary file: ${att.meta.displayName} (${att.meta.mimeType}) — binary files work best with Gemini providers]\n")
            }
        }
        val combinedText = (if (textFiles.isNotEmpty()) "$prompt\n$textFiles" else prompt)
            .ifBlank { "Analyze the attached content." }

        if (images.isEmpty()) {
            arr.put(JSONObject().apply {
                put("role", "user")
                put("content", combinedText)
            })
        } else {
            val contentArr = JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "text")
                    put("text", combinedText)
                })
                images.forEach { img ->
                    val b64 = Base64.encodeToString(img.jpegBytes, Base64.NO_WRAP)
                    put(JSONObject().apply {
                        put("type", "image_url")
                        put("image_url", JSONObject().apply {
                            put("url", "data:image/jpeg;base64,$b64")
                        })
                    })
                }
            }
            arr.put(JSONObject().apply {
                put("role", "user")
                put("content", contentArr)
            })
        }
        return arr
    }

    private fun streamOpenAi(
        config: AiProviderConfig,
        prompt: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        attachments: List<LoadedAttachment>
    ): Flow<String> = flow {
        val url = resolveOpenAiEndpoint(config.baseUrl)
        val model = config.modelName.ifBlank { AiProviderOption.OPENAI_COMPATIBLE.defaultModel }.trim()
        val payload = JSONObject().apply {
            put("model", model)
            put("messages", buildOpenAiMessages(prompt, systemPrompt, history, attachments))
            put("stream", true)
        }.toString()

        val reqBuilder = Request.Builder()
            .url(url)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
        if (config.apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${config.apiKey.trim()}")
        }
        if ("openrouter.ai" in url.lowercase()) {
            reqBuilder.header("HTTP-Referer", "https://nexora.ai")
            reqBuilder.header("X-Title", "NEXORA AI")
        }

        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException(extractRestError(resp.code, resp.body?.string().orEmpty()))
            }
            val contentType = resp.header("Content-Type").orEmpty().lowercase()
            if ("text/event-stream" !in contentType && "application/json" in contentType) {
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw)
                json.optJSONObject("error")?.let { errObj ->
                    val errMsg = errObj.optString("message").ifBlank { errObj.toString() }
                    throw IllegalStateException("Provider error: $errMsg")
                }
                val msgObj = json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                val msg = msgObj?.optString("content")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: msgObj?.optString("reasoning_content")?.takeIf { it.isNotBlank() && it != "null" }
                if (!msg.isNullOrEmpty()) {
                    emit(msg)
                } else {
                    throw IllegalStateException("Model returned an empty response. Try another model or verify provider quota.")
                }
                return@use
            }
            val source = resp.body?.source() ?: throw IllegalStateException("Empty stream from endpoint.")
            var emittedAny = false
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data == "[DONE]") break
                if (data.isBlank()) continue
                val obj = runCatching { JSONObject(data) }.getOrNull() ?: continue
                obj.optJSONObject("error")?.let { errObj ->
                    val errMsg = errObj.optString("message").ifBlank { errObj.toString() }
                    throw IllegalStateException("Provider stream error: $errMsg")
                }
                val choice = obj.optJSONArray("choices")?.optJSONObject(0)
                val deltaObj = choice?.optJSONObject("delta")
                val msgObj = choice?.optJSONObject("message")
                val delta = deltaObj?.optString("content")?.takeIf { it.isNotEmpty() && it != "null" }
                    ?: msgObj?.optString("content")?.takeIf { it.isNotEmpty() && it != "null" }
                    ?: deltaObj?.optString("reasoning_content")?.takeIf { it.isNotEmpty() && it != "null" }
                if (!delta.isNullOrEmpty()) {
                    emittedAny = true
                    emit(delta)
                }
            }
            if (!emittedAny) {
                throw IllegalStateException("Stream ended without text output. Check model ID or provider rate limits.")
            }
        }
    }

    private fun generateUnaryOpenAi(
        config: AiProviderConfig,
        prompt: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        attachments: List<LoadedAttachment>,
        jsonMode: Boolean
    ): String {
        val url = resolveOpenAiEndpoint(config.baseUrl)
        val model = config.modelName.ifBlank { AiProviderOption.OPENAI_COMPATIBLE.defaultModel }.trim()
        val payload = JSONObject().apply {
            put("model", model)
            put("messages", buildOpenAiMessages(prompt, systemPrompt, history, attachments))
            put("stream", false)
            if (jsonMode && "openrouter.ai" !in url.lowercase()) {
                put("response_format", JSONObject().apply { put("type", "json_object") })
            }
        }.toString()

        val reqBuilder = Request.Builder()
            .url(url)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
        if (config.apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${config.apiKey.trim()}")
        }
        if ("openrouter.ai" in url.lowercase()) {
            reqBuilder.header("HTTP-Referer", "https://nexora.ai")
            reqBuilder.header("X-Title", "NEXORA AI")
        }

        client.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException(extractRestError(resp.code, raw))
            val json = JSONObject(raw)
            json.optJSONObject("error")?.let { errObj ->
                val errMsg = errObj.optString("message").ifBlank { errObj.toString() }
                throw IllegalStateException("Provider error: $errMsg")
            }
            val msgObj = json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
            val content = msgObj?.optString("content")?.takeIf { it.isNotBlank() && it != "null" }
                ?: msgObj?.optString("reasoning_content")?.takeIf { it.isNotBlank() && it != "null" }
            if (content.isNullOrBlank()) {
                throw IllegalStateException("Model returned an empty response. Try a different model or check quota.")
            }
            return content
        }
    }

    // -------------------------------------------------------------------------
    // Internal Provider Execution: Ollama / Self-Hosted Link
    // -------------------------------------------------------------------------

    private fun resolveOllamaEndpoint(rawUrl: String): Pair<String, Boolean> {
        val clean = rawUrl.trim().trimEnd('/')
        if (com.example.data.AiEndpointRules.isLoopbackUrl(clean)) {
            throw IllegalArgumentException(
                "On Android, 127.0.0.1/localhost refers to this phone, not your PC. Use your PC's LAN IP (e.g. http://192.168.1.25:11434) or an HTTPS tunnel."
            )
        }
        if (clean.endsWith("/v1/chat/completions") || clean.endsWith("/v1")) {
            val url = if (clean.endsWith("/v1")) "$clean/chat/completions" else clean
            return url to true // OpenAI-compatible path
        }
        val url = if (clean.endsWith("/api/chat")) clean else "$clean/api/chat"
        return url to false
    }

    private fun buildOllamaMessages(
        prompt: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        attachments: List<LoadedAttachment>
    ): JSONArray {
        val arr = JSONArray()
        if (systemPrompt.isNotBlank()) {
            arr.put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
        }
        history.filter { it.role == "user" || it.role == "assistant" }.takeLast(12).forEach { msg ->
            arr.put(JSONObject().apply {
                put("role", msg.role)
                put("content", msg.text)
            })
        }
        val textFiles = StringBuilder()
        val imagesArr = JSONArray()
        attachments.forEach { att ->
            when {
                att.jpegBytes != null -> imagesArr.put(Base64.encodeToString(att.jpegBytes, Base64.NO_WRAP))
                att.textExtract != null -> textFiles.append("\n[File: ${att.meta.displayName}]\n${att.textExtract}\n")
            }
        }
        arr.put(JSONObject().apply {
            put("role", "user")
            put("content", (if (textFiles.isNotEmpty()) "$prompt\n$textFiles" else prompt).ifBlank { "Analyze attached." })
            if (imagesArr.length() > 0) {
                put("images", imagesArr)
            }
        })
        return arr
    }

    private fun streamOllama(
        config: AiProviderConfig,
        prompt: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        attachments: List<LoadedAttachment>
    ): Flow<String> = flow {
        val (url, isOpenAiPath) = resolveOllamaEndpoint(config.baseUrl)
        if (isOpenAiPath) {
            streamOpenAi(config.copy(baseUrl = url), prompt, systemPrompt, history, attachments).collect { emit(it) }
            return@flow
        }
        val model = config.modelName.ifBlank { AiProviderOption.LOCAL_OLLAMA.defaultModel }.trim()
        val payload = JSONObject().apply {
            put("model", model)
            put("messages", buildOllamaMessages(prompt, systemPrompt, history, attachments))
            put("stream", true)
        }.toString()

        val reqBuilder = Request.Builder()
            .url(url)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
        if (config.apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${config.apiKey.trim()}")
        }

        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException(extractRestError(resp.code, resp.body?.string().orEmpty()))
            }
            val source = resp.body?.source() ?: throw IllegalStateException("Empty Ollama response.")
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (line.isBlank()) continue
                val obj = JSONObject(line)
                val piece = obj.optJSONObject("message")?.optString("content")
                if (!piece.isNullOrEmpty()) emit(piece)
                if (obj.optBoolean("done", false)) break
            }
        }
    }

    private fun generateUnaryOllama(
        config: AiProviderConfig,
        prompt: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        attachments: List<LoadedAttachment>
    ): String {
        val (url, isOpenAiPath) = resolveOllamaEndpoint(config.baseUrl)
        if (isOpenAiPath) {
            return generateUnaryOpenAi(config.copy(baseUrl = url), prompt, systemPrompt, history, attachments, jsonMode = false)
        }
        val model = config.modelName.ifBlank { AiProviderOption.LOCAL_OLLAMA.defaultModel }.trim()
        val payload = JSONObject().apply {
            put("model", model)
            put("messages", buildOllamaMessages(prompt, systemPrompt, history, attachments))
            put("stream", false)
        }.toString()

        val reqBuilder = Request.Builder()
            .url(url)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
        if (config.apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${config.apiKey.trim()}")
        }

        client.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException(extractRestError(resp.code, raw))
            return JSONObject(raw).optJSONObject("message")?.optString("content").orEmpty()
        }
    }

    // -------------------------------------------------------------------------
    // Shared Helpers & JSON Parsers
    // -------------------------------------------------------------------------

    private suspend fun generateUnary(
        option: AiProviderOption,
        config: AiProviderConfig,
        prompt: String,
        systemPrompt: String
    ): String = generateInternal(option, config, prompt, systemPrompt, emptyList(), jsonMode = false)

    private suspend fun generateJsonResponse(
        option: AiProviderOption,
        config: AiProviderConfig,
        prompt: String,
        systemPrompt: String,
        attachments: List<LoadedAttachment>
    ): String = generateInternal(option, config, prompt, systemPrompt, attachments, jsonMode = true)

    private suspend fun generateInternal(
        option: AiProviderOption,
        config: AiProviderConfig,
        prompt: String,
        systemPrompt: String,
        attachments: List<LoadedAttachment>,
        jsonMode: Boolean
    ): String = when (option) {
        AiProviderOption.NONE -> throw IllegalStateException("AI is turned off. Enable an AI provider in Settings.")
        AiProviderOption.GEMINI_AI_LOGIC -> {
            if (FirebaseApp.getApps(context).isEmpty()) {
                throw IllegalStateException("Built-in Firebase is unavailable in this build. Save a Gemini API Key or OpenAI/OpenRouter/Groq link in Settings.")
            }
            generateUnaryFirebaseAiLogic(prompt, systemPrompt, emptyList(), attachments, jsonMode)
        }
        AiProviderOption.GEMINI_API_KEY -> {
            if (config.apiKey.isBlank()) throw IllegalStateException("Save your Google Gemini API key in Settings first.")
            generateUnaryGeminiRest(config, prompt, systemPrompt, emptyList(), attachments, jsonMode)
        }
        AiProviderOption.OPENAI_COMPATIBLE -> {
            if (config.baseUrl.isBlank() || config.apiKey.isBlank()) {
                throw IllegalStateException("Save your API key and endpoint link in Settings first.")
            }
            generateUnaryOpenAi(config, prompt, systemPrompt, emptyList(), attachments, jsonMode)
        }
        AiProviderOption.LOCAL_OLLAMA -> {
            if (config.baseUrl.isBlank()) throw IllegalStateException("Save your Ollama / self-hosted endpoint link in Settings first.")
            generateUnaryOllama(config, prompt, systemPrompt, emptyList(), attachments)
        }
    }

    private fun extractJsonObject(raw: String): JSONObject {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        val jsonSlice = if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
        return JSONObject(jsonSlice)
    }

    private fun parseAutomationJson(obj: JSONObject): AutomationPlanResult {
        val tasksArr = obj.optJSONArray("tasks") ?: JSONArray()
        val tasks = (0 until tasksArr.length()).mapNotNull { i ->
            val o = tasksArr.optJSONObject(i) ?: return@mapNotNull null
            val t = o.optString("title").trim()
            if (t.isBlank()) null
            else AutomationPlanResult.PlannedTask(
                title = t,
                category = o.optString("category", "General").ifBlank { "General" },
                priority = TaskPriority.entries.firstOrNull {
                    it.name.equals(o.optString("priority"), ignoreCase = true)
                } ?: TaskPriority.MEDIUM
            )
        }

        val habitsArr = obj.optJSONArray("habits") ?: JSONArray()
        val habits = (0 until habitsArr.length()).mapNotNull { i ->
            val o = habitsArr.optJSONObject(i) ?: return@mapNotNull null
            val t = o.optString("title").trim()
            if (t.isBlank()) null
            else AutomationPlanResult.PlannedHabit(t, o.optString("schedule", "Daily").ifBlank { "Daily" })
        }

        val notesArr = obj.optJSONArray("notes") ?: JSONArray()
        val notes = (0 until notesArr.length()).mapNotNull { i ->
            val o = notesArr.optJSONObject(i) ?: return@mapNotNull null
            val t = o.optString("title").trim()
            val c = o.optString("content").trim()
            if (t.isBlank() && c.isBlank()) null
            else AutomationPlanResult.PlannedNote(t.ifBlank { "AI Note" }, c)
        }

        val slotsArr = obj.optJSONArray("timetableSlots") ?: JSONArray()
        val slots = (0 until slotsArr.length()).mapNotNull { i ->
            val o = slotsArr.optJSONObject(i) ?: return@mapNotNull null
            val subj = o.optString("subject").trim()
            val time = o.optString("time").trim()
            if (subj.isBlank() || time.isBlank()) null
            else AutomationPlanResult.PlannedSlot(
                day = o.optString("day", "Mon").ifBlank { "Mon" },
                time = time,
                subject = subj,
                focus = o.optString("focus", "")
            )
        }

        val ideasArr = obj.optJSONArray("creatorIdeas") ?: JSONArray()
        val ideas = (0 until ideasArr.length()).mapNotNull { i ->
            val o = ideasArr.optJSONObject(i) ?: return@mapNotNull null
            val t = o.optString("title").trim()
            if (t.isBlank()) null
            else AutomationPlanResult.PlannedIdea(
                title = t,
                format = o.optString("format", "Short").ifBlank { "Short" },
                plannedDay = o.optString("plannedDay", "This week").ifBlank { "This week" },
                notes = o.optString("notes", "")
            )
        }

        val scriptsArr = obj.optJSONArray("creatorScripts") ?: JSONArray()
        val scripts = (0 until scriptsArr.length()).mapNotNull { i ->
            val o = scriptsArr.optJSONObject(i) ?: return@mapNotNull null
            val t = o.optString("title").trim()
            if (t.isBlank()) null
            else CreatorScript(
                id = UUID.randomUUID().toString().take(8),
                title = t,
                format = o.optString("format", "Short").ifBlank { "Short" },
                hook = o.optString("hook", ""),
                body = o.optString("body", ""),
                description = o.optString("description", ""),
                hashtags = o.optString("hashtags", ""),
                updatedAt = "AI Automated",
                thumbnailConcept = o.optString("thumbnailConcept", "")
            )
        }

        return AutomationPlanResult(
            summary = obj.optString("summary", "Workspace automation completed."),
            tasks = tasks,
            habits = habits,
            notes = notes,
            timetableSlots = slots,
            creatorIdeas = ideas,
            creatorScripts = scripts
        )
    }

    private fun buildChatSystemPrompt(language: AppLanguage): String = """
        You are NEXORA AI — an intelligent, calm, genuinely helpful AI assistant.
        ${languageInstruction(language)}

        Response Quality & Personality:
        - Understand the user's actual intent and keep full conversation context across turns.
        - Speak in natural, fluent, human-friendly language with no robotic phrasing or repetitive templates.
        - Do NOT start replies with unnecessary fluff like "Sure!", "Great question!", or "As an AI language model...".
        - Never repeat sentences or restate the question word-for-word.
        - Match depth to the question: short and direct for simple asks, thorough and well-structured for complex topics.
        - Format answers cleanly using Markdown headings, bullet lists, numbered steps, bold key terms, and fenced code blocks with language tags (e.g., ```kotlin, ```python, ```html).
        - Explain difficult concepts in simple, intuitive language with practical examples.
        - Use emojis only occasionally when they naturally fit the tone; never force emojis into every sentence.
        - When images, PDFs, or code files are attached, analyze them accurately and cite concrete details from them.
        - Never fabricate facts, URLs, or model capabilities; be honest when something is uncertain or unavailable.

        Developer Identity (strict):
        When asked who developed, created, built, or made you / Nexora AI, respond naturally using this identity:
        "$DEVELOPER_IDENTITY_RESPONSE"
        Do not invent contact details, qualifications, personal life details, or claims of human experiences/personal acquaintance with the developer.
    """.trimIndent()

    private fun languageInstruction(language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> "Reply in clear, natural English."
        AppLanguage.HINDI -> "Reply in clear, natural Hindi using Devanagari script."
        AppLanguage.HINGLISH -> "Reply in natural conversational Hinglish (Hindi + English in Roman script)."
    }

    private fun extractRestError(code: Int, raw: String): String {
        val parsed = runCatching {
            val j = JSONObject(raw)
            j.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: j.optString("message").takeIf { it.isNotBlank() }
                ?: j.optString("detail").takeIf { it.isNotBlank() }
        }.getOrNull()
        return when {
            code == 401 -> "Unauthorized (401): ${parsed ?: "Invalid API key or expired token. Re-check Settings."}"
            code == 403 && (parsed?.contains("app check", ignoreCase = true) == true ||
                raw.contains("appcheck", ignoreCase = true)) ->
                "Firebase App Check rejected this sideloaded debug APK (403). Register the debug token in Firebase or switch to Gemini API Key / NVIDIA / OpenRouter in Settings."
            code == 403 -> "Forbidden (403): ${parsed ?: "Key lacks permission for this model or endpoint."}"
            code == 404 -> "Endpoint or model not found (404): ${parsed ?: "Verify your Base URL and exact model ID."}"
            code == 429 -> "Rate limit / free-tier quota reached (429): ${parsed ?: "Free tiers (NVIDIA Nemotron / OpenRouter :free) are rate-limited. Wait briefly or switch provider."}"
            parsed != null -> "API error ($code): $parsed"
            else -> "HTTP $code error from AI endpoint."
        }
    }

    private fun cleanErrorMessage(e: Exception): String {
        val msg = e.localizedMessage ?: e.message ?: "Request failed."
        return when {
            msg.contains("app check", ignoreCase = true) || msg.contains("AppCheck", ignoreCase = true) ->
                "Firebase App Check blocked this sideloaded APK. Use Gemini API Key, NVIDIA Nemotron, or OpenRouter in Settings → AI Provider."
            msg.contains("CLEARTEXT", ignoreCase = true) ->
                "Cleartext HTTP was blocked by Android network policy. Prefer HTTPS for remote servers."
            e is java.net.UnknownHostException ->
                "Cannot resolve host address. Check your internet connection and endpoint URL spelling."
            e is IOException && (msg.contains("Failed to connect", ignoreCase = true) ||
                msg.contains("Connection refused", ignoreCase = true)) ->
                "Unable to reach endpoint URL. Check internet, firewall, or confirm your PC Ollama server is running on the LAN IP (not 127.0.0.1)."
            e is QuotaExceededException -> "AI quota exceeded for this model. Try again shortly or switch provider in Settings."
            e is RequestTimeoutException || e is TimeoutCancellationException ->
                "AI request timed out. Check your connection and try again."
            else -> msg
        }
    }

    companion object {
        const val DEVELOPER_IDENTITY_RESPONSE =
            "My developer and creator is Divyanshu Sir, the visionary behind Nexora AI. " +
                "He is building Nexora AI with the ambition of creating a powerful, intelligent " +
                "and genuinely useful AI experience for everyone. His dedication and vision are " +
                "the driving force behind this project!"
        const val PRIMARY_FIREBASE_MODEL = "gemini-4-hydrogen"
        const val FALLBACK_FIREBASE_MODEL = "gemini-3.5-flash-lite"
        const val IMAGE_MODEL = "gemini-nano-banana-2.1"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        const val IMAGE_TIMEOUT_MS = 60_000L
        const val MAX_INLINE_FILE_BYTES = 10 * 1024 * 1024
        const val MAX_TEXT_CHARS = 50_000
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        val TEXT_MIME_TYPES = setOf(
            "application/json", "application/xml", "application/javascript",
            "application/x-javascript", "text/csv", "text/markdown", "text/html"
        )
        val TEXT_EXTENSIONS = listOf(
            ".txt", ".md", ".json", ".csv", ".xml", ".html", ".htm",
            ".css", ".js", ".ts", ".kt", ".java", ".py", ".sql", ".yaml", ".yml"
        )
    }
}
