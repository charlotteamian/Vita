package com.vita.healthtracker.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectApiInsightProviderTest {

    @Test
    fun `normalizeBaseUrl rejects cleartext http and non-https schemes`() {
        val rejected = listOf(
            "http://api.openai.com/v1",
            "HTTP://192.168.1.5:8787",
            "http://localhost:8080/v1",
            "ftp://api.example.com/v1",
            "ws://api.example.com/v1",
            "   ",
        )
        rejected.forEach { raw ->
            assertThrows("Expected rejection for $raw", AiInsightException::class.java) {
                DirectApiInsightProvider.normalizeBaseUrl(raw)
            }
            assertFalse("Expected invalid HTTPS URL for $raw", DirectApiInsightProvider.isValidHttpsBaseUrl(raw))
        }
    }

    @Test
    fun `normalizeBaseUrl accepts https and defaults bare host to https`() {
        assertEquals(
            "https://api.deepseek.com/v1",
            DirectApiInsightProvider.normalizeBaseUrl("https://api.deepseek.com/v1/"),
        )
        assertEquals(
            "https://api.openai.com/v1",
            DirectApiInsightProvider.normalizeBaseUrl("  api.openai.com/v1/ "),
        )
        assertTrue(DirectApiInsightProvider.isValidHttpsBaseUrl("https://api.anthropic.com"))
    }

    @Test
    fun `anthropic endpoint strips trailing v1 before appending v1 messages`() {
        assertEquals(
            "https://api.anthropic.com/v1/messages",
            DirectApiInsightProvider.resolveEndpointUrl("https://api.anthropic.com", AiApiDialect.ANTHROPIC),
        )
        assertEquals(
            "https://api.anthropic.com/v1/messages",
            DirectApiInsightProvider.resolveEndpointUrl("https://api.anthropic.com/", AiApiDialect.ANTHROPIC),
        )
        assertEquals(
            "https://api.anthropic.com/v1/messages",
            DirectApiInsightProvider.resolveEndpointUrl("https://api.anthropic.com/v1", AiApiDialect.ANTHROPIC),
        )
        assertEquals(
            "https://api.anthropic.com/v1/messages",
            DirectApiInsightProvider.resolveEndpointUrl("https://api.anthropic.com/v1/", AiApiDialect.ANTHROPIC),
        )
        assertEquals(
            "https://proxy.example.com/claude/v1/messages",
            DirectApiInsightProvider.resolveEndpointUrl("https://proxy.example.com/claude/v1", AiApiDialect.ANTHROPIC),
        )
    }

    @Test
    fun `openai endpoint appends chat completions`() {
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            DirectApiInsightProvider.resolveEndpointUrl("https://api.openai.com/v1/", AiApiDialect.OPENAI),
        )
    }

    @Test
    fun `extractJsonObject strips markdown fences and surrounding text`() {
        val raw = """
            Here is your summary:
            ```json
            {"overall":"Good sleep trend"}
            ```
        """.trimIndent()
        assertEquals("""{"overall":"Good sleep trend"}""", DirectApiInsightProvider.extractJsonObject(raw))
    }
}
