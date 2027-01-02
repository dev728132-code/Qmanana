package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.AiProviderConfig
import com.example.data.AiProviderOption
import com.example.data.NexoraLocalStore
import com.example.data.YouTubeChannelInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NexoraLocalStoreTest {

    @Test
    fun saveProviderConfig_invalidatesStaleLastTestedOk_whenCredentialsChange() {
        val store = NexoraLocalStore(ApplicationProvider.getApplicationContext())
        store.clearAll()

        store.saveProviderConfig(
            AiProviderOption.OPENAI_COMPATIBLE,
            AiProviderConfig(
                apiKey = "sk-old",
                baseUrl = "https://openrouter.ai/api/v1",
                modelName = "meta-llama/llama-3.3-70b-instruct:free",
                lastTestedOk = true,
                lastTestMessage = "Verified OK"
            )
        )

        val updated = store.saveProviderConfig(
            AiProviderOption.OPENAI_COMPATIBLE,
            AiProviderConfig(
                apiKey = "sk-new-untested",
                baseUrl = "https://openrouter.ai/api/v1",
                modelName = "meta-llama/llama-3.3-70b-instruct:free",
                lastTestedOk = true,
                lastTestMessage = "Verified OK"
            )
        )

        val savedCfg = updated[AiProviderOption.OPENAI_COMPATIBLE]!!
        assertNull(savedCfg.lastTestedOk)
        assertEquals("", savedCfg.lastTestMessage)
    }

    @Test
    fun saveVerifiedYouTubeChannel_persistsReadOnlyMetadata_only() {
        val store = NexoraLocalStore(ApplicationProvider.getApplicationContext())
        store.clearAll()

        val readOnly = YouTubeChannelInfo(
            channelId = "UC1234567890abcdefghij",
            title = "My Channel",
            handle = "@mychannel",
            thumbnailUrl = "https://example.com/thumb.png",
            subscriberCount = "1200",
            videoCount = "45",
            canUpload = false,
            connectionMode = "API Key (Read-Only)"
        )
        store.saveVerifiedYouTubeChannel(readOnly)
        val loaded = store.loadVerifiedYouTubeChannel()
        assertEquals("UC1234567890abcdefghij", loaded?.channelId)
        assertEquals("My Channel", loaded?.title)
        assertEquals(false, loaded?.canUpload)

        // OAuth upload sessions MUST NOT be persisted to disk
        store.saveVerifiedYouTubeChannel(null)
        val oauthSession = readOnly.copy(canUpload = true, connectionMode = "Google OAuth")
        store.saveVerifiedYouTubeChannel(oauthSession)
        assertNull(store.loadVerifiedYouTubeChannel())
    }
}
