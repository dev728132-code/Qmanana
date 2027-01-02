package com.example

import com.example.youtube.YouTubeChannelQuery
import com.example.youtube.parseYouTubeChannelQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeQueryParserTest {

    @Test
    fun blankInput_returnsNull() {
        assertNull(parseYouTubeChannelQuery("   "))
    }

    @Test
    fun fullHandleUrl_withQueryParams_parsesHandle() {
        val q = parseYouTubeChannelQuery("https://www.youtube.com/@CodeWithNitish?si=abc123")
        assertEquals(YouTubeChannelQuery.ByHandle("@CodeWithNitish"), q)
    }

    @Test
    fun fullChannelIdUrl_parsesChannelId() {
        val q = parseYouTubeChannelQuery("https://youtube.com/channel/UC1234567890abcdefghij/")
        assertEquals(YouTubeChannelQuery.ByChannelId("UC1234567890abcdefghij"), q)
    }

    @Test
    fun legacyUserUrl_parsesUsername() {
        val q = parseYouTubeChannelQuery("https://www.youtube.com/user/ExampleCreator")
        assertEquals(YouTubeChannelQuery.ByUsername("ExampleCreator"), q)
    }

    @Test
    fun bareChannelId_parsesChannelId() {
        val q = parseYouTubeChannelQuery("UC1234567890abcdefghij")
        assertEquals(YouTubeChannelQuery.ByChannelId("UC1234567890abcdefghij"), q)
    }

    @Test
    fun bareHandle_parsesHandle() {
        val q = parseYouTubeChannelQuery("  @mychannel  ")
        assertEquals(YouTubeChannelQuery.ByHandle("@mychannel"), q)
    }

    @Test
    fun plainNameWithSpaces_parsesSearch() {
        val q = parseYouTubeChannelQuery("Code With Nitish")
        assertEquals(YouTubeChannelQuery.BySearch("Code With Nitish"), q)
    }
}
