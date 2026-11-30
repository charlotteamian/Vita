package com.vita.healthtracker.data.ai

import com.vita.healthtracker.data.prefs.SettingsPreferences

/**
 * Execution abstraction for generating structured AI health insights.
 * Currently backed by [DirectApiInsightProvider] over HTTPS with user-supplied API keys.
 */
interface AiInsightProvider {
    suspend fun analyze(payload: AiAnalysisPayload): AiInsight
}

/**
 * Compatibility shim kept for Wave 1 compilation; delegates unconditionally to the direct HTTPS provider.
 */
@Deprecated("LAN bridge removed; pass DirectApiInsightProvider directly")
class ModeRoutingInsightProvider(
    @Suppress("UNUSED_PARAMETER") prefs: SettingsPreferences,
    @Suppress("UNUSED_PARAMETER") lan: AiInsightProvider,
    private val api: AiInsightProvider,
) : AiInsightProvider {
    override suspend fun analyze(payload: AiAnalysisPayload): AiInsight = api.analyze(payload)
}

/**
 * Compatibility shim kept for Wave 1 compilation; delegates to [DirectApiInsightProvider] with zero cleartext HTTP.
 */
@Deprecated("LAN bridge removed; use DirectApiInsightProvider directly")
class LanBridgeInsightProvider(
    prefs: SettingsPreferences,
) : AiInsightProvider {
    private val delegate = DirectApiInsightProvider(prefs)
    override suspend fun analyze(payload: AiAnalysisPayload): AiInsight = delegate.analyze(payload)
}
