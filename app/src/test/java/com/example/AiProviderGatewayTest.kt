package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.AiEndpointRules
import com.example.data.AiProviderConfig
import com.example.data.AiProviderOption
import com.example.data.AiProviderStatus
import com.example.data.LiveAiProviderGateway
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiProviderGatewayTest {

    private fun gateway(firebaseAvailable: Boolean = false) = LiveAiProviderGateway(
        context = ApplicationProvider.getApplicationContext(),
        firebaseAvailableOverride = firebaseAvailable
    )

    @Test
    fun geminiAiLogic_withoutFirebase_isDisconnected() {
        val status = gateway(firebaseAvailable = false).getStatus(
            option = AiProviderOption.GEMINI_AI_LOGIC,
            modelLabel = "gemini-4-hydrogen"
        )
        assertTrue(status is AiProviderStatus.Disconnected)
    }

    @Test
    fun geminiAiLogic_withFirebaseUntested_isNotVerified() {
        val status = gateway(firebaseAvailable = true).getStatus(
            option = AiProviderOption.GEMINI_AI_LOGIC,
            modelLabel = "gemini-4-hydrogen"
        )
        assertTrue(status is AiProviderStatus.ConfiguredUntested)
    }

    @Test
    fun openAiCompatible_untestedKey_isConfiguredUntested() {
        val status = gateway().getStatus(
            option = AiProviderOption.OPENAI_COMPATIBLE,
            modelLabel = "nvidia/llama-3.1-nemotron-70b-instruct",
            configs = mapOf(
                AiProviderOption.OPENAI_COMPATIBLE to AiProviderConfig(
                    apiKey = "nvapi-test-key",
                    baseUrl = "https://integrate.api.nvidia.com/v1",
                    modelName = "nvidia/llama-3.1-nemotron-70b-instruct",
                    lastTestedOk = null
                )
            )
        )
        assertTrue(status is AiProviderStatus.ConfiguredUntested)
        assertEquals("NVIDIA Nemotron", (status as AiProviderStatus.ConfiguredUntested).providerLabel)
        assertFalse(status.isLocal)
    }

    @Test
    fun openAiCompatible_failedTest_isFailed() {
        val status = gateway().getStatus(
            option = AiProviderOption.OPENAI_COMPATIBLE,
            modelLabel = "meta-llama/llama-3.3-70b-instruct:free",
            configs = mapOf(
                AiProviderOption.OPENAI_COMPATIBLE to AiProviderConfig(
                    apiKey = "sk-or-test",
                    baseUrl = "https://openrouter.ai/api/v1",
                    modelName = "meta-llama/llama-3.3-70b-instruct:free",
                    lastTestedOk = false,
                    lastTestMessage = "Rate limit (429)"
                )
            )
        )
        assertTrue(status is AiProviderStatus.Failed)
        assertEquals("OpenRouter", (status as AiProviderStatus.Failed).providerLabel)
        assertEquals("Rate limit (429)", status.errorMessage)
    }

    @Test
    fun openAiCompatible_verifiedTest_isVerified() {
        val status = gateway().getStatus(
            option = AiProviderOption.OPENAI_COMPATIBLE,
            modelLabel = "nvidia/llama-3.1-nemotron-70b-instruct",
            configs = mapOf(
                AiProviderOption.OPENAI_COMPATIBLE to AiProviderConfig(
                    apiKey = "nvapi-ok",
                    baseUrl = "https://integrate.api.nvidia.com/v1",
                    modelName = "nvidia/llama-3.1-nemotron-70b-instruct",
                    lastTestedOk = true,
                    lastTestMessage = "Verified in 240ms"
                )
            )
        )
        assertTrue(status is AiProviderStatus.Verified)
        assertFalse((status as AiProviderStatus.Verified).isLocal)
    }

    @Test
    fun ollama_loopbackUrl_isRejectedAsFailed() {
        assertTrue(AiEndpointRules.isLoopbackUrl("http://127.0.0.1:11434"))
        assertTrue(AiEndpointRules.isLoopbackUrl("http://localhost:20128/v1"))
        val status = gateway().getStatus(
            option = AiProviderOption.LOCAL_OLLAMA,
            modelLabel = "qwen3.5:2b",
            configs = mapOf(
                AiProviderOption.LOCAL_OLLAMA to AiProviderConfig(
                    baseUrl = "http://127.0.0.1:11434",
                    modelName = "qwen3.5:2b"
                )
            )
        )
        assertTrue(status is AiProviderStatus.Failed)
        assertTrue((status as AiProviderStatus.Failed).isLocal)
    }

    @Test
    fun ollama_defaultPlaceholder_isDisconnected() {
        val status = gateway().getStatus(
            option = AiProviderOption.LOCAL_OLLAMA,
            modelLabel = "qwen3.5:2b",
            configs = mapOf(
                AiProviderOption.LOCAL_OLLAMA to AiProviderConfig(
                    baseUrl = "http://192.168.1.10:11434",
                    modelName = "qwen3.5:2b"
                )
            )
        )
        assertTrue(status is AiProviderStatus.Disconnected)
    }

    @Test
    fun ollama_realLanIpVerified_reportsLocalTrue() {
        val status = gateway().getStatus(
            option = AiProviderOption.LOCAL_OLLAMA,
            modelLabel = "qwen3.5:2b",
            configs = mapOf(
                AiProviderOption.LOCAL_OLLAMA to AiProviderConfig(
                    baseUrl = "http://192.168.1.42:11434",
                    modelName = "qwen3.5:2b",
                    lastTestedOk = true,
                    lastTestMessage = "OK"
                )
            )
        )
        assertTrue(status is AiProviderStatus.Verified)
        assertTrue((status as AiProviderStatus.Verified).isLocal)
    }
}
