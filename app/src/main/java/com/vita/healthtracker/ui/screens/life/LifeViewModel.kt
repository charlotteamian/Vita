package com.vita.healthtracker.ui.screens.life

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vita.healthtracker.data.local.entity.CycleEntry
import com.vita.healthtracker.data.local.entity.HabitCheckIn
import com.vita.healthtracker.data.local.entity.HabitDefinition
import com.vita.healthtracker.data.local.entity.MoodEntry
import com.vita.healthtracker.data.local.entity.WeatherEntry
import com.vita.healthtracker.data.repository.CycleRepository
import com.vita.healthtracker.data.repository.HabitRepository
import com.vita.healthtracker.data.repository.MoodRepository
import com.vita.healthtracker.data.repository.WeatherRepository
import com.vita.healthtracker.domain.BayesianCycleModel
import com.vita.healthtracker.domain.CycleLogLogic
import com.vita.healthtracker.domain.CyclePeriod
import com.vita.healthtracker.domain.CyclePrediction
import com.vita.healthtracker.domain.CycleRecordType
import com.vita.healthtracker.domain.DayStatus
import com.vita.healthtracker.domain.HabitStreakCalculator
import com.vita.healthtracker.domain.Mood
import com.vita.healthtracker.domain.MoodAggregator
import com.vita.healthtracker.domain.MoodDaily
import com.vita.healthtracker.domain.MoodShape
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LifeUiState(
    val today: LocalDate = LocalDate.now(),
    val entries: List<CycleEntry> = emptyList(),
    val cyclePeriods: List<CyclePeriod> = emptyList(),
    val spottingEntries: List<CycleEntry> = emptyList(),
    val symptomOnlyEntries: List<CycleEntry> = emptyList(),
    val symptomOptions: List<String> = emptyList(),
    val moodDaily: Map<String, MoodDaily> = emptyMap(),
    /** 选择器可见的自定义情绪 (未归档)。 */
    val customMoods: List<Mood> = emptyList(),
    val weather: Map<String, WeatherEntry> = emptyMap(),
    val habits: List<HabitDefinition> = emptyList(),
    val archivedHabits: List<HabitDefinition> = emptyList(),
    val habitCheckIns: List<HabitCheckIn> = emptyList(),
    val habitCurrentStreakDays: Int = 0,
    val habitLongestStreakDays: Int = 0,
    // ── 贝叶斯预测 ──
    val prediction: CyclePrediction? = null,
    val todayStatus: DayStatus = DayStatus.UNKNOWN,
    val todayPeriodDay: Int? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class LifeViewModel(
    private val cycleRepo: CycleRepository,
    private val habitRepo: HabitRepository,
    private val moodRepo: MoodRepository,
    private val weatherRepo: WeatherRepository,
) : ViewModel() {

    // B-H10: 响应式维护 today，配合 ON_RESUME 调用 refreshToday()，避免跨午夜或新同步后日期冻结。
    private val _today = MutableStateFlow(LocalDate.now())

    fun refreshToday() {
        val current = LocalDate.now()
        if (_today.value != current) {
            _today.value = current
        }
    }

    val state: StateFlow<LifeUiState> = _today.flatMapLatest { today ->
        val zone = ZoneId.systemDefault()
        // B-H10 + B-M9: 使用开放上界 MAX_DATE 并显式订阅 moodRepo.customMoodsFlow，
        // 既避免跨午夜截断新记录，也消除冷启动自定义情绪与 MoodCatalog 的竞态。
        val journal = combine(
            moodRepo.observeRange(today.minusDays(370), MAX_DATE),
            moodRepo.customMoodsFlow,
            moodRepo.observeActiveCustomMoods(),
            weatherRepo.observeRange(today.minusDays(370), MAX_DATE),
        ) { moods, allCustomMoods, activeCustomMoods, weather ->
            val resolvedCustomMoods = if (activeCustomMoods.isNotEmpty()) {
                activeCustomMoods
            } else {
                allCustomMoods.filterNot { it.isArchived }.map { cm ->
                    Mood(
                        id = cm.id,
                        label = cm.label,
                        colorHex = cm.colorHex,
                        shape = runCatching { MoodShape.valueOf(cm.shape) }.getOrDefault(MoodShape.CIRCLE),
                        isCustom = true,
                    )
                }
            }
            JournalData(moods, resolvedCustomMoods, weather)
        }
        val base = combine(
            cycleRepo.observeAll(),
            journal,
        ) { entries, journalData ->
            val periods = CycleLogLogic.groupIntoPeriods(entries)
            val overview = cycleOverview(periods, today)
            LifeUiState(
                today = today,
                entries = entries,
                cyclePeriods = periods,
                spottingEntries = CycleLogLogic.spottingEntries(entries),
                symptomOnlyEntries = CycleLogLogic.symptomOnlyEntries(entries),
                symptomOptions = CycleLogLogic.symptomOptions(entries),
                moodDaily = MoodAggregator.daily(journalData.moods, zone).mapKeys { it.key.toString() },
                customMoods = journalData.customMoods,
                weather = journalData.weather.associateBy { it.date },
                prediction = overview.prediction,
                todayStatus = overview.status,
                todayPeriodDay = overview.periodDay,
            )
        }
        combine(
            base,
            habitRepo.observeAllHabits(),
            habitRepo.observeCheckIns(today.minusDays(364), MAX_DATE),
        ) { baseState, allHabits, checkIns ->
            val activeHabits = allHabits.filterNot { it.isArchived }
            val archivedHabits = allHabits.filter { it.isArchived }
            val currentStreak = activeHabits.maxOfOrNull { habit ->
                HabitStreakCalculator.currentStreak(checkIns, today, habit.id)
            } ?: 0
            val longestStreak = activeHabits.maxOfOrNull { habit ->
                HabitStreakCalculator.longestStreak(checkIns, habit.id)
            } ?: 0
            baseState.copy(
                habits = activeHabits,
                archivedHabits = archivedHabits,
                habitCheckIns = checkIns,
                habitCurrentStreakDays = currentStreak,
                habitLongestStreakDays = longestStreak,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LifeUiState())

    init {
        viewModelScope.launch { cycleRepo.syncFromHealthConnect() }
    }

    /** 把日期范围内每天都记录；只有用户勾选时才把第一天标记为周期起始日。 */
    fun logCycleRange(
        startDate: LocalDate,
        endDate: LocalDate,
        flow: Int,
        isStart: Boolean,
        recordType: CycleRecordType = CycleRecordType.PERIOD,
        symptoms: Set<String> = emptySet(),
    ) {
        viewModelScope.launch {
            if (recordType == CycleRecordType.SYMPTOMS && symptoms.isEmpty()) return@launch
            var current = startDate
            while (!current.isAfter(endDate)) {
                val mark = recordType == CycleRecordType.PERIOD && isStart && current == startDate
                val built = CycleLogLogic.buildEntry(
                    date = current,
                    recordType = recordType,
                    flow = flow,
                    isStart = mark,
                    symptoms = symptoms,
                )
                val entry = if (recordType == CycleRecordType.SPOTTING) {
                    built.copy(recordType = CycleEntry.RECORD_TYPE_SPOTTING)
                } else {
                    built
                }
                cycleRepo.upsert(entry)
                current = current.plusDays(1)
            }
        }
    }

    /** 删除一整段经期（传入该段内所有日期） */
    fun deleteCyclePeriod(period: CyclePeriod) {
        viewModelScope.launch {
            period.entries.forEach { cycleRepo.delete(it.date) }
        }
    }

    /** 单天经量编辑: flow<=0 删除该天记录; 保留已有症状/备注; 编辑过即视为手动数据不再被外部覆盖。 */
    fun setDayFlow(date: LocalDate, flow: Int) {
        viewModelScope.launch {
            val existing = state.value.entries.firstOrNull { it.date == date.toString() }
            if (flow <= 0) {
                if (existing != null) {
                    val symptomsCsv = existing.symptomsCsv?.takeIf { it.isNotBlank() }
                    if (symptomsCsv == null) {
                        cycleRepo.delete(existing.date)
                    } else {
                        cycleRepo.upsert(
                            existing.copy(
                                flow = 0,
                                isPeriodStart = false,
                                notes = null,
                                source = "manual",
                                recordType = CycleEntry.RECORD_TYPE_PERIOD,
                            )
                        )
                    }
                }
            } else {
                // 在经期编辑器里明确设了经量，就不再是「点滴出血」，显式并入经期 (Room v17 recordType)。
                val entry = existing?.copy(
                    flow = flow.coerceIn(1, 4),
                    notes = existing.notes?.takeUnless { it == CycleLogLogic.NOTE_INTERMENSTRUAL_BLEEDING },
                    source = "manual",
                    recordType = CycleEntry.RECORD_TYPE_PERIOD,
                )
                    ?: CycleEntry(
                        date = date.toString(),
                        flow = flow.coerceIn(1, 4),
                        isPeriodStart = false,
                        recordType = CycleEntry.RECORD_TYPE_PERIOD,
                    )
                cycleRepo.upsert(entry)
            }
        }
    }

    /** 单天症状编辑: 无出血记录时新建「仅症状」记录。 */
    fun setDaySymptoms(date: LocalDate, symptoms: Set<String>) {
        viewModelScope.launch {
            val symptomsCsv = CycleLogLogic.encodeSymptoms(symptoms)
            val existing = state.value.entries.firstOrNull { it.date == date.toString() }
            when {
                existing != null -> {
                    if (existing.flow <= 0 && symptomsCsv == null) {
                        cycleRepo.delete(existing.date)
                    } else {
                        cycleRepo.upsert(existing.copy(symptomsCsv = symptomsCsv, source = "manual"))
                    }
                }

                symptomsCsv != null -> {
                    cycleRepo.upsert(
                        CycleLogLogic.buildEntry(
                            date = date,
                            recordType = CycleRecordType.SYMPTOMS,
                            flow = 0,
                            isStart = false,
                            symptoms = symptoms,
                        )
                    )
                }
            }
        }
    }

    /** 把一段经期的起始日改为指定日期; 该天还没有记录时先补一条, 段内其它天清除起始标记。 */
    fun setPeriodStartDay(period: CyclePeriod, startDate: LocalDate) {
        viewModelScope.launch {
            if (period.entries.none { it.date == startDate.toString() }) {
                cycleRepo.upsert(
                    CycleEntry(
                        date = startDate.toString(),
                        flow = 2,
                        isPeriodStart = true,
                        recordType = CycleEntry.RECORD_TYPE_PERIOD,
                    )
                )
            }
            period.entries.forEach { entry ->
                val shouldBeStart = entry.date == startDate.toString()
                if (entry.isPeriodStart != shouldBeStart) {
                    cycleRepo.upsert(entry.copy(isPeriodStart = shouldBeStart, source = "manual"))
                }
            }
        }
    }

    fun deleteCycle(date: String) {
        viewModelScope.launch {
            cycleRepo.delete(date)
        }
    }

    fun createHabit(name: String) {
        viewModelScope.launch {
            habitRepo.createHabit(name)
        }
    }

    fun logMoodMoment(
        moodId: String,
        recordedAt: LocalDateTime = LocalDateTime.now(),
        note: String = "",
        weatherId: String? = null,
    ) {
        viewModelScope.launch {
            val epochMs = recordedAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            moodRepo.addMoment(moodId, epochMs, note, weatherId)
        }
    }

    fun updateMoodMoment(id: String, moodId: String, note: String = "", weatherId: String? = null) {
        viewModelScope.launch {
            moodRepo.updateMoment(id, moodId, note, weatherId)
        }
    }

    fun deleteMoodMoment(id: String) {
        viewModelScope.launch {
            moodRepo.deleteMoment(id)
        }
    }

    fun clearMoodDay(date: LocalDate) {
        viewModelScope.launch {
            moodRepo.clearDay(date)
        }
    }

    fun createCustomMood(label: String, colorHex: Long, shape: MoodShape, valence: Int) {
        viewModelScope.launch {
            moodRepo.createCustomMood(label, colorHex, shape, valence)
        }
    }

    fun updateCustomMood(id: String, label: String, colorHex: Long, shape: MoodShape, valence: Int) {
        viewModelScope.launch {
            moodRepo.updateCustomMood(id, label, colorHex, shape, valence)
        }
    }

    fun archiveCustomMood(id: String) {
        viewModelScope.launch {
            moodRepo.archiveCustomMood(id)
        }
    }

    fun markHabit(habitId: String, date: LocalDate, status: Int, currentStatus: Int?) {
        viewModelScope.launch {
            if (currentStatus == status) {
                habitRepo.clearStatus(habitId, date)
            } else {
                habitRepo.setStatus(habitId, date, status)
            }
        }
    }

    fun archiveHabit(habitId: String) {
        viewModelScope.launch {
            habitRepo.archiveHabit(habitId)
        }
    }

    fun restoreHabit(habitId: String) {
        viewModelScope.launch {
            habitRepo.restoreHabit(habitId)
        }
    }

    fun renameHabit(habitId: String, name: String) {
        viewModelScope.launch {
            habitRepo.renameHabit(habitId, name)
        }
    }

    private data class JournalData(
        val moods: List<MoodEntry>,
        val customMoods: List<Mood>,
        val weather: List<WeatherEntry>,
    )

    private data class CycleOverview(
        val prediction: CyclePrediction?,
        val status: DayStatus,
        val periodDay: Int?,
    )

    private fun cycleOverview(periods: List<CyclePeriod>, today: LocalDate): CycleOverview {
        if (periods.isEmpty()) return CycleOverview(null, DayStatus.UNKNOWN, null)

        val starts = periods.map { period ->
            period.entries
                .firstOrNull { it.isPeriodStart }
                ?.date
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: period.startDate
        }.sorted()
        val durations = periods.map { it.days }

        val prediction = BayesianCycleModel.predict(starts, durations, today)

        val lastPeriod = periods.maxByOrNull { it.startDate }
        val currentPeriod = periods.firstOrNull { period ->
            !today.isBefore(period.startDate) && !today.isAfter(period.endDate)
        }
        val periodDay = currentPeriod?.let {
            ChronoUnit.DAYS.between(it.startDate, today).toInt() + 1
        }
        val status = BayesianCycleModel.getDayStatus(
            date = today,
            prediction = prediction,
            lastPeriodStart = lastPeriod?.startDate,
            periodDays = lastPeriod?.days ?: 5,
        )
        return CycleOverview(prediction, status, periodDay)
    }

    private companion object {
        val MAX_DATE: LocalDate = LocalDate.of(9999, 12, 31)
    }
}
