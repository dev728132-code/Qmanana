package com.example.data

sealed interface AiProviderStatus {
    data class Disconnected(val reason: String, val setupSteps: List<String>) : AiProviderStatus
    data class Ready(val providerLabel: String, val modelLabel: String) : AiProviderStatus
}

interface AiProviderGateway {
    fun getStatus(option: AiProviderOption, modelLabel: String): AiProviderStatus
}

class StageOneAiProviderGateway : AiProviderGateway {
    override fun getStatus(option: AiProviderOption, modelLabel: String): AiProviderStatus {
        val steps = listOf(
            "Keep API keys out of Android client code.",
            "For cloud Gemini access, enable Firebase AI Logic in Stage 4.",
            "For free local inference, configure a LAN Ollama endpoint in Stage 4.",
            "Verify provider consent and usage limits before sending prompts."
        )
        val reason = when (option) {
            AiProviderOption.NONE ->
                "No AI provider is connected yet. Stage 1 operates strictly offline without simulated AI replies."
            AiProviderOption.GEMINI_AI_LOGIC ->
                "Selected Gemini via Firebase AI Logic ($modelLabel), not yet provisioned in Stage 1."
            AiProviderOption.LOCAL_OLLAMA ->
                "Selected Local Model Endpoint ($modelLabel), live streaming activates in Stage 4."
            AiProviderOption.OPENAI_COMPATIBLE ->
                "Selected Custom Server Proxy ($modelLabel), endpoint auth activates in Stage 4."
        }
        return AiProviderStatus.Disconnected(reason = reason, setupSteps = steps)
    }
}
