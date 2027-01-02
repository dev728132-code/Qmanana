package com.example.data

import android.content.Context
import com.google.firebase.FirebaseApp
import java.net.URI

sealed interface AiProviderStatus {
    data class Disconnected(val reason: String, val setupSteps: List<String>) : AiProviderStatus
    data class Failed(
        val providerLabel: String,
        val modelLabel: String,
        val errorMessage: String,
        val isLocal: Boolean
    ) : AiProviderStatus
    data class ConfiguredUntested(
        val providerLabel: String,
        val modelLabel: String,
        val isLocal: Boolean,
        val note: String
    ) : AiProviderStatus
    data class Verified(
        val providerLabel: String,
        val modelLabel: String,
        val isLocal: Boolean,
        val latencyMessage: String
    ) : AiProviderStatus
}

val AiProviderStatus.isConnectedVerified: Boolean
    get() = this is AiProviderStatus.Verified

val AiProviderStatus.canAttemptSend: Boolean
    get() = this is AiProviderStatus.Verified ||
        this is AiProviderStatus.ConfiguredUntested ||
        this is AiProviderStatus.Failed

object AiEndpointRules {
    /**
     * On Android, 127.0.0.1 and localhost refer to the phone itself, NOT the user's PC.
     */
    fun isLoopbackUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return false
        val host = runCatching { URI(trimmed).host?.lowercase().orEmpty() }.getOrDefault("")
        return host == "localhost" || host == "127.0.0.1" || host == "::1" || host == "0.0.0.0"
    }

    fun isCleartextHttp(rawUrl: String): Boolean =
        rawUrl.trim().lowercase().startsWith("http://")

    fun isDefaultPlaceholderOllamaUrl(rawUrl: String): Boolean {
        val clean = rawUrl.trim().trimEnd('/').lowercase()
        return clean == "http://192.168.1.10:11434"
    }

    fun inferProviderName(url: String): String {
        val lower = url.lowercase()
        return when {
            "integrate.api.nvidia.com" in lower || "nvidia.com" in lower -> "NVIDIA Nemotron"
            "openrouter.ai" in lower -> "OpenRouter"
            "groq.com" in lower -> "Groq"
            "deepseek.com" in lower -> "DeepSeek"
            "together.xyz" in lower -> "Together AI"
            "openai.com" in lower -> "OpenAI"
            "192.168." in lower || "10." in lower || "172.16." in lower || "11434" in lower -> "Local LAN"
            else -> "Custom AI API"
        }
    }
}

interface AiProviderGateway {
    fun getStatus(
        option: AiProviderOption,
        modelLabel: String,
        configs: Map<AiProviderOption, AiProviderConfig> = emptyMap(),
        endpointUrl: String = ""
    ): AiProviderStatus
}

