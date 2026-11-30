package com.vita.healthtracker.data.ai

/**
 * Execution abstraction for generating structured AI health insights.
 * Backed by [DirectApiInsightProvider] over HTTPS with user-supplied API keys.
 */
interface AiInsightProvider {
    suspend fun analyze(payload: AiAnalysisPayload): AiInsight
}
