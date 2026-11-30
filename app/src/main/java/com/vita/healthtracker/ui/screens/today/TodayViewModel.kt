package com.vita.healthtracker.ui.screens.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vita.healthtracker.data.ai.AiInsight
import com.vita.healthtracker.data.ai.AiInsightManager
import com.vita.healthtracker.data.local.entity.BodyBatterySample
import com.vita.healthtracker.data.local.entity.CycleEntry
import com.vita.healthtracker.data.local.entity.DailyHealthSnapshot
import com.vita.healthtracker.data.local.entity.ExerciseSession
import com.vita.healthtracker.data.local.entity.HabitCheckIn
import com.vita.healthtracker.data.local.entity.HabitDefinition
import com.vita.healthtracker.data.local.entity.MoodEntry
import com.vita.healthtracker.data.local.entity.SleepSession
import com.vita.healthtracker.data.prefs.SettingsPreferences
import com.vita.healthtracker.data.prefs.UnitSystem
import com.vita.healthtracker.data.repository.CycleRepository
import com.vita.healthtracker.data.repository.HabitRepository
import com.vita.healthtracker.data.repository.HealthRepository
import com.vita.healthtracker.data.repository.MoodRepository
import com.vita.healthtracker.data.sync.SyncCoordinator
import com.vita.healthtracker.data.sync.SyncUiStatus
import com.vita.healthtracker.domain.AnomalyCategory
import com.vita.healthtracker.domain.AnomalyEvent
import com.vita.healthtracker.domain.AnomalyEventEngine
import com.vita.healthtracker.domain.DailyBrief
import com.vita.healthtracker.domain.DailyBriefAnalyzer
import com.vita.healthtracker.domain.ExerciseClassifier
import com.vita.healthtracker.domain.HomeMetric
import com.vita.healthtracker.domain.ReadinessEngine
import com.vita.healthtracker.domain.ScoreMetric
import com.vita.healthtracker.domain.StatusScore
import com.vita.healthtracker.domain.TrendAnalyzer
import com.vita.healthtracker.domain.TrendReport
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TodayUiState(
    val date: LocalDate = LocalDate.now(),
    val daily: DailyHealthSnapshot? = null,
    val lastSleep: SleepSession? = null,
    val exercises: List<ExerciseSession> = emptyList(),
    val bodyBatterySamples: List<BodyBatterySample> = emptyList(),
    val syncing: Boolean = false,
    val syncFraction: Float = 0f,
    val syncPhase: String = "",
    val syncProcessed: Int = 0,
    val syncTotal: Int = 0,
    val lastSyncedAt: Instant? = null,
    val syncMessage: String? = null,
    /** 今日状态分 + 洞察 (跨维度恢复评分引擎输出); 无可评分数据时为 null。 */
    val readiness: StatusScore? = null,
    /** 首页首屏简报: 一句判断、一条建议、三个依据和连续变化。 */
    val dailyBrief: DailyBrief? = null,
    /** 满足持续时间、偏离幅度和样本量门槛的本地预警事件。 */
    val anomalyEvents: List<AnomalyEvent> = emptyList(),
    /** 月度身体趋势 (近30天 vs 上个30天), 供洞察引擎判断持续走弱; 样本不足为 null。 */
    val monthTrend: TrendReport? = null,
    /** 用户在设置里勾选要在首页展示的数据项 (HomeMetric.key)。 */
    val enabledMetrics: Set<String> = HomeMetric.DEFAULT_KEYS,
    /** 单位制偏好 (公制 / 英制)。 */
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    /** 是否已配置可用的直连 AI 服务。 */
    val isAiConfigured: Boolean = false,
    /** 是否已同意首次 AI 隐私说明。 */
    val aiConsentAccepted: Boolean = false,
) {
    /** 是否停留在「今天」, 用于决定是否显示「回到今日」。 */
    val isToday: Boolean get() = date == LocalDate.now()
}

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(
    private val repo: HealthRepository,
    private val prefs: SettingsPreferences,
    private val syncCoordinator: SyncCoordinator,
    private val habitRepo: HabitRepository,
    private val moodRepo: MoodRepository,
    private val cycleRepo: CycleRepository,
    private val aiManager: AiInsightManager,
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())

    // ─── AI 今日解读: 状态在 manager (app scope), 离开页面分析不中断 ───
    val aiTodayStatus: StateFlow<AiInsightManager.Status> = aiManager.todayStatus
    val aiTodayInsight: StateFlow<AiInsight?> = aiManager.todayInsight
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun requestAiToday() = aiManager.requestTodayAnalysis()
    fun cancelTodayAnalysis() = aiManager.cancelTodayAnalysis()
    fun cancelAiToday() = cancelTodayAnalysis()

    fun acceptAiConsent() {
        viewModelScope.launch { prefs.setAiConsentAccepted(true) }
    }

    fun acceptAiConsentAndAnalyze() {
        viewModelScope.launch {
            prefs.setAiConsentAccepted(true)
            aiManager.requestTodayAnalysis()
        }
    }

    val state: StateFlow<TodayUiState> = run {
        val zone = ZoneId.systemDefault()
        val historyStartInstant = HISTORY_START.atStartOfDay(zone).toInstant()

        // 全量历史流独立于 _selectedDate 只订阅一次，切日期不再重复查全库或重复执行 O(N²) 去重。
        val fullHistoryFlow = combine(
            repo.dailyRange(HISTORY_START, MAX_DATE),
            repo.sleepRange(historyStartInstant, MAX_INSTANT),
        ) { historyDaily, historySleep ->
            BaselineData(historyDaily, historySleep)
        }

        val fullLifestyleFlow = combine(
            habitRepo.observeActiveHabits(),
            habitRepo.observeCheckIns(HISTORY_START, MAX_DATE),
            moodRepo.observeRange(HISTORY_START, MAX_DATE),
            cycleRepo.observeRange(HISTORY_START, MAX_DATE),
            prefs.cycleTrackingEnabled,
        ) { habits, checkIns, moods, cycles, cycleEnabled ->
            LifestyleData(
                habits = habits,
                checkIns = checkIns,
                moods = moods,
                cycles = if (cycleEnabled) cycles else emptyList(),
            )
        }

        // 仅选中日期的运动与身体电量按单日窗口查询，轻量且即时。
        val selectedDayExtrasFlow = _selectedDate.flatMapLatest { date ->
            val dayStart = date.atStartOfDay(zone).toInstant()
            val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant()
            combine(
                repo.exerciseRange(dayStart, dayEnd),
                repo.bodyBatteryRange(dayStart, dayEnd),
            ) { exercises, bodyBattery ->
                SelectedDayExtras(date, exercises, bodyBattery)
            }
        }

        val syncFlow = combine(
            syncCoordinator.status,
            repo.observeLastSyncedAt(),
        ) { sync, syncedAt ->
            SyncInfo(sync, syncedAt)
        }

        val prefsFlow = combine(
            prefs.homeMetrics,
            prefs.hideShortNightWalks,
            prefs.unitSystem,
            prefs.aiConsentAccepted,
            aiManager.isConfiguredFlow,
        ) { metrics, hideShortNightWalks, unitSystem, aiConsentAccepted, isAiConfigured ->
            TodayPrefs(
                enabledMetrics = metrics,
                hideShortNightWalks = hideShortNightWalks,
                unitSystem = unitSystem,
                aiConsentAccepted = aiConsentAccepted,
                isAiConfigured = isAiConfigured,
            )
        }

        combine(
            selectedDayExtrasFlow,
            fullHistoryFlow,
            fullLifestyleFlow,
            syncFlow,
            prefsFlow,
        ) { dayExtras, fullHistory, fullLifestyle, syncInfo, todayPrefs ->
            val date = dayExtras.date
            val dateStr = date.toString()
            val dayEndMs = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

            val dayDaily = fullHistory.daily.firstOrNull { it.date == dateStr }
            val historyDaily = fullHistory.daily.filter { it.date < dateStr }
            val historySleep = fullHistory.sleeps.filter { it.startEpochMs < dayEndMs }

            // B-H5: 主睡眠按时长取最长一段，避免午睡盖掉夜间主睡眠。
            val selectedSleep = fullHistory.sleeps
                .filter { it.totalMinutes > 0 && sleepDisplayDate(it, zone) == date }
                .maxByOrNull { it.totalMinutes }

            val visibleExercises = dayExtras.exercises
                .filter { ExerciseClassifier.shouldShowInStats(it, zone, todayPrefs.hideShortNightWalks) }
                .sortedByDescending { it.startEpochMs }

            val sixtyAgo = date.minusDays(BASELINE_DAYS).toString()
            val baselineDaily = historyDaily.filter { it.date in sixtyAgo..dateStr }
            val sleepCutoffMs = date.minusDays(BASELINE_DAYS).atStartOfDay(zone).toInstant().toEpochMilli()
            val baselineSleep = historySleep.filter { it.endEpochMs >= sleepCutoffMs }
            val monthTrend = TrendAnalyzer.analyze(
                TrendAnalyzer.TrendWindow.MONTH, date, historyDaily, historySleep, zone,
            )
            val readiness = ReadinessEngine.evaluate(
                date = dateStr,
                today = dayDaily,
                lastSleep = selectedSleep,
                baselineDaily = baselineDaily,
                baselineSleep = baselineSleep,
                zone = zone,
                monthTrend = monthTrend,
            )
            val dailyBrief = readiness?.let {
                DailyBriefAnalyzer.analyze(
                    date = date,
                    score = it,
                    today = dayDaily,
                    lastSleep = selectedSleep,
                    historyDaily = historyDaily,
                    historySleep = historySleep,
                    monthTrend = monthTrend,
                    zone = zone,
                )
            }
            val anomalyEvents = filterRepeatedEvents(
                readiness = readiness,
                events = AnomalyEventEngine.detect(
                    date = date,
                    today = dayDaily,
                    lastSleep = selectedSleep,
                    historyDaily = historyDaily,
                    historySleep = historySleep,
                    habits = fullLifestyle.habits,
                    habitCheckIns = fullLifestyle.checkIns.filter { it.date <= dateStr },
                    moods = fullLifestyle.moods.filter { it.date <= dateStr },
                    cycleEntries = fullLifestyle.cycles.filter { it.date <= dateStr },
                    zone = zone,
                ),
            )
            val sync = syncInfo.status
            TodayUiState(
                date = date,
                daily = dayDaily,
                lastSleep = selectedSleep,
                exercises = visibleExercises,
                bodyBatterySamples = dayExtras.bodyBattery,
                syncing = sync.running,
                syncFraction = sync.fraction,
                syncPhase = sync.phase,
                syncProcessed = sync.processed,
                syncTotal = sync.total,
                lastSyncedAt = syncInfo.lastSyncedAt,
                syncMessage = sync.message,
                readiness = readiness,
                dailyBrief = dailyBrief,
                anomalyEvents = anomalyEvents,
                monthTrend = monthTrend,
                enabledMetrics = todayPrefs.enabledMetrics,
                unitSystem = todayPrefs.unitSystem,
                isAiConfigured = todayPrefs.isAiConfigured,
                aiConsentAccepted = todayPrefs.aiConsentAccepted,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())
    }

    /**
     * 触发一次同步。走应用级协调器(佳明 + Health Connect 一起), 跑在应用作用域上,
     * 切页/退出当前页都不会中断。
     * @param days 回溯天数; null = 增量。
     */
    fun sync(days: Long? = null) {
        syncCoordinator.start(
            days = days,
            includeGarmin = true,
            includeHealthConnect = true,
            refreshGarminDetails = true,
        )
    }

    /** 中途停止同步。 */
    fun stopSync() {
        syncCoordinator.stop()
    }

    fun previousDay() {
        _selectedDate.value = _selectedDate.value.minusDays(1)
    }

    fun nextDay() {
        val tomorrow = _selectedDate.value.plusDays(1)
        if (!tomorrow.isAfter(LocalDate.now())) _selectedDate.value = tomorrow
    }

    fun jumpToToday() {
        _selectedDate.value = LocalDate.now()
    }

    fun clearMessage() { syncCoordinator.clearMessage() }

    private fun filterRepeatedEvents(
        readiness: StatusScore?,
        events: List<AnomalyEvent>,
    ): List<AnomalyEvent> {
        if (readiness == null || events.isEmpty()) return events
        val highlightedMetrics = buildSet {
            readiness.limits.mapNotNullTo(this) { it.metric }
            readiness.weakest
                ?.takeIf { it.subScore < 55 }
                ?.let { add(it.metric) }
        }
        return events
            .filterNot { event ->
                event.category == AnomalyCategory.RESPIRATORY &&
                    (ScoreMetric.SPO2 in highlightedMetrics || ScoreMetric.RESPIRATION in highlightedMetrics)
            }
            .filterNot { event ->
                event.category == AnomalyCategory.SLEEP && ScoreMetric.SLEEP in highlightedMetrics
            }
    }

    private fun sleepDisplayDate(sleep: SleepSession, zone: ZoneId): LocalDate? =
        runCatching {
            val end = Instant.ofEpochMilli(sleep.endEpochMs).atZone(zone).toLocalDate()
            val start = Instant.ofEpochMilli(sleep.startEpochMs).atZone(zone).toLocalDate()
            if (sleep.endEpochMs > sleep.startEpochMs) end else start
        }.getOrNull()

    private data class SelectedDayExtras(
        val date: LocalDate,
        val exercises: List<ExerciseSession>,
        val bodyBattery: List<BodyBatterySample>,
    )

    private data class BaselineData(
        val daily: List<DailyHealthSnapshot>,
        val sleeps: List<SleepSession>,
    )

    private data class LifestyleData(
        val habits: List<HabitDefinition>,
        val checkIns: List<HabitCheckIn>,
        val moods: List<MoodEntry>,
        val cycles: List<CycleEntry>,
    )

    private data class SyncInfo(
        val status: SyncUiStatus,
        val lastSyncedAt: Instant?,
    )

    private data class TodayPrefs(
        val enabledMetrics: Set<String>,
        val hideShortNightWalks: Boolean,
        val unitSystem: UnitSystem,
        val aiConsentAccepted: Boolean,
        val isAiConfigured: Boolean,
    )

    private companion object {
        const val BASELINE_DAYS = 60L
        val HISTORY_START: LocalDate = LocalDate.of(1900, 1, 1)
        val MAX_DATE: LocalDate = LocalDate.of(9999, 12, 31)
        val MAX_INSTANT: Instant = Instant.ofEpochMilli(Long.MAX_VALUE)
    }
}