class LiveAiProviderGateway(
    private val context: Context,
    private val firebaseAvailableOverride: Boolean? = null
) : AiProviderGateway {

    override fun getStatus(
        option: AiProviderOption,
        modelLabel: String,
        configs: Map<AiProviderOption, AiProviderConfig>,
        endpointUrl: String
    ): AiProviderStatus {
        val cfg = configs[option] ?: AiProviderConfig()
        val hasFirebase = firebaseAvailableOverride ?: runCatching {
            FirebaseApp.getApps(context).isNotEmpty()
        }.getOrDefault(false)
        val effectiveModel = cfg.modelName.ifBlank { modelLabel.ifBlank { option.defaultModel } }.trim()
        val effectiveUrl = cfg.baseUrl.ifBlank { endpointUrl.ifBlank { option.defaultBaseUrl } }.trim()

        return when (option) {
            AiProviderOption.NONE -> AiProviderStatus.Disconnected(
                reason = "AI is currently turned off. Select a provider in Settings and tap Test Live to verify it works.",
                setupSteps = listOf(
                    "Choose Google Gemini API Key (AIza...), NVIDIA Nemotron, or OpenRouter :free.",
                    "Paste your own API key and tap Save & Use.",
                    "Tap Test Live to confirm real responses before chatting."
                )
            )

            AiProviderOption.GEMINI_AI_LOGIC -> {
                when {
                    !hasFirebase -> AiProviderStatus.Disconnected(
                        reason = "Built-in Firebase is not included in this APK (for example a GitHub APK without google-services.json). Use your own Gemini API Key, NVIDIA Nemotron, or OpenRouter :free key in Settings.",
                        setupSteps = listOf(
                            "Open Settings → Google Gemini API Key (or OpenAI / NVIDIA / OpenRouter).",
                            "Paste your own API key and tap Save & Use.",
                            "Tap Test Live to verify the connection."
                        )
                    )
                    cfg.lastTestedOk == true -> AiProviderStatus.Verified(
                        providerLabel = "Built-in Gemini",
                        modelLabel = "gemini-4-hydrogen",
                        isLocal = false,
                        latencyMessage = cfg.lastTestMessage
                    )
                    cfg.lastTestedOk == false -> AiProviderStatus.Failed(
                        providerLabel = "Built-in Gemini",
                        modelLabel = "gemini-4-hydrogen",
                        errorMessage = cfg.lastTestMessage.ifBlank {
                            "Built-in Gemini failed its last check. Debug/GitHub APKs often need App Check registration or your own API key."
                        },
                        isLocal = false
                    )
                    else -> AiProviderStatus.ConfiguredUntested(
                        providerLabel = "Built-in Gemini",
                        modelLabel = "gemini-4-hydrogen",
                        isLocal = false,
                        note = "Not yet tested in this APK. Tap Test Live in Settings to verify Firebase AI Logic responds."
                    )
                }
            }

            AiProviderOption.GEMINI_API_KEY -> {
                when {
                    cfg.apiKey.isBlank() -> AiProviderStatus.Disconnected(
                        reason = "Enter and save your Google Gemini API key (AIza...) in Settings.",
                        setupSteps = listOf(
                            "Open Settings → Google Gemini API Key.",
                            "Paste your AIza... key and choose a model (e.g., gemini-2.5-flash).",
                            "Tap Save & Use, then Test Live."
                        )
                    )
                    cfg.lastTestedOk == true -> AiProviderStatus.Verified(
                        providerLabel = "Gemini API Key",
                        modelLabel = effectiveModel,
                        isLocal = false,
                        latencyMessage = cfg.lastTestMessage
                    )
                    cfg.lastTestedOk == false -> AiProviderStatus.Failed(
                        providerLabel = "Gemini API Key",
                        modelLabel = effectiveModel,
                        errorMessage = cfg.lastTestMessage.ifBlank { "Last connection test failed. Check your key or model." },
                        isLocal = false
                    )
                    else -> AiProviderStatus.ConfiguredUntested(
                        providerLabel = "Gemini API Key",
                        modelLabel = effectiveModel,
                        isLocal = false,
                        note = "Key saved, not yet verified. Tap Test Live in Settings."
                    )
                }
            }

            AiProviderOption.OPENAI_COMPATIBLE -> {
                val label = AiEndpointRules.inferProviderName(effectiveUrl)
                when {
                    effectiveUrl.isBlank() || cfg.apiKey.isBlank() -> AiProviderStatus.Disconnected(
                        reason = "Enter your endpoint URL and API key (NVIDIA Nemotron, OpenRouter :free, Groq, OpenAI, or DeepSeek) in Settings.",
                        setupSteps = listOf(
                            "Open Settings → OpenAI / NVIDIA / OpenRouter / Groq.",
                            "Pick a preset URL (like NVIDIA Nemotron or OpenRouter :free).",
                            "Paste your API key, tap Save & Use, then Test Live."
                        )
                    )
                    AiEndpointRules.isLoopbackUrl(effectiveUrl) -> AiProviderStatus.Failed(
                        providerLabel = label,
                        modelLabel = effectiveModel,
                        errorMessage = "127.0.0.1 / localhost on Android points to the phone itself, not your PC. Use your PC's LAN IP or an HTTPS tunnel URL.",
                        isLocal = true
                    )
                    cfg.lastTestedOk == true -> AiProviderStatus.Verified(
                        providerLabel = label,
                        modelLabel = effectiveModel,
                        isLocal = false,
                        latencyMessage = cfg.lastTestMessage
                    )
                    cfg.lastTestedOk == false -> AiProviderStatus.Failed(
                        providerLabel = label,
                        modelLabel = effectiveModel,
                        errorMessage = cfg.lastTestMessage.ifBlank { "Last connection test failed. Check your API key, URL, and rate limits." },
                        isLocal = false
                    )
                    else -> AiProviderStatus.ConfiguredUntested(
                        providerLabel = label,
                        modelLabel = effectiveModel,
                        isLocal = false,
                        note = "Saved, not yet tested. Tap Test Live to confirm the provider responds."
                    )
                }
            }

            AiProviderOption.LOCAL_OLLAMA -> {
                when {
                    effectiveUrl.isBlank() -> AiProviderStatus.Disconnected(
                        reason = "Enter your PC's Ollama LAN IP (e.g. http://192.168.1.25:11434) or an HTTPS tunnel URL.",
                        setupSteps = listOf(
                            "Start Ollama on your PC listening on your private LAN or HTTPS tunnel.",
                            "On Android, enter your PC's LAN IP (never 127.0.0.1).",
                            "Tap Save & Use, then Test Live."
                        )
                    )
                    AiEndpointRules.isLoopbackUrl(effectiveUrl) -> AiProviderStatus.Failed(
                        providerLabel = "Ollama / Self-Hosted",
                        modelLabel = effectiveModel,
                        errorMessage = "127.0.0.1 / localhost means this phone itself, NOT your PC. Enter your PC's LAN IP or an HTTPS tunnel URL.",
                        isLocal = true
                    )
                    cfg.lastTestedOk == true -> AiProviderStatus.Verified(
                        providerLabel = "Ollama / Self-Hosted",
                        modelLabel = effectiveModel,
                        isLocal = true,
                        latencyMessage = cfg.lastTestMessage
                    )
                    cfg.lastTestedOk == false -> AiProviderStatus.Failed(
                        providerLabel = "Ollama / Self-Hosted",
                        modelLabel = effectiveModel,
                        errorMessage = cfg.lastTestMessage.ifBlank { "Could not reach your Ollama server. Ensure your PC and phone are on the same Wi-Fi." },
                        isLocal = true
                    )
                    AiEndpointRules.isDefaultPlaceholderOllamaUrl(effectiveUrl) -> AiProviderStatus.Disconnected(
                        reason = "Replace the example URL (192.168.1.10:11434) with your actual PC LAN IP or HTTPS tunnel URL.",
                        setupSteps = listOf(
                            "Find your PC's local IP address (e.g. ipconfig on Windows / ifconfig on macOS).",
                            "Enter http://<PC-IP>:11434 or your HTTPS tunnel URL.",
                            "Tap Save & Use, then Test Live."
                        )
                    )
                    else -> AiProviderStatus.ConfiguredUntested(
                        providerLabel = "Ollama / Self-Hosted",
                        modelLabel = effectiveModel,
                        isLocal = true,
                        note = if (AiEndpointRules.isCleartextHttp(effectiveUrl)) {
                            "HTTP local link configured (unencrypted, use only on trusted Wi-Fi). Tap Test Live."
                        } else {
                            "HTTPS link configured, not yet tested. Tap Test Live."
                        }
                    )
                }
            }
        }
    }
}
