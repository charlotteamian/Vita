package com.vita.healthtracker.data.ai

import kotlinx.serialization.Serializable

/**
 * Aggregated health payload sent to the user's configured AI provider for analysis.
 * Field names are kept compact to reduce token usage across multi-month windows.
 * Excludes raw heart-rate/stress curves, Garmin raw JSON, and workout free-text notes;
 * mood notes (moods[].moments[].note) are included for context.
 */
@Serializable
data class AiAnalysisPayload(
    val generatedAt: String,
    val zone: String,
    /** Recent detail window size in days (14/90/365). */
    val windowDays: Int? = null,
    /** [FOCUS_TODAY] for Today's quick briefing; null for standard multi-month trend analysis. */
    val focus: String? = null,
    /** Multi-year compressed summary; omitted for quarter/year-only analyses. */
    val longTerm: AiLongTermSummary? = null,
    val daily: List<AiDailyMetric> = emptyList(),
    val sleeps: List<AiNightSleep> = emptyList(),
    val exercises: List<AiExercise> = emptyList(),
    val cycle: List<AiCycleDay> = emptyList(),
    val moods: List<AiMoodDay> = emptyList(),
    val habits: List<AiHabit> = emptyList(),
) {
    companion object {
        const val FOCUS_TODAY = "today"
    }
}

@Serializable
data class AiDailyMetric(
    val d: String,
    val steps: Long? = null,
    val km: Double? = null,
    val kcal: Int? = null,
    val avgHr: Int? = null,
    val rhr: Int? = null,
    val hrv: Int? = null,
    val stress: Int? = null,
    val bbHigh: Int? = null,
    val bbLow: Int? = null,
    val spo2: Int? = null,
    val resp: Double? = null,
    val weight: Double? = null,
)

/** Main nightly sleep session attributed to wake date. */
@Serializable
data class AiNightSleep(
    val d: String,
    val start: String? = null,
    val min: Long,
    val deep: Long? = null,
    val light: Long? = null,
    val rem: Long? = null,
    val awake: Long? = null,
    val score: Int? = null,
)

@Serializable
data class AiExercise(
    val d: String,
    val type: String,
    val min: Long,
    val km: Double? = null,
    val kcal: Int? = null,
    val avgHr: Int? = null,
    val te: Double? = null,
)

@Serializable
data class AiCycleDay(
    val d: String,
    val flow: Int,
    val start: Boolean = false,
    val symptoms: String? = null,
)

/** Daily mood summary plus intraday mood check-ins (including user context notes). */
@Serializable
data class AiMoodDay(
    val d: String,
    val mood: String,
    val valence: Double? = null,
    val moments: List<AiMoodMoment> = emptyList(),
)

/** Single intraday mood moment with optional user-written context note. */
@Serializable
data class AiMoodMoment(
    val t: String,
    val mood: String,
    val note: String? = null,
)

@Serializable
data class AiHabit(val name: String, val doneDates: List<String> = emptyList())

@Serializable
data class AiLongTermSummary(
    val from: String,
    val to: String,
    val trackedDays: Int,
    val years: List<AiLongTermYear> = emptyList(),
    val shifts: List<AiLongTermShift> = emptyList(),
)

@Serializable
data class AiLongTermYear(
    val y: Int,
    val days: Int = 0,
    val sleepNights: Int = 0,
    val sleepMin: Long? = null,
    val steps: Long? = null,
    val activeMin: Long? = null,
    val rhr: Int? = null,
    val hrv: Int? = null,
    val stress: Int? = null,
    val bbHigh: Int? = null,
    val spo2: Int? = null,
    val weight: Double? = null,
    val exerciseCount: Int = 0,
    val exerciseMin: Long? = null,
    val exerciseKm: Double? = null,
    val cycleStarts: Int = 0,
)

@Serializable
data class AiLongTermShift(
    val metric: String,
    val fromY: Int,
    val toY: Int,
    val from: Double,
    val to: Double,
    val delta: Double,
)

// ─────────────────────────────────────────────────────────────

@Serializable
data class AiInsightItem(val title: String, val body: String)

/** Structured insight returned by AI analysis, annotated with local metadata on save. */
@Serializable
data class AiInsight(
    val overall: String,
    val longTermFindings: List<AiInsightItem> = emptyList(),
    val recentPatterns: List<AiInsightItem> = emptyList(),
    val findings: List<AiInsightItem> = emptyList(),
    val actions: List<AiInsightItem> = emptyList(),
    val watch: List<String> = emptyList(),
    val model: String? = null,
    val analyzedAtEpochMs: Long = 0L,
    val daysCovered: Int = 0,
    val rangeKey: String? = null,
)

/** User-presentable exception thrown when AI analysis cannot complete. */
class AiInsightException(message: String, cause: Throwable? = null) : Exception(message, cause)
