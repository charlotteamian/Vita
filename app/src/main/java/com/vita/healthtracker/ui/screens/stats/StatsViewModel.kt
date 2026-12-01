package com.vita.healthtracker.ui.screens.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vita.healthtracker.data.local.entity.DailyHealthSnapshot
import com.vita.healthtracker.data.local.entity.ExerciseSession
import com.vita.healthtracker.data.local.entity.HabitCheckIn
import com.vita.healthtracker.data.local.entity.HabitDefinition
import com.vita.healthtracker.data.local.entity.SleepSession
import com.vita.healthtracker.data.prefs.SettingsPreferences
import com.vita.healthtracker.data.prefs.UnitSystem
import com.vita.healthtracker.data.repository.HabitRepository
import com.vita.healthtracker.data.repository.HealthRepository
import com.vita.healthtracker.domain.CalendarRingsCalculator
import com.vita.healthtracker.domain.DailyGoals
import com.vita.healthtracker.domain.DayGoalSummary
import com.vita.healthtracker.domain.DayHabitItem
import com.vita.healthtracker.domain.ExerciseClassifier
import com.vita.healthtracker.domain.MonthRingSummary
import com.vita.healthtracker.ui.components.StatsRange
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StatsUiState(
    val range: StatsRange = StatsRange.Week,
    val daily: List<DailyHealthSnapshot> = emptyList(),
    val sleeps: List<SleepSession> = emptyList(),
    val exercises: List<ExerciseSession> = emptyList(),
    val calendarMonth: YearMonth = YearMonth.now(),
    val calendarDays: List<StatsCalendarDay> = emptyList(),
    val monthRingSummary: MonthRingSummary = MonthRingSummary(
        fullClosedDays = 0,
        habitFullDays = 0,
        isPhoneOnlyDegraded = false,
    ),
    val historyMonths: List<StatsHistoryMonth> = emptyList(),
    val selectedDay: StatsDayDetail? = null,
    val selectedDayGoalSummary: DayGoalSummary? = null,
    val selectedDayHabits: List<DayHabitItem> = emptyList(),
    val hasAnyHabits: Boolean = false,
    val dailyGoals: DailyGoals = DailyGoals(),
    /** X 轴标签列表（与 daily 一一对应） */
    val xLabels: List<String> = emptyList(),
    /** 日视图下拉的「昨日 / 过去三天 / 过去七天」汇总。 */
    val dayExtras: List<StatsRangeSummary> = emptyList(),
    /** 「全部」视图的累计总览 (不画图, 只用大数字汇总全部历史)。 */
    val allTimeSummary: AllTimeSummary? = null,
    /** 周/月/年图表当前所看周期的标题 (如「2026年5月」「2026年」「5/25 – 5/31」)。 */
    val periodLabel: String = "",
    /** 是否还能往后翻一个周期 (即当前周期不是最新的, 后面还有更近的周期)。 */
    val canGoNextPeriod: Boolean = false,
    /** 睡眠按当前图表槽位聚合后的摘要。年视图用它展示记录覆盖率和达标夜数。 */
    val sleepSummaries: List<StatsSleepSummary> = emptyList(),
    /** 一周开始日偏好 (周一 / 周日)，用于周视图与数据日历网格对齐。 */
    val weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
    /** 单位制偏好 (公制 / 英制)。 */
    val unitSystem: UnitSystem = UnitSystem.METRIC,
)

data class StatsHistoryMonth(
    val yearMonth: YearMonth,
    val daysTracked: Int,
)

/** 「全部」视图: 整段历史的累计/平均汇总。 */
data class AllTimeSummary(
    val daysTracked: Int,
    val firstDate: LocalDate?,
    val lastDate: LocalDate?,
    val totalSteps: Long,
    val totalDistanceMeters: Double,
    val totalActiveCalories: Double,
    val totalActiveMinutes: Long,
    val totalFloors: Double,
    val exerciseCount: Int,
    val exerciseMinutes: Long,
    val exerciseDistanceMeters: Double,
    val sleepNights: Int,
    val avgSleepMinutes: Long,
    val avgHeartRate: Int?,
    val avgRestingHeartRate: Int?,
) {
    val hasAnyData: Boolean
        get() = daysTracked > 0 || totalSteps > 0 || exerciseCount > 0 || sleepNights > 0
}

/** 日视图里「昨日 / 过去三天 / 过去七天」的一段汇总。 */
data class StatsRangeSummary(
    val label: String,
    val daily: DailyHealthSnapshot,
    val rangeDays: Int,
    val avgSteps: Long,
    val avgTotalCalories: Int?,
    val avgRestingHeartRate: Int?,
    val avgStress: Int?,
    val sleepNights: Int,
    val avgSleepScore: Int?,
    val sleepAvgMinutes: Long,
    val exerciseCount: Int,
    val exerciseMinutes: Long,
    val exerciseDistanceMeters: Double,
    val exerciseBreakdowns: List<StatsExerciseSummary>,
)

data class StatsExerciseSummary(
    val category: String,
    val count: Int,
    val minutes: Long,
    val distanceMeters: Double,
)

