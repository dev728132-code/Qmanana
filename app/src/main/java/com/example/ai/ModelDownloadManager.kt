package com.example.ai

import android.content.Context
import android.os.StatFs
import com.example.data.AiProviderOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class ModelCatalogEntry(
    val id: String,
    val originalName: String,
    val originFamily: String,
    val providerOption: AiProviderOption,
    val modelId: String,
    val defaultEndpoint: String,
    val version: String,
    val sizeOrTierLabel: String,
    val compatibility: String,
    val runtimeType: String, // "Server / LAN", "Cloud API", "Built-in Firebase"
    val description: String,
    val requiresApiKey: Boolean
)

enum class PackageDownloadPhase {
    IDLE,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    COMPLETED,
    FAILED
}

data class ModelPackageDownloadState(
    val phase: PackageDownloadPhase = PackageDownloadPhase.IDLE,
    val fileName: String = "",
    val sourceUrl: String = "",
    val expectedSha256: String = "",
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val supportsResume: Boolean = false,
    val message: String = "",
    val computedSha256: String = ""
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class DownloadedModelPackage(
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
    val sha256: String,
    val sourceUrl: String,
    val checksumMatched: Boolean?, // null if user did not supply expected hash
    val savedAtMs: Long
)

object ModelCatalog {
    val entries: List<ModelCatalogEntry> = listOf(
        ModelCatalogEntry(
            id = "open_ultron_ollama_qwen35_2b",
            originalName = "Open Ultron / OpenJarvis · qwen3.5:2b",
            originFamily = "Open Ultron (built on OpenJarvis)",
            providerOption = AiProviderOption.LOCAL_OLLAMA,
            modelId = "qwen3.5:2b",
            defaultEndpoint = "",
            version = "v1.1.0 client · Ollama default",
            sizeOrTierLabel = "~1.5–2 GB on host PC",
            compatibility = "Runs on paired PC/server via Ollama (LAN IP or HTTPS tunnel)",
            runtimeType = "Server / LAN",
            description = "Default local model referenced in the supplied Open Ultron / OpenJarvis source archive. Android connects over your LAN or tunnel; source archive does not bundle weights.",
            requiresApiKey = false
        ),
        ModelCatalogEntry(
            id = "open_ultron_nvidia_nemotron",
            originalName = "NVIDIA Nemotron 70B Instruct",
            originFamily = "Open Ultron cloud path",
            providerOption = AiProviderOption.OPENAI_COMPATIBLE,
            modelId = "nvidia/llama-3.1-nemotron-70b-instruct",
            defaultEndpoint = "https://integrate.api.nvidia.com/v1",
            version = "Cloud API",
            sizeOrTierLabel = "Free rate-limited API tier",
            compatibility = "Any Android device with internet",
            runtimeType = "Cloud API",
            description = "Primary cloud path documented in the Open Ultron README. Uses your personal NVIDIA API key; rate limits vary by provider.",
            requiresApiKey = true
        ),
        ModelCatalogEntry(
            id = "open_ultron_openrouter_free",
            originalName = "OpenRouter :free · Llama 3.3 70B",
            originFamily = "Open Ultron fallback path",
            providerOption = AiProviderOption.OPENAI_COMPATIBLE,
            modelId = "meta-llama/llama-3.3-70b-instruct:free",
            defaultEndpoint = "https://openrouter.ai/api/v1",
            version = "Cloud API",
            sizeOrTierLabel = ":free tier (rate-limited)",
            compatibility = "Any Android device with internet",
            runtimeType = "Cloud API",
            description = "Secondary OpenRouter :free routing path from Open Ultron. Availability and throughput depend on OpenRouter quotas.",
            requiresApiKey = true
        ),
        ModelCatalogEntry(
            id = "gemini_25_flash_key",
            originalName = "Google Gemini 2.5 Flash",
            originFamily = "Google AI Studio",
            providerOption = AiProviderOption.GEMINI_API_KEY,
            modelId = "gemini-2.5-flash",
            defaultEndpoint = "https://generativelanguage.googleapis.com/v1beta",
            version = "Cloud API",
            sizeOrTierLabel = "Personal API key tier",
            compatibility = "Every APK build including GitHub builds",
            runtimeType = "Cloud API",
            description = "Fast multimodal model supporting text, images, documents, and code using your own AIza... key.",
            requiresApiKey = true
        ),
        ModelCatalogEntry(
            id = "gemini_4_hydrogen_builtin",
            originalName = "Gemini 4 Hydrogen (Firebase AI Logic)",
            originFamily = "Built-in Firebase AI",
            providerOption = AiProviderOption.GEMINI_AI_LOGIC,
            modelId = "gemini-4-hydrogen",
            defaultEndpoint = "",
            version = "Managed",
            sizeOrTierLabel = "Requires bundled Firebase config",
            compatibility = "Builds with google-services.json & App Check",
            runtimeType = "Built-in Firebase",
            description = "Zero-key built-in Gemini path when Firebase config is bundled in the APK. Auto-falls back to 3.5 Flash Lite.",
            requiresApiKey = false
        )
    )
}

fun validateModelDownloadUrl(rawUrl: String): Result<String> {
    val clean = rawUrl.trim()
    if (clean.isBlank()) {
        return Result.failure(IllegalArgumentException("Enter a direct HTTPS model package URL from your server or host."))
    }
    val uri = runCatching { URI(clean) }.getOrNull()
        ?: return Result.failure(IllegalArgumentException("Invalid URL format."))
    val scheme = uri.scheme?.lowercase().orEmpty()
    val host = uri.host?.lowercase().orEmpty()
    if (host.isBlank()) {
        return Result.failure(IllegalArgumentException("URL is missing a host name."))
    }
    if (host == "localhost" || host == "127.0.0.1" || host == "::1") {
        return Result.failure(IllegalArgumentException("On Android, 127.0.0.1/localhost points to this phone. Use your PC LAN IP or an HTTPS host."))
    }
    if (scheme != "https" && scheme != "http") {
        return Result.failure(IllegalArgumentException("Only HTTPS (recommended) or local-LAN HTTP URLs are supported."))
    }
    return Result.success(clean)
}

fun computeSha256Hex(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { input ->
        val buf = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            digest.update(buf, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

class ModelDownloadManager(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val prefs = context.getSharedPreferences("nexora_model_packages", Context.MODE_PRIVATE)
    private val packagesDir: File by lazy {
        File(context.filesDir, "model_packages").apply { mkdirs() }
    }

    private val _downloadState = MutableStateFlow(ModelPackageDownloadState())
    val downloadState: StateFlow<ModelPackageDownloadState> = _downloadState.asStateFlow()

    private val _downloadedPackages = MutableStateFlow(loadPackages())
    val downloadedPackages: StateFlow<List<DownloadedModelPackage>> = _downloadedPackages.asStateFlow()

    @Volatile
    private var activeJob: Job? = null

    fun availableStorageBytes(): Long = runCatching {
        val stat = StatFs(packagesDir.absolutePath)
        stat.availableBytes
    }.getOrDefault(0L)

    fun deriveSafeFileName(url: String): String {
        val path = runCatching { URI(url).path.orEmpty() }.getOrDefault("")
        val last = path.substringAfterLast('/').ifBlank { "model_package.bin" }
        val sanitized = last.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
        return sanitized.ifBlank { "model_package.bin" }
    }

    suspend fun startOrResumeDownload(
        rawUrl: String,
        expectedSha256: String = ""
    ) {
        val validUrl = validateModelDownloadUrl(rawUrl).getOrElse { err ->
            _downloadState.update {
                it.copy(phase = PackageDownloadPhase.FAILED, message = err.message ?: "Invalid URL.")
            }
            return
        }

        val fileName = deriveSafeFileName(validUrl)
        val partFile = File(packagesDir, "$fileName.part")
        val finalFile = File(packagesDir, fileName)
        val existingBytes = if (partFile.exists()) partFile.length() else 0L
        val cleanExpected = expectedSha256.trim().lowercase().replace(" ", "")

        _downloadState.value = ModelPackageDownloadState(
            phase = PackageDownloadPhase.DOWNLOADING,
            fileName = fileName,
            sourceUrl = validUrl,
            expectedSha256 = cleanExpected,
            bytesDownloaded = existingBytes,
            message = if (existingBytes > 0L) "Resuming download..." else "Connecting to server..."
        )

        withContext(Dispatchers.IO) {
            try {
                val reqBuilder = Request.Builder().url(validUrl)
                if (existingBytes > 0L) {
                    reqBuilder.header("Range", "bytes=$existingBytes-")
                }
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 206) {
                        val msg = when (resp.code) {
                            404 -> "File not found (404). Verify the direct download URL."
                            401, 403 -> "Access denied (${resp.code}). Server requires authentication."
                            416 -> "Existing partial file exceeded server size; delete and retry."
                            else -> "Server returned HTTP ${resp.code}."
                        }
                        _downloadState.update { it.copy(phase = PackageDownloadPhase.FAILED, message = msg) }
                        return@withContext
                    }

                    val body = resp.body ?: throw IllegalStateException("Empty response body from server.")
                    val isResumed = resp.code == 206 && existingBytes > 0L
                    val acceptsRanges = resp.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true || isResumed
                    val contentLen = body.contentLength()
                    val totalBytes = if (contentLen > 0L) {
                        if (isResumed) existingBytes + contentLen else contentLen
                    } else 0L

                    val requiredSpace = if (totalBytes > 0L) (totalBytes - existingBytes).coerceAtLeast(0L) else 0L
                    val freeSpace = availableStorageBytes()
                    if (requiredSpace > 0L && freeSpace > 0L && requiredSpace > freeSpace) {
                        _downloadState.update {
                            it.copy(
                                phase = PackageDownloadPhase.FAILED,
                                message = "Insufficient storage space on device (${formatBytes(requiredSpace)} needed, ${formatBytes(freeSpace)} free)."
                            )
                        }
                        return@withContext
                    }

                    var written = if (isResumed) existingBytes else 0L
                    if (!isResumed && partFile.exists()) {
                        partFile.delete()
                    }
                    _downloadState.update {
                        it.copy(
                            totalBytes = totalBytes,
                            bytesDownloaded = written,
                            supportsResume = acceptsRanges,
                            message = if (isResumed) "Resuming over active network..." else "Downloading over active network..."
                        )
                    }

                    val buffer = ByteArray(64 * 1024)
                    var lastReportTime = System.currentTimeMillis()
                    var bytesSinceReport = 0L

                    body.byteStream().use { input ->
                        val outStream = if (isResumed) {
                            RandomAccessFile(partFile, "rw").apply { seek(written) }
                        } else null

                        try {
                            if (outStream != null) {
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read <= 0) break
                                    outStream.write(buffer, 0, read)
                                    written += read
                                    bytesSinceReport += read
                                    val now = System.currentTimeMillis()
                                    val dt = now - lastReportTime
                                    if (dt >= 250L) {
                                        val speed = (bytesSinceReport * 1000L) / dt.coerceAtLeast(1L)
                                        _downloadState.update {
                                            it.copy(bytesDownloaded = written, speedBytesPerSec = speed)
                                        }
                                        lastReportTime = now
                                        bytesSinceReport = 0L
                                    }
                                }
                            } else {
                                FileOutputStream(partFile).use { fos ->
                                    while (true) {
                                        val read = input.read(buffer)
                                        if (read <= 0) break
                                        fos.write(buffer, 0, read)
                                        written += read
                                        bytesSinceReport += read
                                        val now = System.currentTimeMillis()
                                        val dt = now - lastReportTime
                                        if (dt >= 250L) {
                                            val speed = (bytesSinceReport * 1000L) / dt.coerceAtLeast(1L)
                                            _downloadState.update {
                                                it.copy(bytesDownloaded = written, speedBytesPerSec = speed)
                                            }
                                            lastReportTime = now
                                            bytesSinceReport = 0L
                                        }
                                    }
                                }
                            }
                        } finally {
                            outStream?.close()
                        }
                    }

                    if (written <= 0L) {
                        partFile.delete()
                        _downloadState.update {
                            it.copy(phase = PackageDownloadPhase.FAILED, message = "Downloaded file was empty (0 bytes).")
                        }
                        return@withContext
                    }

                    _downloadState.update {
                        it.copy(
                            phase = PackageDownloadPhase.VERIFYING,
                            bytesDownloaded = written,
                            totalBytes = if (totalBytes > 0L) totalBytes else written,
                            speedBytesPerSec = 0L,
                            message = "Verifying SHA-256 integrity..."
                        )
                    }

                    val actualSha = computeSha256Hex(partFile)
                    val checksumMatch = if (cleanExpected.isNotBlank()) actualSha.equals(cleanExpected, ignoreCase = true) else null
                    if (checksumMatch == false) {
                        partFile.delete()
                        _downloadState.update {
                            it.copy(
                                phase = PackageDownloadPhase.FAILED,
                                computedSha256 = actualSha,
                                message = "SHA-256 mismatch! File was discarded for safety. Expected ${cleanExpected.take(12)}…, got ${actualSha.take(12)}…"
                            )
                        }
                        return@withContext
                    }

                    if (finalFile.exists()) finalFile.delete()
                    if (!partFile.renameTo(finalFile)) {
                        partFile.copyTo(finalFile, overwrite = true)
                        partFile.delete()
                    }

                    val pkg = DownloadedModelPackage(
                        fileName = fileName,
                        filePath = finalFile.absolutePath,
                        sizeBytes = finalFile.length(),
                        sha256 = actualSha,
                        sourceUrl = validUrl,
                        checksumMatched = checksumMatch,
                        savedAtMs = System.currentTimeMillis()
                    )
                    savePackages((listOf(pkg) + _downloadedPackages.value.filterNot { it.fileName == fileName }).take(20))

                    _downloadState.update {
                        it.copy(
                            phase = PackageDownloadPhase.COMPLETED,
                            bytesDownloaded = finalFile.length(),
                            totalBytes = finalFile.length(),
                            computedSha256 = actualSha,
                            message = if (checksumMatch == true) {
                                "Download complete & SHA-256 verified."
                            } else {
                                "Download complete (SHA-256 computed). Note: an Android native inference runtime is needed to execute raw weights on-device."
                            }
                        )
                    }
                }
            } catch (e: CancellationException) {
                _downloadState.update {
                    it.copy(
                        phase = PackageDownloadPhase.PAUSED,
                        speedBytesPerSec = 0L,
                        message = if (partFile.exists()) "Paused (${formatBytes(partFile.length())} saved)." else "Download cancelled."
                    )
                }
                throw e
            } catch (e: Exception) {
                _downloadState.update {
                    it.copy(
                        phase = PackageDownloadPhase.FAILED,
                        speedBytesPerSec = 0L,
                        message = e.localizedMessage ?: "Download failed. Tap Retry to resume."
                    )
                }
            }
        }
    }

    fun attachActiveJob(job: Job) {
        activeJob = job
    }

    fun pauseDownload() {
        activeJob?.cancel()
        activeJob = null
    }

    fun cancelAndDiscardDownload() {
        activeJob?.cancel()
        activeJob = null
        val fn = _downloadState.value.fileName
        if (fn.isNotBlank()) {
            File(packagesDir, "$fn.part").delete()
        }
        _downloadState.value = ModelPackageDownloadState()
    }

    fun deleteDownloadedPackage(pkg: DownloadedModelPackage) {
        runCatching { File(pkg.filePath).delete() }
        savePackages(_downloadedPackages.value.filterNot { it.filePath == pkg.filePath })
    }

    private fun savePackages(list: List<DownloadedModelPackage>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().apply {
                put("fileName", p.fileName)
                put("filePath", p.filePath)
                put("sizeBytes", p.sizeBytes)
                put("sha256", p.sha256)
                put("sourceUrl", p.sourceUrl)
                if (p.checksumMatched != null) put("checksumMatched", p.checksumMatched)
                put("savedAtMs", p.savedAtMs)
            })
        }
        prefs.edit().putString("downloaded_packages_json", arr.toString()).commit()
        _downloadedPackages.value = list
    }

    private fun loadPackages(): List<DownloadedModelPackage> {
        val raw = prefs.getString("downloaded_packages_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                val path = o.optString("filePath")
                val f = File(path)
                if (!f.exists()) return@mapNotNull null
                DownloadedModelPackage(
                    fileName = o.optString("fileName", f.name),
                    filePath = path,
                    sizeBytes = f.length(),
                    sha256 = o.optString("sha256"),
                    sourceUrl = o.optString("sourceUrl"),
                    checksumMatched = if (o.has("checksumMatched")) o.optBoolean("checksumMatched") else null,
                    savedAtMs = o.optLong("savedAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }
}

fun formatBytes(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> String.format("%.2f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576L -> String.format("%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024L -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}
