package com.example

import com.example.ai.NexoraAiService
import com.example.ai.computeSha256Hex
import com.example.ai.formatBytes
import com.example.ai.validateModelDownloadUrl
import com.example.ui.components.MarkdownBlock
import com.example.ui.components.parseMarkdownBlocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NexoraTransformationTest {

    @Test
    fun developerIdentityContainsDivyanshuSirAndNexoraAi() {
        val text = NexoraAiService.DEVELOPER_IDENTITY_RESPONSE
        assertTrue(text.contains("Divyanshu Sir"))
        assertTrue(text.contains("Nexora AI"))
        assertTrue(text.contains("visionary"))
    }

    @Test
    fun validateModelDownloadUrlChecksSchemeAndLoopback() {
        assertTrue(validateModelDownloadUrl("https://huggingface.co/example/model.gguf").isSuccess)
        assertTrue(validateModelDownloadUrl("").isFailure)
        assertTrue(validateModelDownloadUrl("ftp://example.com/model.gguf").isFailure)
        assertTrue(validateModelDownloadUrl("http://127.0.0.1:8080/model.gguf").isFailure)
        assertTrue(validateModelDownloadUrl("http://localhost:11434/model.gguf").isFailure)
    }

    @Test
    fun computeSha256HexMatchesKnownDigest() {
        val tempFile = File.createTempFile("nexora_sha_test", ".bin")
        try {
            tempFile.writeText("abc")
            assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                computeSha256Hex(tempFile)
            )
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun formatBytesProducesHumanReadableUnits() {
        assertEquals("512 B", formatBytes(512L))
        assertEquals("2 KB", formatBytes(2048L))
        assertEquals("1.5 MB", formatBytes((1.5 * 1024 * 1024).toLong()))
        assertEquals("2.00 GB", formatBytes(2L * 1024 * 1024 * 1024))
    }

    @Test
    fun parseMarkdownBlocksHandlesHeadingsBulletsQuotesAndCode() {
        val sample = """
            # Title
            Intro paragraph
            - First point
            2. Second point
            > Helpful note
            ```kotlin
            fun greet() = println("Hi")
            ```
        """.trimIndent()

        val blocks = parseMarkdownBlocks(sample)
        assertTrue(blocks.any { it is MarkdownBlock.Heading && it.level == 1 && it.text == "Title" })
        assertTrue(blocks.any { it is MarkdownBlock.Paragraph && it.text == "Intro paragraph" })
        assertTrue(blocks.any { it is MarkdownBlock.Bullet && it.marker == "•" && it.text == "First point" })
        assertTrue(blocks.any { it is MarkdownBlock.Bullet && it.marker == "2." && it.text == "Second point" })
        assertTrue(blocks.any { it is MarkdownBlock.Quote && it.text == "Helpful note" })
        assertTrue(
            blocks.any {
                it is MarkdownBlock.CodeBlock &&
                    it.language == "kotlin" &&
                    it.code.contains("fun greet()")
            }
        )
    }
}
