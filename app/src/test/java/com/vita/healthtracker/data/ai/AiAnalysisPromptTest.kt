package com.vita.healthtracker.data.ai

import java.util.Locale
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiAnalysisPromptTest {

    private val sampleData = """{"generatedAt":"2026-05-24","zone":"UTC","daily":[]}"""

    @Test
    fun `chinese prompts are gender-neutral and omit cycle when disabled`() {
        val trendPrompt = AiAnalysisPrompt.build(sampleData, includeCycle = false, locale = Locale.SIMPLIFIED_CHINESE)
        val todayPrompt = AiAnalysisPrompt.buildToday(sampleData, includeCycle = false, locale = Locale.SIMPLIFIED_CHINESE)

        listOf(trendPrompt, todayPrompt).forEach { prompt ->
            assertTrue(prompt.contains("简体中文"))
            assertFalse(prompt.contains("女性"))
            assertFalse(prompt.contains("她"))
            assertFalse(prompt.contains("月经"))
            assertFalse(prompt.contains("经期"))
            assertFalse(prompt.contains("cycle="))
            assertFalse(prompt.contains("cycleStarts"))
            assertTrue(prompt.contains(sampleData))
        }
    }

    @Test
    fun `chinese prompts include cycle context only when enabled`() {
        val trendPrompt = AiAnalysisPrompt.build(sampleData, includeCycle = true, locale = Locale.SIMPLIFIED_CHINESE)
        val todayPrompt = AiAnalysisPrompt.buildToday(sampleData, includeCycle = true, locale = Locale.SIMPLIFIED_CHINESE)

        assertTrue(trendPrompt.contains("cycle="))
        assertTrue(trendPrompt.contains("cycleStarts"))
        assertTrue(todayPrompt.contains("cycle="))
        assertTrue(todayPrompt.contains("周期"))
        assertFalse(trendPrompt.contains("女性"))
        assertFalse(todayPrompt.contains("她"))
    }

    @Test
    fun `english prompts adapt to english locale, remain gender-neutral, and gate cycle context`() {
        val withoutCycle = AiAnalysisPrompt.build(sampleData, includeCycle = false, locale = Locale.US)
        val todayWithoutCycle = AiAnalysisPrompt.buildToday(sampleData, includeCycle = false, locale = Locale.ENGLISH)
        val withCycle = AiAnalysisPrompt.build(sampleData, includeCycle = true, locale = Locale.US)
        val todayWithCycle = AiAnalysisPrompt.buildToday(sampleData, includeCycle = true, locale = Locale.US)

        listOf(withoutCycle, todayWithoutCycle, withCycle, todayWithCycle).forEach { prompt ->
            assertTrue(prompt.contains("English"))
            assertFalse(prompt.contains("简体中文"))
            assertFalse(prompt.lowercase(Locale.US).contains("female"))
            assertFalse(prompt.lowercase(Locale.US).contains("woman"))
            assertFalse(prompt.lowercase(Locale.US).contains(" she "))
            assertFalse(prompt.lowercase(Locale.US).contains(" her "))
            assertTrue(prompt.contains("\"overall\""))
            assertTrue(prompt.contains(sampleData))
        }

        listOf(withoutCycle, todayWithoutCycle).forEach { prompt ->
            assertFalse(prompt.contains("menstrual"))
            assertFalse(prompt.contains("cycle="))
            assertFalse(prompt.contains("cycleStarts"))
        }

        assertTrue(withCycle.contains("menstrual"))
        assertTrue(withCycle.contains("cycle="))
        assertTrue(withCycle.contains("cycleStarts"))
        assertTrue(todayWithCycle.contains("cycle phase"))
    }
}