data class StatsSleepSummary(
    val date: LocalDate,
    val avgMinutes: Long,
    val nightsTracked: Int,
    val goalNights: Int,
    val avgScore: Int?,
)

data class StatsCalendarDay(
    val date: LocalDate,
    val inMonth: Boolean,
    val goalSummary: DayGoalSummary,
    val hasSteps: Boolean = false,
    val hasDistance: Boolean = false,
    val hasCalories: Boolean = false,
    val hasHeart: Boolean = false,
    val hasSleep: Boolean = false,
    val hasExercise: Boolean = false,
) {
    val hasAnyData: Boolean
        get() = goalSummary.hasAnyPhysiologicalData || goalSummary.habitsCompleted > 0 ||
            hasSteps || hasDistance || hasCalories || hasHeart || hasSleep || hasExercise
}

data class StatsDayDetail(
    val date: LocalDate,
    val daily: DailyHealthSnapshot?,
    val sleeps: List<SleepSession>,
    val exercises: List<ExerciseSession>,
) {
    val hasAnyData: Boolean
        get() = daily?.hasAnyDisplayData() == true || sleeps.any { it.totalMinutes > 0 } || exercises.isNotEmpty()
}

class StatsViewModel(
    private val repo: HealthRepository,
    private val prefs: SettingsPreferences,
    private val habitRepo: HabitRepository,
) : ViewModel() {

    private val _range = MutableStateFlow(StatsRange.Week)
    private val _calendarMonth = MutableStateFlow(YearMonth.now())
    private val _selectedDate = MutableStateFlow(LocalDate.now())
    private val _anchor = MutableStateFlow(LocalDate.now())
    @Volatile
    private var latestCheckInStatusByKey: Map<Pair<String, String>, Int> = emptyMap()

    // B-L5: 全量历史只订阅一次，切日期/翻月/切粒度不再重建 Room 查询或重复去重。
    private val fullHistoryFlow: Flow<ChartSource> = run {
        val zone = ZoneId.systemDefault()
        val historyStartInstant = HISTORY_START.atStartOfDay(zone).toInstant()
        combine(
            repo.dailyRange(HISTORY_START, MAX_DATE),
            repo.sleepRange(historyStartInstant, MAX_INSTANT),
            repo.exerciseRange(historyStartInstant, MAX_INSTANT),
        ) { daily, sleeps, exercises -> ChartSource(daily, sleeps, exercises) }
    }

    private val habitHistoryFlow: Flow<HabitSource> = combine(
        habitRepo.observeAllHabits(),
        habitRepo.observeCheckIns(HISTORY_START, MAX_DATE),
    ) { habits, checkIns ->
        latestCheckInStatusByKey = checkIns.associate { (it.habitId to it.date) to it.status }
        HabitSource(habits, checkIns)
    }

    private val navInputsFlow: Flow<StatsNavInputs> = combine(
        _range,
        _calendarMonth,
        _selectedDate,
        _anchor,
    ) { range, calendarMonth, selectedDate, anchor ->
        StatsNavInputs(range, calendarMonth, selectedDate, anchor)
    }

    private val goalsFlow: Flow<DailyGoals> = combine(
        prefs.dailyStepGoal,
        prefs.dailyActiveCalorieGoal,
        prefs.dailyExerciseMinutesGoal,
    ) { stepGoal, calorieGoal, exerciseGoal ->
        DailyGoals(
            stepGoal = stepGoal,
            activeCalorieGoal = calorieGoal,
            exerciseMinutesGoal = exerciseGoal,
        )
    }

    private val prefsFlow: Flow<StatsPrefs> = combine(
        prefs.weekStartDay,
        prefs.hideShortNightWalks,
        prefs.unitSystem,
        goalsFlow,
    ) { weekStart, hideShortNightWalks, unitSystem, goals ->
        StatsPrefs(weekStart, hideShortNightWalks, unitSystem, goals)
    }

    val state: StateFlow<StatsUiState> = combine(
        navInputsFlow,
        prefsFlow,
        fullHistoryFlow,
        habitHistoryFlow,
    ) { input, statsPrefs, history, habitSource ->
        val range = input.range
        val weekStart = statsPrefs.weekStartDay
        val calendarMonth = input.calendarMonth
        val selectedDate = input.selectedDate
        val anchor = input.anchor
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()

        val periodStart: LocalDate
        val periodEnd: LocalDate
        when (range) {
            StatsRange.Day -> { periodStart = today.minusDays(6); periodEnd = today }
            StatsRange.Week -> { periodStart = startOfWeek(anchor, weekStart); periodEnd = periodStart.plusDays(6) }
            StatsRange.Month -> { val ym = YearMonth.from(anchor); periodStart = ym.atDay(1); periodEnd = ym.atEndOfMonth() }
            StatsRange.Year -> { periodStart = LocalDate.of(anchor.year, 1, 1); periodEnd = LocalDate.of(anchor.year, 12, 31) }
            StatsRange.All -> { periodStart = HISTORY_START; periodEnd = today }
        }

        val visibleHistoryExercises = history.exercises.filter {
            ExerciseClassifier.shouldShowInStats(it, zone, statsPrefs.hideShortNightWalks)
        }
        val dailyByDate = history.daily.associateBy { it.date }
        val sleepsByDate = history.sleeps.groupBy { sleepDisplayDate(it, zone) }
        val exercisesByDate = visibleHistoryExercises.groupBy {
            runCatching { Instant.ofEpochMilli(it.startEpochMs).atZone(zone).toLocalDate() }.getOrNull()
        }
        val checkInsByDate = habitSource.checkIns.groupBy { it.date }
        val isPhoneOnlyDegraded = CalendarRingsCalculator.isPhoneOnlyMonth(
            month = calendarMonth,
            dailyByDate = dailyByDate,
            exercisesByDate = exercisesByDate,
        )

        val historyMonths = buildHistoryMonths(history.daily, history.sleeps, visibleHistoryExercises, zone)
        val calendarDays = buildCalendarDays(
            month = calendarMonth,
            weekStart = weekStart,
            dailyByDate = dailyByDate,
            sleepsByDate = sleepsByDate,
            exercisesByDate = exercisesByDate,
            allHabits = habitSource.habits,
            checkInsByDate = checkInsByDate,
            goals = statsPrefs.dailyGoals,
            isPhoneOnlyDegraded = isPhoneOnlyDegraded,
            zone = zone,
        )
        val monthRingSummary = CalendarRingsCalculator.calculateMonthSummary(
            inMonthDaySummaries = calendarDays.filter { it.inMonth }.map { it.goalSummary },
            isPhoneOnlyDegraded = isPhoneOnlyDegraded,
        )
        val selectedDay = buildDayDetail(selectedDate, dailyByDate, sleepsByDate, exercisesByDate)
        val selectedDayCheckIns = checkInsByDate[selectedDate.toString()].orEmpty()
        val selectedDayGoalSummary = calendarDays.firstOrNull { it.date == selectedDate }?.goalSummary
            ?: CalendarRingsCalculator.calculateDay(
                date = selectedDate,
                daily = dailyByDate[selectedDate.toString()],
                dayExercises = exercisesByDate[selectedDate].orEmpty(),
                allHabits = habitSource.habits,
                dayCheckIns = selectedDayCheckIns,
                goals = statsPrefs.dailyGoals,
                isPhoneOnlyDegraded = isPhoneOnlyDegraded,
                hasSleep = sleepsByDate[selectedDate].orEmpty().any { it.totalMinutes > 0 },
                zone = zone,
            )
        val selectedDayHabits = CalendarRingsCalculator.dayHabitItems(
            date = selectedDate,
            allHabits = habitSource.habits,
            dayCheckIns = selectedDayCheckIns,
        )
        val hasAnyHabits = habitSource.habits.any { !it.isArchived } ||
            calendarDays.any { it.inMonth && it.goalSummary.habitsExpected > 0 }

        if (range == StatsRange.All) {
            return@combine StatsUiState(
                range = range,
                daily = emptyList(),
                sleeps = emptyList(),
                exercises = visibleHistoryExercises.sortedByDescending { it.startEpochMs },
                calendarMonth = calendarMonth,
                calendarDays = calendarDays,
                monthRingSummary = monthRingSummary,
                historyMonths = historyMonths,
                selectedDay = selectedDay,
                selectedDayGoalSummary = selectedDayGoalSummary,
                selectedDayHabits = selectedDayHabits,
                hasAnyHabits = hasAnyHabits,
                dailyGoals = statsPrefs.dailyGoals,
                xLabels = emptyList(),
                dayExtras = emptyList(),
                allTimeSummary = buildAllTimeSummary(history.daily, history.sleeps, visibleHistoryExercises, zone),
                weekStartDay = weekStart,
                unitSystem = statsPrefs.unitSystem,
            )
        }

        val periodStartStr = periodStart.toString()
        val periodEndStr = periodEnd.toString()
        val fromMs = periodStart.atStartOfDay(zone).toInstant().toEpochMilli()
        val sleepFromMs = periodStart.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val chartToMs = periodEnd.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

        val daily = history.daily.filter { it.date in periodStartStr..periodEndStr }
        val sleeps = history.sleeps.filter { it.startEpochMs in sleepFromMs..chartToMs }
        val exercises = visibleHistoryExercises.filter { it.startEpochMs in fromMs..chartToMs }

        val detailFrom = if (range == StatsRange.Day) today else periodStart
        val detailTo = periodEnd
        val detailExercises = exercises.filter {
            val d = runCatching { Instant.ofEpochMilli(it.startEpochMs).atZone(zone).toLocalDate() }.getOrNull()
            d != null && !d.isBefore(detailFrom) && !d.isAfter(detailTo)
        }.sortedByDescending { it.startEpochMs }

        val dateGrid = mutableListOf<LocalDate>()
        when (range) {
            StatsRange.All -> Unit
            StatsRange.Day -> dateGrid.add(today)
            StatsRange.Week -> for (i in 0..6) dateGrid.add(periodStart.plusDays(i.toLong()))
            StatsRange.Month -> {
                val ym = YearMonth.from(anchor)
                for (d in 1..ym.lengthOfMonth()) dateGrid.add(ym.atDay(d))
            }
            StatsRange.Year -> for (m in 1..12) dateGrid.add(LocalDate.of(anchor.year, m, 1))
        }

        val aggDaily = dateGrid.map { gridDate ->
            val items = when (range) {
                StatsRange.Day, StatsRange.Week, StatsRange.Month, StatsRange.All ->
                    daily.filter { it.date == gridDate.toString() }
                StatsRange.Year -> daily.filter { runCatching { LocalDate.parse(it.date).withDayOfMonth(1) }.getOrNull() == gridDate }
            }
            val exerciseItems = exerciseItemsForGrid(range, gridDate, exercises, zone)
            val base = if (items.isNotEmpty()) aggregateDaily(range, gridDate, items)
            else DailyHealthSnapshot(gridDate.toString(), steps = 0)
            base.withExerciseFallback(exerciseItems)
        }

        val aggSleeps = dateGrid.map { gridDate ->
            val items = sleepItemsForGrid(range, gridDate, sleeps, zone)
            if (items.isNotEmpty()) aggregateSleep(gridDate, items, zone)
            else SleepSession(
                id = gridDate.toString(),
                startEpochMs = gridDate.atStartOfDay(zone).toInstant().toEpochMilli(),
                endEpochMs = gridDate.atStartOfDay(zone).toInstant().toEpochMilli(),
                totalMinutes = 0,
                deepMinutes = 0,
                lightMinutes = 0,
                remMinutes = 0,
                awakeMinutes = 0,
                sleepScore = null,
                source = "Empty",
            )
        }
        val sleepSummaries = dateGrid.map { gridDate ->
            buildSleepSummary(gridDate, sleepItemsForGrid(range, gridDate, sleeps, zone), zone)
        }

        val xLabels = dateGrid.map { localDate ->
            when (range) {
                StatsRange.Day, StatsRange.All -> ""
                StatsRange.Week -> when (localDate.dayOfWeek) {
                    DayOfWeek.MONDAY -> "一"
                    DayOfWeek.TUESDAY -> "二"
                    DayOfWeek.WEDNESDAY -> "三"
                    DayOfWeek.THURSDAY -> "四"
                    DayOfWeek.FRIDAY -> "五"
                    DayOfWeek.SATURDAY -> "六"
                    DayOfWeek.SUNDAY -> "日"
                }
                StatsRange.Month -> "${localDate.dayOfMonth}"
                StatsRange.Year -> "${localDate.monthValue}月"
            }
        }

        val dayExtras = if (range == StatsRange.Day) {
            listOf(
                buildRangeSummary("昨日", today.minusDays(1), today.minusDays(1), daily, sleeps, exercises, zone),
                buildRangeSummary("过去三天", today.minusDays(2), today, daily, sleeps, exercises, zone),
                buildRangeSummary("过去7天", today.minusDays(6), today, daily, sleeps, exercises, zone),
            )
        } else emptyList()

        val periodLabel = when (range) {
            StatsRange.Week -> "${periodStart.monthValue}/${periodStart.dayOfMonth} – ${periodEnd.monthValue}/${periodEnd.dayOfMonth}"
            StatsRange.Month -> "${anchor.year}年${anchor.monthValue}月"
            StatsRange.Year -> "${anchor.year}年"
            else -> ""
        }
        val canGoNextPeriod = when (range) {
            StatsRange.Week, StatsRange.Month, StatsRange.Year -> periodEnd.isBefore(today)
            else -> false
        }

        StatsUiState(
            range = range,
            daily = aggDaily,
            sleeps = aggSleeps,
            exercises = detailExercises,
            calendarMonth = calendarMonth,
            calendarDays = calendarDays,
            monthRingSummary = monthRingSummary,
            historyMonths = historyMonths,
            selectedDay = selectedDay,
            selectedDayGoalSummary = selectedDayGoalSummary,
            selectedDayHabits = selectedDayHabits,
            hasAnyHabits = hasAnyHabits,
            dailyGoals = statsPrefs.dailyGoals,
            xLabels = xLabels,
            dayExtras = dayExtras,
            periodLabel = periodLabel,
            canGoNextPeriod = canGoNextPeriod,
            sleepSummaries = sleepSummaries,
            weekStartDay = weekStart,
            unitSystem = statsPrefs.unitSystem,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    private fun aggregateDaily(range: StatsRange, date: LocalDate, items: List<DailyHealthSnapshot>): DailyHealthSnapshot {
        val size = items.size.coerceAtLeast(1)
        val hrs = items.mapNotNull { it.avgHeartRate }.takeIf { it.isNotEmpty() }
        val sumTotals = range == StatsRange.Month || range == StatsRange.Year
        fun totalLong(value: (DailyHealthSnapshot) -> Long?): Long =
            items.sumOf { value(it) ?: 0L }.let { if (sumTotals) it else it / size }
        fun totalDouble(value: (DailyHealthSnapshot) -> Double?): Double? {
            val sum = items.sumOf { value(it) ?: 0.0 }
            val aggregated = if (sumTotals) sum else sum / size
            return aggregated.takeIf { it > 0.0 }
        }
        return DailyHealthSnapshot(
            date = date.toString(),
            steps = totalLong { it.steps },
            distanceMeters = totalDouble { it.distanceMeters },
            activeCalories = totalDouble { it.activeCalories },
            avgHeartRate = hrs?.average()?.roundToInt(),
            totalCalories = totalDouble { it.totalCalories },
            activeMinutes = totalLong { it.activeMinutes }.takeIf { it > 0L },
            floorsClimbed = totalDouble { it.floorsClimbed },
            restingHeartRate = items.mapNotNull { it.restingHeartRate }.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            updatedAtEpochMs = items.maxOfOrNull { it.updatedAtEpochMs } ?: System.currentTimeMillis()
        )
    }

    private fun aggregateSleep(date: LocalDate, items: List<SleepSession>, zone: ZoneId): SleepSession {
        val ms = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val perNight = primarySleeps(items, zone, date)

        if (perNight.isEmpty()) {
            return SleepSession(
                id = date.toString(),
                startEpochMs = ms,
                endEpochMs = ms,
                totalMinutes = 0,
                deepMinutes = 0,
                lightMinutes = 0,
                remMinutes = 0,
                awakeMinutes = 0,
                sleepScore = null,
                source = "Empty",
            )
        }
        val n = perNight.size
        val scores = perNight.mapNotNull { it.sleepScore }
        return SleepSession(
            id = date.toString(),
            startEpochMs = ms,
            endEpochMs = ms,
            totalMinutes = perNight.sumOf { it.totalMinutes } / n,
            deepMinutes = perNight.sumOf { it.deepMinutes } / n,
            lightMinutes = perNight.sumOf { it.lightMinutes } / n,
            remMinutes = perNight.sumOf { it.remMinutes } / n,
            awakeMinutes = perNight.sumOf { it.awakeMinutes } / n,
            sleepScore = scores.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            source = perNight.firstOrNull()?.source ?: "Aggregated",
        )
    }

    private fun sleepItemsForGrid(
        range: StatsRange,
        gridDate: LocalDate,
        sleeps: List<SleepSession>,
        zone: ZoneId,
    ): List<SleepSession> = sleeps.filter {
        val date = sleepDisplayDate(it, zone) ?: return@filter false
        when (range) {
            StatsRange.Day, StatsRange.Week, StatsRange.Month, StatsRange.All -> date == gridDate
            StatsRange.Year -> date.withDayOfMonth(1) == gridDate
        }
    }

    private fun primarySleeps(
        items: List<SleepSession>,
        zone: ZoneId,
        fallbackDate: LocalDate? = null,
    ): List<SleepSession> =
        items
            .filter { it.totalMinutes in 1L..(16L * 60L) }
            .groupBy { sleepDisplayDate(it, zone) ?: fallbackDate }
            .mapNotNull { (_, nightSessions) -> nightSessions.maxByOrNull { it.totalMinutes } }

    private fun buildSleepSummary(
        date: LocalDate,
        items: List<SleepSession>,
        zone: ZoneId,
    ): StatsSleepSummary {
        val nights = primarySleeps(items, zone, date)
        val scores = nights.mapNotNull { it.sleepScore?.takeIf { score -> score > 0 } }
        return StatsSleepSummary(
            date = date,
            avgMinutes = if (nights.isEmpty()) 0L else nights.sumOf { it.totalMinutes } / nights.size,
            nightsTracked = nights.size,
            goalNights = nights.count { it.totalMinutes >= 7L * 60L },
            avgScore = scores.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
        )
    }

    private fun startOfWeek(today: LocalDate, weekStart: DayOfWeek): LocalDate {
        val diff = (today.dayOfWeek.value - weekStart.value + 7) % 7
        return today.minusDays(diff.toLong())
    }

    private fun sleepDisplayDate(sleep: SleepSession, zone: ZoneId): LocalDate? =
        runCatching {
            val end = Instant.ofEpochMilli(sleep.endEpochMs).atZone(zone).toLocalDate()
            val start = Instant.ofEpochMilli(sleep.startEpochMs).atZone(zone).toLocalDate()
            if (sleep.endEpochMs > sleep.startEpochMs) end else start
        }.getOrNull()

    private fun buildRangeSummary(
        label: String,
        fromDate: LocalDate,
        toDate: LocalDate,
        daily: List<DailyHealthSnapshot>,
        sleeps: List<SleepSession>,
        exercises: List<ExerciseSession>,
        zone: ZoneId,
    ): StatsRangeSummary {
        fun LocalDate.inRange() = !isBefore(fromDate) && !isAfter(toDate)
        val dItems = daily.filter { runCatching { LocalDate.parse(it.date) }.getOrNull()?.inRange() == true }
        val rangeDays = (ChronoUnit.DAYS.between(fromDate, toDate).toInt() + 1).coerceAtLeast(1)
        val agg = aggregateDaily(StatsRange.Month, toDate, dItems)
        val nightlySessions = primarySleeps(
            sleeps.filter { sleepDisplayDate(it, zone)?.inRange() == true },
            zone,
        )
        val sleepAvg = if (nightlySessions.isEmpty()) 0L
            else nightlySessions.sumOf { it.totalMinutes } / nightlySessions.size
        val eItems = exercises.filter {
            runCatching { Instant.ofEpochMilli(it.startEpochMs).atZone(zone).toLocalDate() }.getOrNull()?.inRange() == true
        }
        val breakdowns = eItems
            .groupBy { ExerciseClassifier.displayCategory(it) }
            .map { (category, items) ->
                StatsExerciseSummary(
                    category = category,
                    count = items.size,
                    minutes = items.sumOf { it.durationMinutes },
                    distanceMeters = items.sumOf { it.distanceMeters ?: 0.0 },
                )
            }
            .sortedBy { categoryPriority(it.category) }
        return StatsRangeSummary(
            label = label,
            daily = agg.withExerciseFallback(eItems),
            rangeDays = rangeDays,
            avgSteps = dItems.sumOf { it.steps } / rangeDays,
            avgTotalCalories = dItems.mapNotNull { it.totalCalories?.takeIf { value -> value > 0.0 } }
                .takeIf { it.isNotEmpty() }
                ?.average()
                ?.roundToInt(),
            avgRestingHeartRate = dItems.mapNotNull { it.restingHeartRate?.takeIf { value -> value > 0 } }
                .takeIf { it.isNotEmpty() }
                ?.average()
                ?.roundToInt(),
            avgStress = dItems.mapNotNull { it.avgStress?.takeIf { value -> value > 0 } }
                .takeIf { it.isNotEmpty() }
                ?.average()
                ?.roundToInt(),
            sleepNights = nightlySessions.size,
            avgSleepScore = nightlySessions.mapNotNull { it.sleepScore?.takeIf { value -> value > 0 } }
                .takeIf { it.isNotEmpty() }
                ?.average()
                ?.roundToInt(),
            sleepAvgMinutes = sleepAvg,
            exerciseCount = eItems.size,
            exerciseMinutes = eItems.sumOf { it.durationMinutes },
            exerciseDistanceMeters = eItems.sumOf { it.distanceMeters ?: 0.0 },
            exerciseBreakdowns = breakdowns,
        )
    }

    private fun categoryPriority(category: String): Int = when (ExerciseClassifier.displayName(category)) {
        "步行" -> 0
        "强度健身" -> 1
        "跑步" -> 2
        "骑行" -> 3
        "力量训练" -> 4
        "游泳" -> 5
        "瑜伽/拉伸" -> 6
        else -> 9
    }

    /** 汇总「全部」视图: 复用 primarySleeps 去重并过滤 >16h 异常睡眠 (B-M5)。 */
    private fun buildAllTimeSummary(
        daily: List<DailyHealthSnapshot>,
        sleeps: List<SleepSession>,
        exercises: List<ExerciseSession>,
        zone: ZoneId,
    ): AllTimeSummary {
        val realDaily = daily.filter { it.hasChartableData() }
        val realSleeps = primarySleeps(sleeps, zone)

        val dataDates = buildSet {
            realDaily.forEach { runCatching { LocalDate.parse(it.date) }.getOrNull()?.let(::add) }
            realSleeps.forEach { sleepDisplayDate(it, zone)?.let(::add) }
            exercises.forEach {
                runCatching { Instant.ofEpochMilli(it.startEpochMs).atZone(zone).toLocalDate() }.getOrNull()?.let(::add)
            }
        }

        val hrValues = daily.mapNotNull { it.avgHeartRate?.takeIf { hr -> hr > 0 } }
        val restingValues = daily.mapNotNull { it.restingHeartRate?.takeIf { hr -> hr > 0 } }

        return AllTimeSummary(
            daysTracked = dataDates.size,
            firstDate = dataDates.minOrNull(),
            lastDate = dataDates.maxOrNull(),
            totalSteps = daily.sumOf { it.steps },
            totalDistanceMeters = daily.sumOf { it.distanceMeters ?: 0.0 },
            totalActiveCalories = daily.sumOf { it.activeCalories ?: 0.0 },
            totalActiveMinutes = daily.sumOf { it.activeMinutes ?: 0L },
            totalFloors = daily.sumOf { it.floorsClimbed ?: 0.0 },
            exerciseCount = exercises.size,
            exerciseMinutes = exercises.sumOf { it.durationMinutes },
            exerciseDistanceMeters = exercises.sumOf { it.distanceMeters ?: 0.0 },
            sleepNights = realSleeps.size,
            avgSleepMinutes = if (realSleeps.isEmpty()) 0L else realSleeps.sumOf { it.totalMinutes } / realSleeps.size,
            avgHeartRate = hrValues.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            avgRestingHeartRate = restingValues.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
        )
    }

    private fun exerciseItemsForGrid(
        range: StatsRange,
        gridDate: LocalDate,
        exercises: List<ExerciseSession>,
        zone: ZoneId,
    ): List<ExerciseSession> =
        exercises.filter {
            val date = runCatching { Instant.ofEpochMilli(it.startEpochMs).atZone(zone).toLocalDate() }.getOrNull()
                ?: return@filter false
            when (range) {
                StatsRange.Day, StatsRange.Week, StatsRange.Month, StatsRange.All -> date == gridDate
                StatsRange.Year -> date.withDayOfMonth(1) == gridDate
            }
        }

    private fun DailyHealthSnapshot.withExerciseFallback(exercises: List<ExerciseSession>): DailyHealthSnapshot {
        if (exercises.isEmpty()) return this
        val exerciseSteps = exercises.sumOf { it.steps ?: 0L }
        val exerciseDistance = exercises.sumOf { it.distanceMeters ?: 0.0 }
        val exerciseCalories = exercises.sumOf { it.activeCalories ?: 0.0 }
        val exerciseMinutes = exercises.sumOf { it.durationMinutes }
        val exerciseHr = exercises.mapNotNull { it.avgHeartRate }.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        return copy(
            steps = steps.takeIf { it > 0L } ?: exerciseSteps,
            distanceMeters = distanceMeters?.takeIf { it > 0.0 } ?: exerciseDistance.takeIf { it > 0.0 },
            activeCalories = activeCalories?.takeIf { it > 0.0 } ?: exerciseCalories.takeIf { it > 0.0 },
            activeMinutes = activeMinutes?.takeIf { it > 0L } ?: exerciseMinutes.takeIf { it > 0L },
            avgHeartRate = avgHeartRate?.takeIf { it > 0 } ?: exerciseHr,
        )
    }

    private fun DailyHealthSnapshot.hasChartableData(): Boolean =
        steps > 0 ||
            (distanceMeters ?: 0.0) > 0.0 ||
            (activeCalories ?: 0.0) > 0.0 ||
            (activeMinutes ?: 0L) > 0L ||
            (floorsClimbed ?: 0.0) > 0.0 ||
            (avgHeartRate ?: 0) > 0 ||
            (restingHeartRate ?: 0) > 0 ||
            (avgStress ?: 0) > 0 ||
            (maxStress ?: 0) > 0 ||
            (avgSpo2 ?: 0) > 0 ||
            (avgRespiration ?: 0.0) > 0.0 ||
            (hrv ?: 0) > 0 ||
            (weightKg ?: 0.0) > 0.0

    /** B-L4: 按 weekStartDay 偏好对齐日历网格（周一或周日起始），计算三环进度与习惯角标。 */
    private fun buildCalendarDays(
        month: YearMonth,
        weekStart: DayOfWeek,
        dailyByDate: Map<String, DailyHealthSnapshot>,
        sleepsByDate: Map<LocalDate?, List<SleepSession>>,
        exercisesByDate: Map<LocalDate?, List<ExerciseSession>>,
        allHabits: List<HabitDefinition>,
        checkInsByDate: Map<String, List<HabitCheckIn>>,
        goals: DailyGoals,
        isPhoneOnlyDegraded: Boolean,
        zone: ZoneId,
    ): List<StatsCalendarDay> {
        val first = month.atDay(1)
        val gridStart = first.minusDays(((first.dayOfWeek.value - weekStart.value + 7) % 7).toLong())
        return (0 until 42).map { offset ->
            val date = gridStart.plusDays(offset.toLong())
            val dateStr = date.toString()
            val daily = dailyByDate[dateStr]
            val daySleeps = sleepsByDate[date].orEmpty()
            val dayExercises = exercisesByDate[date].orEmpty()
            val dayCheckIns = checkInsByDate[dateStr].orEmpty()
            val hasSleep = daySleeps.any { it.totalMinutes > 0 }
            val goalSummary = CalendarRingsCalculator.calculateDay(
                date = date,
                daily = daily,
                dayExercises = dayExercises,
                allHabits = allHabits,
                dayCheckIns = dayCheckIns,
                goals = goals,
                isPhoneOnlyDegraded = isPhoneOnlyDegraded,
                hasSleep = hasSleep,
                zone = zone,
            )
            StatsCalendarDay(
                date = date,
                inMonth = YearMonth.from(date) == month,
                goalSummary = goalSummary,
                hasSteps = (daily?.steps ?: 0L) > 0L,
                hasDistance = (daily?.distanceMeters ?: 0.0) > 0.0,
                hasCalories = (daily?.activeCalories ?: 0.0) > 0.0,
                hasHeart = (daily?.avgHeartRate ?: 0) > 0 || (daily?.restingHeartRate ?: 0) > 0,
                hasSleep = hasSleep,
                hasExercise = dayExercises.isNotEmpty(),
            )
        }
    }

    private fun buildDayDetail(
        date: LocalDate,
        dailyByDate: Map<String, DailyHealthSnapshot>,
        sleepsByDate: Map<LocalDate?, List<SleepSession>>,
        exercisesByDate: Map<LocalDate?, List<ExerciseSession>>,
    ): StatsDayDetail {
        val sleeps = sleepsByDate[date].orEmpty()
        val exercises = exercisesByDate[date].orEmpty()
        return StatsDayDetail(
            date = date,
            daily = dailyByDate[date.toString()],
            sleeps = sleeps,
            exercises = exercises,
        )
    }

    fun setRange(range: StatsRange) {
        _range.value = range
        _anchor.value = LocalDate.now()
    }

    fun previousPeriod() {
        _anchor.value = when (_range.value) {
            StatsRange.Week -> _anchor.value.minusWeeks(1)
            StatsRange.Month -> _anchor.value.minusMonths(1)
            StatsRange.Year -> _anchor.value.minusYears(1)
            else -> _anchor.value
        }
    }

    /** B-M5: 只要 canGoNextPeriod 为 true，就允许向后翻页并夹紧到 today。 */
    fun nextPeriod() {
        if (!state.value.canGoNextPeriod) return
        val today = LocalDate.now()
        val next = when (_range.value) {
            StatsRange.Week -> _anchor.value.plusWeeks(1)
            StatsRange.Month -> _anchor.value.plusMonths(1)
            StatsRange.Year -> _anchor.value.plusYears(1)
            else -> _anchor.value
        }
        _anchor.value = minOf(next, today)
    }

    fun jumpPeriodToToday() { _anchor.value = LocalDate.now() }

    fun previousCalendarMonth() {
        _calendarMonth.value = _calendarMonth.value.minusMonths(1)
        _selectedDate.value = _calendarMonth.value.atDay(1)
    }

    fun nextCalendarMonth() {
        val next = _calendarMonth.value.plusMonths(1)
        if (!next.isAfter(YearMonth.now())) {
            _calendarMonth.value = next
            _selectedDate.value = next.atDay(1)
        }
    }

    fun selectCalendarDay(date: LocalDate) {
        _selectedDate.value = date
        _calendarMonth.value = YearMonth.from(date)
    }

    fun jumpToHistoryMonth(month: YearMonth) {
        if (month.isAfter(YearMonth.now())) return
        _calendarMonth.value = month
        _selectedDate.value = month.atDay(1)
    }

    fun jumpToToday() {
        val today = LocalDate.now()
        _calendarMonth.value = YearMonth.from(today)
        _selectedDate.value = today
    }

    /** Toggles habit completion for today or any past date directly from the main calendar. */
    fun toggleHabitCheckIn(habitId: String, date: LocalDate) {
        if (date.isAfter(LocalDate.now())) return
        val isDone = latestCheckInStatusByKey[habitId to date.toString()] == HabitCheckIn.StatusDone
        viewModelScope.launch {
            if (isDone) {
                habitRepo.clearStatus(habitId, date)
            } else {
                habitRepo.setStatus(habitId, date, HabitCheckIn.StatusDone)
            }
        }
    }

    private data class StatsNavInputs(
        val range: StatsRange,
        val calendarMonth: YearMonth,
        val selectedDate: LocalDate,
        val anchor: LocalDate,
    )

    private data class StatsPrefs(
        val weekStartDay: DayOfWeek,
        val hideShortNightWalks: Boolean,
        val unitSystem: UnitSystem,
        val dailyGoals: DailyGoals,
    )

    private data class ChartSource(
        val daily: List<DailyHealthSnapshot>,
        val sleeps: List<SleepSession>,
        val exercises: List<ExerciseSession>,
    )

    private data class HabitSource(
        val habits: List<HabitDefinition>,
        val checkIns: List<HabitCheckIn>,
    )

    private fun buildHistoryMonths(
        daily: List<DailyHealthSnapshot>,
        sleeps: List<SleepSession>,
        exercises: List<ExerciseSession>,
        zone: ZoneId,
    ): List<StatsHistoryMonth> {
        val datesByMonth = linkedMapOf<YearMonth, MutableSet<LocalDate>>()
        fun add(date: LocalDate) {
            datesByMonth.getOrPut(YearMonth.from(date)) { mutableSetOf() }.add(date)
        }
        daily.filter { it.hasChartableData() }.forEach {
            runCatching { LocalDate.parse(it.date) }.getOrNull()?.let(::add)
        }
        sleeps.filter { it.totalMinutes > 0 }.forEach {
            sleepDisplayDate(it, zone)?.let(::add)
        }
        exercises.forEach {
            runCatching {
                Instant.ofEpochMilli(it.startEpochMs).atZone(zone).toLocalDate()
            }.getOrNull()?.let(::add)
        }
        return datesByMonth
            .map { (month, dates) -> StatsHistoryMonth(month, dates.size) }
            .sortedWith(compareByDescending<StatsHistoryMonth> { it.yearMonth.year }.thenByDescending { it.yearMonth.monthValue })
    }

    private companion object {
        val HISTORY_START: LocalDate = LocalDate.of(1900, 1, 1)
        val MAX_DATE: LocalDate = LocalDate.of(9999, 12, 31)
        val MAX_INSTANT: Instant = Instant.ofEpochMilli(Long.MAX_VALUE)
    }
}

private fun DailyHealthSnapshot.hasAnyDisplayData(): Boolean =
    steps > 0 ||
        (distanceMeters ?: 0.0) > 0.0 ||
        (activeCalories ?: 0.0) > 0.0 ||
        (activeMinutes ?: 0L) > 0L ||
        (floorsClimbed ?: 0.0) > 0.0 ||
        (avgHeartRate ?: 0) > 0 ||
        (restingHeartRate ?: 0) > 0 ||
        (avgStress ?: 0) > 0 ||
        (maxStress ?: 0) > 0 ||
        (avgSpo2 ?: 0) > 0 ||
        (avgRespiration ?: 0.0) > 0.0 ||
        (hrv ?: 0) > 0 ||
        (weightKg ?: 0.0) > 0.0
