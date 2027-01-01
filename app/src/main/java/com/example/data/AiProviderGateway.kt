package com.example.data

import android.content.Context
import com.google.firebase.FirebaseApp

sealed interface AiProviderStatus {
    data class Disconnected(val reason: String, val setupSteps: List<String>) : AiProviderStatus
    data class Ready(val providerLabel: String, val modelLabel: String) : AiProviderStatus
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
    private val context: Context
) : AiProviderGateway {

    override fun getStatus(
        option: AiProviderOption,
        modelLabel: String,
        configs: Map<AiProviderOption, AiProviderConfig>,
        endpointUrl: String
    ): AiProviderStatus {
        val cfg = configs[option] ?: AiProviderConfig()
        val hasFirebase = FirebaseApp.getApps(context).isNotEmpty()
        val effectiveModel = cfg.modelName.ifBlank { modelLabel.ifBlank { option.defaultModel } }
        val effectiveUrl = cfg.baseUrl.ifBlank { endpointUrl.ifBlank { option.defaultBaseUrl } }

        return when (option) {
            AiProviderOption.NONE -> AiProviderStatus.Disconnected(
                reason = "AI is currently turned off. Select Built-in Gemini, your Gemini API Key, OpenAI/OpenRouter/Groq link, or Ollama in Settings.",
                setupSteps = listOf(
                    "Built-in Gemini works automatically when Firebase is active.",
                    "Or paste your Google Gemini, OpenAI, OpenRouter, or Groq API key in Settings.",
                    "Or enter a local Ollama / custom HTTPS endpoint URL."
                )
            )

            AiProviderOption.GEMINI_AI_LOGIC -> {
                if (hasFirebase) {
                    AiProviderStatus.Ready(
                        providerLabel = "Built-in Gemini",
                        modelLabel = "gemini-4-hydrogen"
                    )
                } else {
                    AiProviderStatus.Disconnected(
                        reason = "Firebase is not bundled in this APK (for example a GitHub APK without google-services.json). Switch to 'Google Gemini API Key' or 'OpenAI / OpenRouter / Groq / Link' in Settings.",
                        setupSteps = listOf(
                            "Open Settings → Google Gemini API Key and save your AIza... key.",
                            "Or open OpenAI / OpenRouter / Groq / Link to paste any AI key + URL.",
                            "Tap Test Connection to verify immediately."
                        )
                    )
                }
            }

            AiProviderOption.GEMINI_API_KEY -> {
                if (cfg.apiKey.isNotBlank()) {
                    AiProviderStatus.Ready(
                        providerLabel = "Gemini API Key",
                        modelLabel = effectiveModel
                    )
                } else {
                    AiProviderStatus.Disconnected(
                        reason = "Enter and save your Google Gemini API key (AIza...) in Settings to start chatting.",
                        setupSteps = listOf(
                            "Open Settings → Google Gemini API Key.",
                            "Paste your AIza... API key and pick a model (e.g., gemini-2.5-flash).",
                            "Tap Save & Activate."
                        )
                    )
                }
            }

            AiProviderOption.OPENAI_COMPATIBLE -> {
                if (effectiveUrl.isNotBlank() && cfg.apiKey.isNotBlank()) {
                    AiProviderStatus.Ready(
                        providerLabel = inferProviderName(effectiveUrl),
                        modelLabel = effectiveModel
                    )
                } else {
                    AiProviderStatus.Disconnected(
                        reason = "Enter your API key and endpoint URL (OpenAI, OpenRouter, Groq, DeepSeek, or custom link) in Settings.",
                        setupSteps = listOf(
                            "Open Settings → OpenAI / OpenRouter / Groq / Link.",
                            "Choose a preset URL or paste any custom API link.",
                            "Paste your API key, choose model ID, and tap Save & Activate."
                        )
                    )
                }
            }

            AiProviderOption.LOCAL_OLLAMA -> {
                if (effectiveUrl.isNotBlank()) {
                    AiProviderStatus.Ready(
                        providerLabel = "Self-Hosted Link",
                        modelLabel = effectiveModel
                    )
                } else {
                    AiProviderStatus.Disconnected(
                        reason = "Enter your Ollama or self-hosted server URL (e.g. http://192.168.1.10:11434) in Settings.",
                        setupSteps = listOf(
                            "Start Ollama or your self-hosted AI server.",
                            "Enter the LAN IP or HTTPS tunnel link in Settings.",
                            "Tap Save & Activate, then Test Connection."
                        )
                    )
                }
            }
        }
    }

    private fun inferProviderName(url: String): String {
        val lower = url.lowercase()
        return when {
            "openrouter.ai" in lower -> "OpenRouter"
            "groq.com" in lower -> "Groq"
            "deepseek.com" in lower -> "DeepSeek"
            "together.xyz" in lower -> "Together AI"
            "openai.com" in lower -> "OpenAI"
            else -> "Custom AI API"
        }
    }
}
