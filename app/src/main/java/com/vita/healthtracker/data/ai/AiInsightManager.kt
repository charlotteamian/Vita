package com.vita.healthtracker.data.ai

import android.content.Context
import com.vita.healthtracker.data.local.entity.HabitCheckIn
import com.vita.healthtracker.data.local.entity.SleepSession
import com.vita.healthtracker.data.prefs.SettingsPreferences
import com.vita.healthtracker.data.repository.CycleRepository
import com.vita.healthtracker.data.repository.HabitRepository
import com.vita.healthtracker.data.repository.HealthRepository
import com.vita.healthtracker.data.repository.MoodRepository
import com.vita.healthtracker.domain.ExerciseClassifier
import com.vita.healthtracker.domain.MoodAggregator
import com.vita.healthtracker.domain.MoodCatalog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/**
 * Orchestrates AI health analysis: builds privacy-scoped payloads, delegates to [AiInsightProvider],
 * caches results locally in DataStore, and protects long-running requests with a foreground service.
 */
class AiInsightManager(
    context: Context,
    private val scope: CoroutineScope,
    private val prefs: SettingsPreferences,
    private val provider: AiInsightProvider,
    private val healthRepo: HealthRepository,
    private val habitRepo: HabitRepository,
    private val moodRepo: MoodRepository,
    private val cycleRepo: CycleRepository,
) {
    private val appContext = context.applicationContext

    sealed interface Status {
        data object Idle : Status
        data object Running : Status
        data class Failed(val message: String) : Status
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val stateLock = Any()

    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status.asStateFlow()
    private var requestJob: Job? = null
    private var requestToken: Long = 0L

    /** Today's quick briefing runs independently of trend analysis so they do not block each other. */
    private val _todayStatus = MutableStateFlow<Status>(Status.Idle)
    val todayStatus: StateFlow<Status> = _todayStatus.asStateFlow()
    private var todayJob: Job? = null
    private var todayToken: Long = 0L

    /** Foreground service reference count so parallel trend + today analyses share one service cleanly. */
    private val serviceUsers = AtomicInteger(0)

    /**
     * Emits true when the active AI provider preset has a non-blank encrypted API key,
     * a valid HTTPS base URL, and a non-blank model name.
     */
    val isConfiguredFlow: Flow<Boolean> = combine(
        prefs.aiApiPreset,
        prefs.aiApiBaseUrl,
        prefs.aiApiModel,
        prefs.activeAiApiKey,
    ) { presetId, customBaseUrl, customModel, apiKey ->
        val preset = AiApiPresets.byId(presetId)
        val effectiveUrl = customBaseUrl.trim().ifEmpty { preset.baseUrl }
        val effectiveModel = customModel.trim().ifEmpty { preset.defaultModel }
        apiKey.isNotBlank() &&
            effectiveModel.isNotBlank() &&
            DirectApiInsightProvider.isValidHttpsBaseUrl(effectiveUrl)
    }

    /**
     * Returns the last persisted insight for [range], falling back to the legacy single-slot cache
     * when it belongs to [range].
     */
    fun lastInsightFor(range: String): Flow<AiInsight?> =
        combine(
            prefs.aiLastInsightJson(range),
            prefs.legacyAiInsightJson,
        ) { perRange, legacy ->
            perRange?.let(::decodeInsight)
                ?: legacy?.let(::decodeInsight)
                    ?.takeIf { (it.rangeKey ?: SettingsPreferences.AI_RANGE_ALL) == range }
        }

    private fun decodeInsight(raw: String): AiInsight? =
        runCatching { json.decodeFromString(AiInsight.serializer(), raw) }.getOrNull()

    fun requestAnalysis() {
        val token: Long
        val released = AtomicBoolean(false)
        val releaseOnce = {
            if (released.compareAndSet(false, true)) releaseService()
        }
        synchronized(stateLock) {
            if (_status.value is Status.Running && requestJob?.isActive == true) return
            token = ++requestToken
            _status.value = Status.Running
            acquireService()
            val job = scope.launch {
                try {
                    val range = prefs.aiAnalysisRange.first()
                    val payload = buildPayload(range)
                    if (payload.daily.size < MIN_DAYS) {
                        throw AiInsightException("这个区间里有效记录只有 ${payload.daily.size} 天，先同步攒一点数据、或选更长的区间再分析。")
                    }
                    val insight = provider.analyze(payload).copy(
                        analyzedAtEpochMs = System.currentTimeMillis(),
                        daysCovered = payload.longTerm?.trackedDays ?: payload.daily.size,
                        rangeKey = range,
                    )
                    prefs.saveAiInsight(range, json.encodeToString(AiInsight.serializer(), insight))
                    synchronized(stateLock) {
                        if (requestToken == token) {
                            _status.value = Status.Idle
                        }
                    }
                } catch (e: CancellationException) {
                    synchronized(stateLock) {
                        if (requestToken == token) {
                            _status.value = Status.Failed("分析已停止")
                        }
                    }
                    throw e
                } catch (e: Exception) {
                    synchronized(stateLock) {
                        if (requestToken == token) {
                            _status.value = Status.Failed(e.message ?: "分析失败，稍后再试。")
                        }
                    }
                } finally {
                    releaseOnce()
                }
            }
            requestJob = job
            job.invokeOnCompletion {
                releaseOnce()
                synchronized(stateLock) {
                    if (requestJob === job) {
                        requestJob = null
                    }
                }
            }
        }
    }

    fun cancelAnalysis() {
        val jobToCancel: Job?
        synchronized(stateLock) {
            jobToCancel = requestJob
            requestJob = null
            if (_status.value is Status.Running) {
                requestToken++
                _status.value = Status.Failed("分析已停止")
            }
        }
        jobToCancel?.cancel()
    }

    fun clearError() {
        synchronized(stateLock) {
            if (_status.value is Status.Failed) _status.value = Status.Idle
        }
    }

    // ─── Today's Quick Analysis ──────────────────────────────

    /** Persisted last "Today's Status" briefing. */
    val todayInsight: Flow<AiInsight?> = lastInsightFor(SettingsPreferences.AI_RANGE_TODAY)

    /** Quick analysis focused on last night's sleep and the recent 3-7 day trajectory. */
    fun requestTodayAnalysis() {
        val token: Long
        val released = AtomicBoolean(false)
        val releaseOnce = {
            if (released.compareAndSet(false, true)) releaseService()
        }
        synchronized(stateLock) {
            if (_todayStatus.value is Status.Running && todayJob?.isActive == true) return
            token = ++todayToken
            _todayStatus.value = Status.Running
            acquireService()
            val job = scope.launch {
                try {
                    val payload = buildPayload(
                        windowDays = TODAY_WINDOW_DAYS,
                        includeLongTerm = false,
                        cycleWindowDays = TODAY_CYCLE_WINDOW_DAYS,
                        focus = AiAnalysisPayload.FOCUS_TODAY,
                    )
                    if (payload.daily.size < MIN_TODAY_DAYS) {
                        throw AiInsightException("近两周有效记录只有 ${payload.daily.size} 天，先同步几天数据再分析。")
                    }
                    val insight = provider.analyze(payload).copy(
                        analyzedAtEpochMs = System.currentTimeMillis(),
                        daysCovered = payload.daily.size,
                        rangeKey = SettingsPreferences.AI_RANGE_TODAY,
                    )
                    prefs.saveAiInsight(
                        SettingsPreferences.AI_RANGE_TODAY,
                        json.encodeToString(AiInsight.serializer(), insight),
                    )
                    synchronized(stateLock) {
                        if (todayToken == token) {
                            _todayStatus.value = Status.Idle
                        }
                    }
                } catch (e: CancellationException) {
                    synchronized(stateLock) {
                        if (todayToken == token) {
                            _todayStatus.value = Status.Failed("分析已停止")
                        }
                    }
                    throw e
                } catch (e: Exception) {
                    synchronized(stateLock) {
                        if (todayToken == token) {
                            _todayStatus.value = Status.Failed(e.message ?: "分析失败，稍后再试。")
                        }
                    }
                } finally {
                    releaseOnce()
                }
            }
            todayJob = job
            job.invokeOnCompletion {
                releaseOnce()
                synchronized(stateLock) {
                    if (todayJob === job) {
                        todayJob = null
                    }
                }
            }
        }
    }

    fun cancelTodayAnalysis() {
        val jobToCancel: Job?
        synchronized(stateLock) {
            jobToCancel = todayJob
            todayJob = null
            if (_todayStatus.value is Status.Running) {
                todayToken++
                _todayStatus.value = Status.Failed("分析已停止")
            }
        }
        jobToCancel?.cancel()
    }

    fun clearTodayError() {
        synchronized(stateLock) {
            if (_todayStatus.value is Status.Failed) _todayStatus.value = Status.Idle
        }
    }

    private fun acquireService() {
        if (serviceUsers.incrementAndGet() == 1) AiInsightForegroundService.start(appContext)
    }

    private fun releaseService() {
        if (serviceUsers.decrementAndGet() <= 0) {
            serviceUsers.set(0)
            AiInsightForegroundService.stop(appContext)
        }
    }

    /**
     * Builds the aggregated health summary payload sent to the user's configured AI provider.
     * Excludes raw sensor curves, Garmin raw JSON, and workout free-text notes; includes user mood
     * notes and (only when enabled) menstrual cycle records.
     */
    private suspend fun buildPayload(range: String): AiAnalysisPayload = buildPayload(
        windowDays = if (range == SettingsPreferences.AI_RANGE_QUARTER) QUARTER_WINDOW_DAYS else DAILY_WINDOW_DAYS,
        includeLongTerm = range == SettingsPreferences.AI_RANGE_ALL,
        cycleWindowDays = null,
        focus = null,
    )

    private suspend fun buildPayload(
        windowDays: Long,
        includeLongTerm: Boolean,
        cycleWindowDays: Long?,
        focus: String?,
    ): AiAnalysisPayload {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val dailyStart = today.minusDays(windowDays)
        val longTermStart = today.minusYears(LONG_TERM_WINDOW_YEARS)
        val exerciseStart = today.minusDays(minOf(EXERCISE_WINDOW_DAYS, windowDays))
        val cycleStart = today.minusDays(
            cycleWindowDays ?: if (includeLongTerm) CYCLE_WINDOW_DAYS else maxOf(windowDays, 365L)
        )
        val cycleTrackingEnabled = prefs.cycleTrackingEnabled.first()

        val historyStart = if (includeLongTerm) longTermStart else dailyStart
        val historyStartInstant = historyStart.atStartOfDay(zone).toInstant()
        // Query sleep starting 1 day earlier so overnight sleep waking on historyStart (Day 1) is preserved.
        val sleepQueryStartInstant = historyStart.minusDays(1).atStartOfDay(zone).toInstant()
        val endInstant = today.plusDays(1).atStartOfDay(zone).toInstant()
        val hhmm = DateTimeFormatter.ofPattern("HH:mm")

        val historyDaily = healthRepo.dailyRange(historyStart, today).first()
        val historySleeps = healthRepo.sleepRange(sleepQueryStartInstant, endInstant).first()
        val historyExercises = healthRepo.exerciseRange(historyStartInstant, endInstant).first()
            .filter { !it.isDeleted && ExerciseClassifier.shouldShowInStats(it, zone) }
        val historyCycles = if (cycleTrackingEnabled) {
            cycleRepo.observeRange(minOf(historyStart, cycleStart), today).first()
        } else {
            emptyList()
        }

        val daily = historyDaily
            .filter { it.date >= dailyStart.toString() }
            .filter { s ->
                s.steps > 0 || s.hrv != null || s.restingHeartRate != null ||
                    s.avgHeartRate != null || s.avgStress != null || s.weightKg != null
            }
            .map { s ->
                AiDailyMetric(
                    d = s.date,
                    steps = s.steps.takeIf { it > 0 },
                    km = s.distanceMeters?.let { (it / 100.0).roundToInt() / 10.0 },
                    kcal = s.activeCalories?.roundToInt(),
                    avgHr = s.avgHeartRate,
                    rhr = s.restingHeartRate,
                    hrv = s.hrv,
                    stress = s.avgStress,
                    bbHigh = s.bodyBatteryHigh,
                    bbLow = s.bodyBatteryLow,
                    spo2 = s.avgSpo2,
                    resp = s.avgRespiration?.let { (it * 10).roundToInt() / 10.0 },
                    weight = s.weightKg?.let { (it * 10).roundToInt() / 10.0 },
                )
            }

        // Main sleep per night attributed to wake date, keeping the longest valid session per wake date.
        val sleeps = historySleeps
            .filter { it.totalMinutes in 1..960 }
            .groupBy { sleepDisplayDate(it, zone) }
            .mapNotNull { (date, sessions) ->
                val main = sessions.maxByOrNull { it.totalMinutes } ?: return@mapNotNull null
                date ?: return@mapNotNull null
                if (date < dailyStart || date > today) return@mapNotNull null
                AiNightSleep(
                    d = date.toString(),
                    start = Instant.ofEpochMilli(main.startEpochMs).atZone(zone).toLocalTime().format(hhmm),
                    min = main.totalMinutes,
                    deep = main.deepMinutes.takeIf { it > 0 },
                    light = main.lightMinutes.takeIf { it > 0 },
                    rem = main.remMinutes.takeIf { it > 0 },
                    awake = main.awakeMinutes.takeIf { it > 0 },
                    score = main.sleepScore,
                )
            }
            .sortedBy { it.d }

        val exercises = historyExercises
            .filter {
                val date = Instant.ofEpochMilli(it.startEpochMs).atZone(zone).toLocalDate()
                date >= exerciseStart && date <= today
            }
            .map { e ->
                AiExercise(
                    d = Instant.ofEpochMilli(e.startEpochMs).atZone(zone).toLocalDate().toString(),
                    type = e.customCategory ?: e.type,
                    min = e.durationMinutes,
                    km = e.distanceMeters?.let { (it / 100.0).roundToInt() / 10.0 }?.takeIf { it > 0 },
                    kcal = e.activeCalories?.roundToInt(),
                    avgHr = e.avgHeartRate,
                    te = e.trainingEffect,
                )
            }

        val cycle = if (cycleTrackingEnabled) {
            historyCycles
                .filter { it.date >= cycleStart.toString() }
                .filter { it.flow > 0 || it.isPeriodStart || !it.symptomsCsv.isNullOrBlank() }
                .map { c ->
                    AiCycleDay(
                        d = c.date,
                        flow = c.flow,
                        start = c.isPeriodStart,
                        symptoms = c.symptomsCsv?.takeIf { it.isNotBlank() },
                    )
                }
        } else {
            emptyList()
        }

        // Daily mood summary + intraday moments (including user-written context notes).
        val moods = MoodAggregator.daily(moodRepo.observeRange(dailyStart, today).first(), zone)
            .toSortedMap()
            .map { (date, day) ->
                AiMoodDay(
                    d = date.toString(),
                    mood = MoodCatalog.byId(day.dominantMoodId)?.label ?: day.dominantMoodId,
                    valence = (day.avgValence * 10).roundToInt() / 10.0,
                    moments = day.moments.map { m ->
                        AiMoodMoment(
                            t = m.time.format(hhmm),
                            mood = MoodCatalog.byId(m.moodId)?.label ?: m.moodId,
                            note = m.note.takeIf { it.isNotBlank() },
                        )
                    },
                )
            }

        val habitDefs = habitRepo.observeActiveHabits().first()
        val checkIns = habitRepo.observeCheckIns(exerciseStart, today).first()
            .filter { it.status == HabitCheckIn.StatusDone }
            .groupBy { it.habitId }
        val habits = habitDefs.mapNotNull { def ->
            val dates = checkIns[def.id]?.map { it.date }?.sorted() ?: return@mapNotNull null
            AiHabit(name = def.name, doneDates = dates)
        }

        val longTermSleeps = if (includeLongTerm) {
            historySleeps.filter { sleep ->
                val wakeDate = sleepDisplayDate(sleep, zone)
                wakeDate != null && wakeDate >= historyStart && wakeDate <= today
            }
        } else {
            emptyList()
        }

        return AiAnalysisPayload(
            generatedAt = today.toString(),
            zone = zone.id,
            windowDays = windowDays.toInt(),
            focus = focus,
            daily = daily,
            sleeps = sleeps,
            exercises = exercises,
            cycle = cycle,
            moods = moods,
            habits = habits,
            longTerm = if (includeLongTerm) {
                AiLongTermSummaryBuilder.build(
                    daily = historyDaily,
                    sleeps = longTermSleeps,
                    exercises = historyExercises,
                    cycles = historyCycles,
                    zone = zone,
                )
            } else {
                null
            },
        )
    }

    private fun sleepDisplayDate(sleep: SleepSession, zone: ZoneId): LocalDate? = when {
        sleep.endEpochMs > sleep.startEpochMs ->
            Instant.ofEpochMilli(sleep.endEpochMs).atZone(zone).toLocalDate()
        sleep.startEpochMs > 0 ->
            Instant.ofEpochMilli(sleep.startEpochMs).atZone(zone).toLocalDate()
        else -> null
    }

    companion object {
        private const val DAILY_WINDOW_DAYS = 365L
        private const val QUARTER_WINDOW_DAYS = 90L
        private const val LONG_TERM_WINDOW_YEARS = 10L
        private const val EXERCISE_WINDOW_DAYS = 180L
        private const val CYCLE_WINDOW_DAYS = 730L
        private const val MIN_DAYS = 7

        private const val TODAY_WINDOW_DAYS = 14L
        private const val TODAY_CYCLE_WINDOW_DAYS = 90L
        private const val MIN_TODAY_DAYS = 3
    }
}
