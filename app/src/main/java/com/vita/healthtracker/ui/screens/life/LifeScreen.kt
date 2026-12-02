package com.vita.healthtracker.ui.screens.life

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import com.vita.healthtracker.R
import com.vita.healthtracker.VitaApplication
import com.vita.healthtracker.data.local.entity.CycleEntry
import com.vita.healthtracker.data.local.entity.HabitCheckIn
import com.vita.healthtracker.data.local.entity.HabitDefinition
import com.vita.healthtracker.domain.MoodDaily
import com.vita.healthtracker.data.local.entity.SleepSession
import com.vita.healthtracker.domain.CycleLogLogic
import com.vita.healthtracker.domain.CyclePeriod
import com.vita.healthtracker.domain.CyclePredictionDisplay
import com.vita.healthtracker.domain.CycleRecordType
import com.vita.healthtracker.domain.DayStatus
import com.vita.healthtracker.domain.MoodCatalog
import com.vita.healthtracker.domain.PredictionConfidence
import com.vita.healthtracker.ui.theme.LocalVitaDarkTheme
import com.vita.healthtracker.ui.theme.VitaColors
import com.vita.healthtracker.ui.theme.VitaGradients
import com.vita.healthtracker.ui.theme.readableOnSurface
import com.vita.healthtracker.ui.vitaViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
fun LifeScreen(navController: NavController) {
    val vm = vitaViewModel<LifeViewModel>()
    val state by vm.state.collectAsStateWithLifecycle()
    val appContext = LocalContext.current.applicationContext as VitaApplication
    val cycleTrackingEnabled by appContext.container.settingsPreferences.cycleTrackingEnabled
        .collectAsStateWithLifecycle(initialValue = true)
    val lifecycleOwner = LocalLifecycleOwner.current

    // B-H10: 页面恢复前台时刷新 today，跨午夜自动更新统计与打卡日期。
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshToday()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var flow by rememberSaveable { mutableIntStateOf(2) }
    var markStart by rememberSaveable { mutableStateOf(false) }
    var cycleRecordType by rememberSaveable { mutableStateOf(CycleRecordType.PERIOD) }
    var selectedCycleSymptoms by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var customCycleSymptom by rememberSaveable { mutableStateOf("") }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showHabitDialog by rememberSaveable { mutableStateOf(false) }
    var newHabitName by rememberSaveable { mutableStateOf("") }
    var expandedPeriods by rememberSaveable { mutableStateOf(false) }
    var cycleExpanded by rememberSaveable { mutableStateOf(false) }
    // B-M7: 跟踪正在编辑的经期锚点；跟随编辑中的最新起始日更新，且仅在 LaunchedEffect 中安全关闭。
    var editingPeriodAnchor by remember { mutableStateOf<LocalDate?>(null) }
    val canLogCycle = cycleRecordType != CycleRecordType.SYMPTOMS || selectedCycleSymptoms.isNotEmpty()
    val datePickerState = androidx.compose.material3.rememberDateRangePickerState()

    val editingPeriod = remember(editingPeriodAnchor, state.cyclePeriods) {
        val anchor = editingPeriodAnchor ?: return@remember null
        state.cyclePeriods.firstOrNull { p ->
            !anchor.isBefore(p.startDate.minusDays(2)) && !anchor.isAfter(p.endDate.plusDays(2))
        }
    }
    LaunchedEffect(editingPeriod?.startDate) {
        editingPeriod?.let { editingPeriodAnchor = it.startDate }
    }
    LaunchedEffect(editingPeriodAnchor, editingPeriod, cycleTrackingEnabled) {
        if (!cycleTrackingEnabled || (editingPeriodAnchor != null && editingPeriod == null)) {
            editingPeriodAnchor = null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            HabitTodaySection(
                today = state.today,
                habits = state.habits,
                checkIns = state.habitCheckIns,
                onOpenDetail = { navController.navigate("habit_detail") },
                onAddHabit = { showHabitDialog = true },
                onMark = { habitId, date, status, current ->
                    vm.markHabit(habitId, date, status, current)
                },
            )
        }

        item {
            MoodSummaryCard(
                today = state.today,
                moodDaily = state.moodDaily,
                onClick = { navController.navigate("mood_journal") },
            )
        }

        // P-3.7: 仅当设置中开启生理周期追踪时展示 CycleSection。
        if (cycleTrackingEnabled) {
            item {
                CycleSection(
                    state = state,
                    expanded = cycleExpanded,
                    onExpandedChange = { cycleExpanded = it },
                    flow = flow,
                    onFlowChange = { flow = it },
                    recordType = cycleRecordType,
                    onRecordTypeChange = { cycleRecordType = it },
                    markStart = markStart,
                    onMarkStartChange = { markStart = it },
                    selectedSymptoms = selectedCycleSymptoms,
                    symptomOptions = state.symptomOptions,
                    customSymptom = customCycleSymptom,
                    onCustomSymptomChange = { customCycleSymptom = it },
                    onToggleSymptom = { symptom ->
                        selectedCycleSymptoms = if (symptom in selectedCycleSymptoms) {
                            selectedCycleSymptoms - symptom
                        } else {
                            selectedCycleSymptoms + symptom
                        }
                    },
                    onAddCustomSymptom = {
                        val symptom = customCycleSymptom.trim()
                        if (symptom.isNotBlank() && symptom !in selectedCycleSymptoms) {
                            selectedCycleSymptoms = selectedCycleSymptoms + symptom
                        }
                        customCycleSymptom = ""
                    },
                    expandedPeriods = expandedPeriods,
                    onExpandedPeriodsChange = { expandedPeriods = it },
                    onOpenDatePicker = { showDatePicker = true },
                    onLogToday = {
                        vm.logCycleRange(
                            startDate = state.today,
                            endDate = state.today,
                            flow = flow,
                            isStart = markStart,
                            recordType = cycleRecordType,
                            symptoms = selectedCycleSymptoms.toSet(),
                        )
                    },
                    onDeletePeriod = { period -> vm.deleteCyclePeriod(period) },
                    onDeleteCycle = { date -> vm.deleteCycle(date) },
                    onEditPeriod = { period -> editingPeriodAnchor = period.startDate },
                )
            }
        }
    }

    if (cycleTrackingEnabled && editingPeriod != null) {
        PeriodEditorSheet(
            today = state.today,
            period = editingPeriod,
            symptomOptions = state.symptomOptions,
            onSetFlow = { day, level ->
                if (level > 0 && day.isBefore(editingPeriod.startDate)) {
                    editingPeriodAnchor = day
                } else if (level <= 0 && day == editingPeriod.startDate && editingPeriod.days > 1) {
                    editingPeriodAnchor = day.plusDays(1)
                }
                vm.setDayFlow(day, level)
            },
            onSetSymptoms = vm::setDaySymptoms,
            onSetStart = { date ->
                editingPeriodAnchor = date
                vm.setPeriodStartDay(editingPeriod, date)
            },
            onDismiss = { editingPeriodAnchor = null },
        )
    }

    if (showHabitDialog) {
        AlertDialog(
            onDismissRequest = {
                showHabitDialog = false
                newHabitName = ""
            },
            title = { Text("新增习惯") },
            text = {
                OutlinedTextField(
                    value = newHabitName,
                    onValueChange = { newHabitName = it },
                    label = { Text("习惯名称") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.createHabit(newHabitName)
                        showHabitDialog = false
                        newHabitName = ""
                    },
                    enabled = newHabitName.isNotBlank(),
                ) { Text("添加") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showHabitDialog = false
                        newHabitName = ""
                    },
                ) { Text("取消") }
            },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }

    if (cycleTrackingEnabled && showDatePicker) {
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        showDatePicker = false
                        val startMillis = datePickerState.selectedStartDateMillis
                        val endMillis = datePickerState.selectedEndDateMillis ?: startMillis
                        if (startMillis != null && endMillis != null) {
                            val startDate = Instant.ofEpochMilli(startMillis).atZone(ZoneId.of("UTC")).toLocalDate()
                            val endDate = Instant.ofEpochMilli(endMillis).atZone(ZoneId.of("UTC")).toLocalDate()
                            vm.logCycleRange(
                                startDate = startDate,
                                endDate = endDate,
                                flow = flow,
                                isStart = markStart,
                                recordType = cycleRecordType,
                                symptoms = selectedCycleSymptoms.toSet(),
                            )
                        }
                    },
                    enabled = canLogCycle,
                ) { Text("确定") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            }
        ) {
            androidx.compose.material3.DateRangePicker(
                state = datePickerState,
                title = { Text(text = "选择记录范围", modifier = Modifier.padding(16.dp)) },
                headline = { Text(text = "请选择起止日期", modifier = Modifier.padding(horizontal = 16.dp)) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CycleSection(
    state: LifeUiState,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    flow: Int,
    onFlowChange: (Int) -> Unit,
    recordType: CycleRecordType,
    onRecordTypeChange: (CycleRecordType) -> Unit,
    markStart: Boolean,
    onMarkStartChange: (Boolean) -> Unit,
    selectedSymptoms: List<String>,
    symptomOptions: List<String>,
    customSymptom: String,
    onCustomSymptomChange: (String) -> Unit,
    onToggleSymptom: (String) -> Unit,
    onAddCustomSymptom: () -> Unit,
    expandedPeriods: Boolean,
    onExpandedPeriodsChange: (Boolean) -> Unit,
    onOpenDatePicker: () -> Unit,
    onLogToday: () -> Unit,
    onDeletePeriod: (CyclePeriod) -> Unit,
    onDeleteCycle: (String) -> Unit,
    onEditPeriod: (CyclePeriod) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "生理期",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { onExpandedChange(!expanded) }) {
                Text(if (expanded) "收起" else "管理")
            }
        }

        BayesianPredictionCard(
            state = state,
            modifier = Modifier.clickable { onExpandedChange(!expanded) },
        )

        if (expanded) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(
                    modifier = Modifier
                        .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                        .padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("录入与补录", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = onOpenDatePicker) {
                            Icon(Icons.Outlined.DateRange, contentDescription = "选择日期")
                        }
                    }
                    Row(
                        modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = recordType == CycleRecordType.PERIOD,
                            onClick = { onRecordTypeChange(CycleRecordType.PERIOD) },
                            label = { Text("月经") },
                        )
                        FilterChip(
                            selected = recordType == CycleRecordType.SPOTTING,
                            onClick = { onRecordTypeChange(CycleRecordType.SPOTTING) },
                            label = { Text("点滴出血") },
                        )
                        FilterChip(
                            selected = recordType == CycleRecordType.SYMPTOMS,
                            onClick = { onRecordTypeChange(CycleRecordType.SYMPTOMS) },
                            label = { Text("仅症状") },
                        )
                    }
                    if (recordType == CycleRecordType.PERIOD) {
                        Row(
                            modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(1 to "点滴", 2 to "轻", 3 to "中", 4 to "重").forEach { (level, label) ->
                                FilterChip(
                                    selected = flow == level,
                                    onClick = { onFlowChange(level) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                    Text(
                        text = "症状",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        (symptomOptions + selectedSymptoms).distinct().forEach { symptom ->
                            FilterChip(
                                selected = symptom in selectedSymptoms,
                                onClick = { onToggleSymptom(symptom) },
                                label = { Text(symptom) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = customSymptom,
                            onValueChange = onCustomSymptomChange,
                            label = { Text("新增症状") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onAddCustomSymptom,
                            enabled = customSymptom.isNotBlank(),
                        ) {
                            Text("添加")
                        }
                    }
                    Row(
                        modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (recordType == CycleRecordType.PERIOD) {
                            FilterChip(
                                selected = markStart,
                                onClick = { onMarkStartChange(!markStart) },
                                label = { Text("标记为周期起始日") },
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        AssistChip(
                            onClick = onLogToday,
                            enabled = recordType != CycleRecordType.SYMPTOMS || selectedSymptoms.isNotEmpty(),
                            label = {
                                Text(
                                    when (recordType) {
                                        CycleRecordType.SPOTTING -> "记录点滴"
                                        CycleRecordType.SYMPTOMS -> "记录症状"
                                        CycleRecordType.PERIOD -> stringResource(R.string.cycle_log_period)
                                    }
                                )
                            },
                            leadingIcon = { Icon(Icons.Outlined.Favorite, contentDescription = null, tint = VitaColors.secondary) },
                            colors = AssistChipDefaults.assistChipColors(),
                        )
                    }
                }
            }

            // 经期段落、点滴出血和仅症状记录合并成一条按时间倒序的时间线。
            val timeline = remember(state.cyclePeriods, state.spottingEntries, state.symptomOnlyEntries) {
                buildList<CycleTimelineItem> {
                    state.cyclePeriods.forEach { add(CycleTimelineItem.Period(it)) }
                    state.spottingEntries.forEach { entry ->
                        runCatching { LocalDate.parse(entry.date) }.getOrNull()?.let {
                            add(CycleTimelineItem.Spotting(entry, it))
                        }
                    }
                    state.symptomOnlyEntries.forEach { entry ->
                        runCatching { LocalDate.parse(entry.date) }.getOrNull()?.let {
                            add(CycleTimelineItem.Symptoms(entry, it))
                        }
                    }
                }.sortedByDescending { it.sortDate }
            }
            if (timeline.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "周期记录",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (timeline.size > 4) {
                        TextButton(onClick = { onExpandedPeriodsChange(!expandedPeriods) }) {
                            Text(if (expandedPeriods) "收起" else "查看全部")
                        }
                    }
                }
                Text(
                    text = "点经期可逐天修改经量、症状和起始日；无出血的症状会单独保留。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val displayItems = if (expandedPeriods) timeline else timeline.take(4)
                displayItems
                    .groupBy { it.sortDate.year }
                    .toList()
                    .sortedByDescending { it.first }
                    .forEach { (year, items) ->
                        Text(
                            text = "${year}年",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        items.forEach { item ->
                            when (item) {
                                is CycleTimelineItem.Period -> CyclePeriodRow(
                                    period = item.period,
                                    onClick = { onEditPeriod(item.period) },
                                    onDelete = { onDeletePeriod(item.period) },
                                )
                                is CycleTimelineItem.Spotting -> CycleSpottingRow(
                                    entry = item.entry,
                                    onDelete = { onDeleteCycle(item.entry.date) },
                                )
                                is CycleTimelineItem.Symptoms -> CycleSymptomOnlyRow(
                                    entry = item.entry,
                                    onDelete = { onDeleteCycle(item.entry.date) },
                                )
                            }
                        }
                    }
            }
        }
    }
}

/** 周期时间线项: 经期段落、单日点滴出血或仅症状记录, 按日期混排。 */
private sealed interface CycleTimelineItem {
    val sortDate: LocalDate

    data class Period(val period: CyclePeriod) : CycleTimelineItem {
        override val sortDate: LocalDate get() = period.startDate
    }

    data class Spotting(val entry: CycleEntry, val date: LocalDate) : CycleTimelineItem {
        override val sortDate: LocalDate get() = date
    }

    data class Symptoms(val entry: CycleEntry, val date: LocalDate) : CycleTimelineItem {
        override val sortDate: LocalDate get() = date
    }
}

@Composable
private fun HabitTodaySection(
    today: LocalDate,
    habits: List<HabitDefinition>,
    checkIns: List<HabitCheckIn>,
    onOpenDetail: () -> Unit,
    onAddHabit: () -> Unit,
    onMark: (String, LocalDate, Int, Int?) -> Unit,
) {
    val statusMap = remember(checkIns) { checkIns.associateBy { it.habitId to it.date } }
    val pendingHabits = habits.filter { habit -> statusMap[habit.id to today.toString()] == null }
    val doneCount = habits.count { habit ->
        statusMap[habit.id to today.toString()]?.status == HabitCheckIn.StatusDone
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "习惯记录",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onAddHabit) {
                Icon(Icons.Outlined.Add, contentDescription = "新增习惯", tint = VitaColors.primary)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenDetail),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = VitaColors.active)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "今日待打卡",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "${today.format(DateTimeFormatter.ofPattern("M月d日"))} · 已完成 $doneCount / ${habits.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = "查看习惯日历",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                when {
                    habits.isEmpty() -> {
                        Text(
                            "还没有习惯。点右上角 + 添加一个。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    pendingHabits.isEmpty() -> {
                        Text(
                            "今天的习惯都处理完了，点进来可以查看日历和补打卡。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    else -> {
                        val isDark = LocalVitaDarkTheme.current
                        pendingHabits.forEach { habit ->
                            val accent = Color(habit.colorHex)
                            val readableAccent = accent.readableOnSurface(isDark)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.22f else 0.50f))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(accent, CircleShape),
                                )
                                Text(
                                    text = habit.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                HabitStatusButton(
                                    selected = false,
                                    icon = Icons.Outlined.Close,
                                    contentDescription = "标记未完成",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    onClick = { onMark(habit.id, today, HabitCheckIn.StatusMissed, null) },
                                )
                                HabitStatusButton(
                                    selected = false,
                                    icon = Icons.Outlined.Check,
                                    contentDescription = "标记完成",
                                    color = readableAccent,
                                    onClick = { onMark(habit.id, today, HabitCheckIn.StatusDone, null) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitRecordSection(
    habits: List<HabitDefinition>,
    checkIns: List<HabitCheckIn>,
    rangeDays: Int,
    onRangeChange: (Int) -> Unit,
    onAddHabit: () -> Unit,
    onMark: (String, LocalDate, Int, Int?) -> Unit,
    onArchive: (String) -> Unit,
) {
    val today = LocalDate.now()
    val visibleDates = remember(rangeDays, today) {
        (rangeDays - 1 downTo 0).map { today.minusDays(it.toLong()) }
    }
    val weekDates = remember(today) {
        (6 downTo 0).map { today.minusDays(it.toLong()) }
    }
    val statusMap = remember(checkIns) {
        checkIns.associateBy { it.habitId to it.date }
    }
    val todayDone = habits.count { habit ->
        statusMap[habit.id to today.toString()]?.status == HabitCheckIn.StatusDone
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "习惯记录",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onAddHabit) {
                Icon(Icons.Outlined.Add, contentDescription = "新增习惯", tint = VitaColors.primary)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(1 to "1天", 7 to "7天", 28 to "4周", 84 to "12周").forEach { (days, label) ->
                FilterChip(
                    selected = rangeDays == days,
                    onClick = { onRangeChange(days) },
                    label = { Text(label) },
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "已记录的行为",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "${today.format(DateTimeFormatter.ofPattern("M月d日"))} · 今天",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Text(
                        "$todayDone / ${habits.size}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                HabitWeekStrip(
                    habits = habits,
                    dates = weekDates,
                    statusMap = statusMap,
                )

                if (habits.isEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = VitaColors.primary)
                        Text(
                            "点右上角 + 自定义习惯，然后每天打卡。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 10.dp),
                        )
                    }
                } else {
                    habits.forEach { habit ->
                        HabitCheckRow(
                            habit = habit,
                            dates = visibleDates,
                            today = today,
                            statusMap = statusMap,
                            onMark = onMark,
                            onArchive = onArchive,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitWeekStrip(
    habits: List<HabitDefinition>,
    dates: List<LocalDate>,
    statusMap: Map<Pair<String, String>, HabitCheckIn>,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        dates.forEach { date ->
            val doneCount = habits.count { habit ->
                statusMap[habit.id to date.toString()]?.status == HabitCheckIn.StatusDone
            }
            val color = when {
                habits.isEmpty() -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.46f)
                doneCount == habits.size -> VitaColors.primary.copy(alpha = 0.86f)
                doneCount > 0 -> VitaColors.primary.copy(alpha = 0.34f)
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(color),
                )
                Text(
                    text = weekdayLabel(date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                if (date == LocalDate.now()) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(MaterialTheme.colorScheme.onSurface, CircleShape),
                    )
                } else {
                    Spacer(modifier = Modifier.size(5.dp))
                }
            }
        }
    }
}

@Composable
private fun HabitCheckRow(
    habit: HabitDefinition,
    dates: List<LocalDate>,
    today: LocalDate,
    statusMap: Map<Pair<String, String>, HabitCheckIn>,
    onMark: (String, LocalDate, Int, Int?) -> Unit,
    onArchive: (String) -> Unit,
) {
    val isDark = LocalVitaDarkTheme.current
    val accent = Color(habit.colorHex)
    val readableAccent = accent.readableOnSurface(isDark)
    val todayStatus = statusMap[habit.id to today.toString()]?.status
    val doneDays = dates.count { date ->
        statusMap[habit.id to date.toString()]?.status == HabitCheckIn.StatusDone
    }
    val progress = if (dates.isEmpty()) 0f else doneDays.toFloat() / dates.size.toFloat()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.22f else 0.50f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(accent, CircleShape),
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = habit.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onArchive(habit.id) }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = "删除习惯",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = readableAccent,
                    trackColor = readableAccent.copy(alpha = 0.14f),
                    modifier = Modifier.weight(1f).height(5.dp),
                )
                Text(
                    text = "$doneDays/${dates.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HabitStatusButton(
            selected = todayStatus == HabitCheckIn.StatusMissed,
            icon = Icons.Outlined.Close,
            contentDescription = "标记未完成",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = { onMark(habit.id, today, HabitCheckIn.StatusMissed, todayStatus) },
        )
        HabitStatusButton(
            selected = todayStatus == HabitCheckIn.StatusDone,
            icon = Icons.Outlined.Check,
            contentDescription = "标记完成",
            color = readableAccent,
            onClick = { onMark(habit.id, today, HabitCheckIn.StatusDone, todayStatus) },
        )
    }
}

@Composable
private fun HabitStatusButton(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    color: Color,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) color.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)),
    ) {
        Icon(icon, contentDescription = contentDescription, tint = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun weekdayLabel(date: LocalDate): String = when (date.dayOfWeek) {
    java.time.DayOfWeek.MONDAY -> "一"
    java.time.DayOfWeek.TUESDAY -> "二"
    java.time.DayOfWeek.WEDNESDAY -> "三"
    java.time.DayOfWeek.THURSDAY -> "四"
    java.time.DayOfWeek.FRIDAY -> "五"
    java.time.DayOfWeek.SATURDAY -> "六"
    java.time.DayOfWeek.SUNDAY -> "日"
}

@Composable
private fun SleepRow(sleep: SleepSession) {
    val date = Instant.ofEpochMilli(sleep.startEpochMs)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(DateTimeFormatter.ofPattern("M/d EEEE"))
    
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.small)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Bedtime, contentDescription = null, tint = VitaColors.tertiary, modifier = Modifier.size(24.dp))
            Column(modifier = Modifier.weight(1f).padding(start = 16.dp)) {
                Text(date, color = MaterialTheme.colorScheme.onSurface)
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${sleep.totalMinutes / 60}h ${sleep.totalMinutes % 60}m",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VitaColors.tertiary
                    )
                    Text(
                        "深睡: ${sleep.deepMinutes / 60}h ${sleep.deepMinutes % 60}m",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CyclePeriodRow(period: CyclePeriod, onClick: () -> Unit, onDelete: () -> Unit) {
    val fmt = DateTimeFormatter.ofPattern("M月d日")
    val dateRange = if (period.days == 1) {
        period.startDate.format(fmt)
    } else {
        "${period.startDate.format(fmt)} — ${period.endDate.format(fmt)}"
    }
    val symptoms = period.entries
        .flatMap { CycleLogLogic.decodeSymptoms(it.symptomsCsv) }
        .distinct()

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.small)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(dateRange, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "  ${period.days}天",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VitaColors.secondary,
                    )
                }
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    // Flow dots showing average flow
                    repeat(period.avgFlow.coerceIn(0, 4)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(VitaColors.secondary),
                        )
                    }
                    repeat((4 - period.avgFlow).coerceAtLeast(0)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(VitaColors.secondary.copy(alpha = 0.15f)),
                        )
                    }
                    Text(
                        text = "  ${flowLabel(period.avgFlow)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (symptoms.isNotEmpty()) {
                    Text(
                        text = symptoms.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "删除")
            }
        }
    }
}

@Composable
private fun CycleSpottingRow(entry: CycleEntry, onDelete: () -> Unit) {
    val fmt = DateTimeFormatter.ofPattern("M月d日")
    val dateText = runCatching { LocalDate.parse(entry.date).format(fmt) }.getOrElse { entry.date }
    val symptoms = CycleLogLogic.decodeSymptoms(entry.symptomsCsv)

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.small)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(dateText, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(VitaColors.secondary),
                    )
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(VitaColors.secondary.copy(alpha = 0.15f)),
                        )
                    }
                    Text(
                        text = "  点滴出血",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (symptoms.isNotEmpty()) {
                    Text(
                        text = symptoms.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "删除")
            }
        }
    }
}

@Composable
private fun CycleSymptomOnlyRow(entry: CycleEntry, onDelete: () -> Unit) {
    val fmt = DateTimeFormatter.ofPattern("M月d日")
    val dateText = runCatching { LocalDate.parse(entry.date).format(fmt) }.getOrElse { entry.date }
    val symptoms = CycleLogLogic.decodeSymptoms(entry.symptomsCsv)

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.small)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Favorite, contentDescription = null, tint = VitaColors.primary, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                Text(dateText, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = if (symptoms.isEmpty()) "症状记录" else symptoms.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "删除")
            }
        }
    }
}

private fun flowLabel(flow: Int): String = when (flow) {
    1 -> "点滴"
    2 -> "轻"
    3 -> "中"
    4 -> "重"
    else -> "—"
}

// ──── 经期逐日编辑器 ────────────────────────────────────────

/**
 * 经期编辑器: 列出该段经期前一天到后一天的每一天,
 * 逐天改经量 (无=删除该天)、展开编辑当天症状、把任意一天设为起始日。
 * 所有修改即点即存, 数据流刷新后列表自动跟上。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PeriodEditorSheet(
    today: LocalDate,
    period: CyclePeriod,
    symptomOptions: List<String>,
    onSetFlow: (LocalDate, Int) -> Unit,
    onSetSymptoms: (LocalDate, Set<String>) -> Unit,
    onSetStart: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val fmt = remember { DateTimeFormatter.ofPattern("M月d日") }
    val entriesByDate = period.entries.associateBy { it.date }
    // 前后各留一天空位, 方便把经期往前/往后扩一天; 不能编辑未来。
    val days = remember(period.startDate, period.endDate, today) {
        buildList {
            var day = period.startDate.minusDays(1)
            val end = minOf(period.endDate.plusDays(1), today)
            while (!day.isAfter(end)) {
                add(day)
                day = day.plusDays(1)
            }
        }
    }
    val explicitStartDate = period.entries.firstOrNull { it.isPeriodStart }?.date
    var symptomEditDate by remember { mutableStateOf<LocalDate?>(null) }

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "编辑经期 ${period.startDate.format(fmt)} — ${period.endDate.format(fmt)}",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "逐天点选经量（选「无」即删除该天）；点「症状」编辑当天症状；「起」标记预测用的起始日。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            days.forEach { day ->
                val entry = entriesByDate[day.toString()]
                val isStart = if (explicitStartDate != null) {
                    entry?.isPeriodStart == true
                } else {
                    day == period.startDate
                }
                val daySymptoms = CycleLogLogic.decodeSymptoms(entry?.symptomsCsv)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (entry != null) VitaColors.secondary.copy(alpha = 0.08f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
                            RoundedCornerShape(12.dp),
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.width(72.dp)) {
                            Text(
                                text = day.format(fmt),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (isStart && entry != null) {
                                Text(
                                    text = "起始日",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VitaColors.secondary,
                                )
                            }
                        }
                        FlowLevelSelector(
                            current = entry?.flow ?: 0,
                            onSelect = { level -> onSetFlow(day, level) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (entry != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!isStart) {
                                AssistChip(
                                    onClick = { onSetStart(day) },
                                    label = { Text("设为起始日", style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                            AssistChip(
                                onClick = {
                                    symptomEditDate = if (symptomEditDate == day) null else day
                                },
                                label = {
                                    Text(
                                        text = if (daySymptoms.isEmpty()) "症状" else "症状 (${daySymptoms.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                            )
                            if (daySymptoms.isNotEmpty() && symptomEditDate != day) {
                                Text(
                                    text = daySymptoms.joinToString("·"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        if (symptomEditDate == day) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                (symptomOptions + daySymptoms).distinct().forEach { symptom ->
                                    FilterChip(
                                        selected = symptom in daySymptoms,
                                        onClick = {
                                            val updated = if (symptom in daySymptoms) {
                                                daySymptoms.toSet() - symptom
                                            } else {
                                                daySymptoms.toSet() + symptom
                                            }
                                            onSetSymptoms(day, updated)
                                        },
                                        label = { Text(symptom, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End).padding(top = 4.dp),
            ) { Text("完成") }
        }
    }
}

/** 经量五档选择: 无 / 点滴 / 轻 / 中 / 重。 */
@Composable
private fun FlowLevelSelector(
    current: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(0 to "无", 1 to "滴", 2 to "轻", 3 to "中", 4 to "重").forEach { (level, label) ->
            val selected = current == level
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) VitaColors.secondary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    )
                    .clickable { onSelect(level) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ──── 周期预测卡片 ────────────────────────────────────────

@Composable
private fun BayesianPredictionCard(state: LifeUiState, modifier: Modifier = Modifier) {
    val prediction = state.prediction
    val todayStatus = state.todayStatus
    val dateFmt = DateTimeFormatter.ofPattern("M月d日")
    val isDark = LocalVitaDarkTheme.current

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .background(VitaGradients.cycleAccent, MaterialTheme.shapes.medium)
                .padding(20.dp)
                .fillMaxWidth(),
        ) {
            // 今日状态标签
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val statusColor = when (todayStatus) {
                    DayStatus.MENSTRUAL -> VitaColors.heart
                    DayStatus.PREDICTED_PERIOD -> VitaColors.secondary
                    DayStatus.OVULATION -> VitaColors.active
                    DayStatus.FERTILE -> VitaColors.fertileGreen
                    DayStatus.SAFE -> VitaColors.primary
                    DayStatus.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                val statusLabel = when (todayStatus) {
                    DayStatus.MENSTRUAL -> stringResource(R.string.cycle_status_menstrual)
                    DayStatus.PREDICTED_PERIOD -> stringResource(R.string.cycle_status_predicted)
                    DayStatus.OVULATION -> stringResource(R.string.cycle_status_ovulation)
                    DayStatus.FERTILE -> stringResource(R.string.cycle_status_fertile)
                    DayStatus.SAFE -> stringResource(R.string.cycle_status_low_fertility)
                    DayStatus.UNKNOWN -> stringResource(R.string.cycle_status_unknown)
                }
                Text(
                    text = "今日: ${todayStatus.emoji} $statusLabel",
                    style = MaterialTheme.typography.labelLarge,
                    color = statusColor,
                )
                if (prediction != null) {
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = if (todayStatus == DayStatus.MENSTRUAL && state.todayPeriodDay != null) {
                            "经期第 ${state.todayPeriodDay} 天"
                        } else {
                            "第 ${prediction.cycleDay} 天"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (prediction != null) {
                val countdown = CyclePredictionDisplay.countdown(
                    prediction = prediction,
                    todayStatus = todayStatus,
                    todayPeriodDay = state.todayPeriodDay,
                )
                // 倒计时
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 16.dp),
                ) {
                    Text(
                        text = countdown.value,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 48.sp,
                        ),
                        color = VitaColors.secondary,
                    )
                    Text(
                        text = countdown.unit,
                        style = MaterialTheme.typography.titleLarge,
                        color = VitaColors.secondary.copy(alpha = 0.85f),
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }

                // 预测日期 + 置信区间
                Text(
                    text = "下次预计: ${prediction.nextPeriodStart.format(dateFmt)} ± ${prediction.confidenceIntervalDays}天",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 4.dp),
                )

                Text(
                    text = "根据已记录的周期，近期平均约 %.1f 天，可能上下浮动 %.1f 天。".format(
                        prediction.posteriorMeanCycleLength,
                        prediction.posteriorStdCycleLength
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )

                // 受孕窗口
                Row(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("🟢", fontSize = 14.sp)
                    Text(
                        text = "受孕窗口: ${prediction.fertileWindowStart.format(dateFmt)} — ${prediction.fertileWindowEnd.format(dateFmt)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                // 排卵日
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("🟡", fontSize = 14.sp)
                    Text(
                        text = "排卵估计: ${prediction.ovulationEstimate.format(dateFmt)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                // 置信等级
                Row(
                    modifier = Modifier.padding(top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "预测置信度",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val progress = when (prediction.confidence) {
                        PredictionConfidence.LOW -> 0.33f
                        PredictionConfidence.MEDIUM -> 0.66f
                        PredictionConfidence.HIGH -> 1.0f
                    }
                    val progressColor = when (prediction.confidence) {
                        PredictionConfidence.LOW -> VitaColors.active
                        PredictionConfidence.MEDIUM -> VitaColors.secondary
                        PredictionConfidence.HIGH -> VitaColors.fertileGreen
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = progressColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Text(
                        text = "${prediction.confidence.labelCn} (${prediction.totalCyclesRecorded}个周期)",
                        style = MaterialTheme.typography.labelSmall,
                        color = progressColor,
                    )
                }
            } else {
                Text(
                    text = "至少记录 2 次经期后，就能开始给出预计日期",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Text(
                    text = "记录越完整，预计日期会越贴近你的实际节奏。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // P-4.4: 无论预测是否激活，常驻展示非医疗/非避孕免责声明。
            Text(
                text = stringResource(R.string.cycle_non_medical_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.28f else 0.55f),
                        shape = RoundedCornerShape(10.dp),
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * 生活页「情绪」入口卡：左侧今日心情发光体 + 标签/记录提示，右侧近 7 天迷你情绪条。
 * 点击进入情绪轨迹页 (mood_journal)。
 */
@Composable
private fun MoodSummaryCard(
    today: LocalDate,
    moodDaily: Map<String, MoodDaily>,
    onClick: () -> Unit,
) {
    val isDark = LocalVitaDarkTheme.current
    val week = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
    val todayDaily = moodDaily[today.toString()]
    val todayMood = MoodCatalog.byId(todayDaily?.dominantMoodId)
    val todayCount = todayDaily?.count ?: 0
    val logged = week.count { moodDaily.containsKey(it.toString()) }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.primaryAccent, MaterialTheme.shapes.medium)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 左侧留白槽位, 容纳今日情绪发光体。
            Box(modifier = Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                MoodGlyph(mood = todayMood, size = 52.dp, filled = todayMood != null)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "情绪轨迹",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = when {
                        todayMood == null -> "记录今天的心情"
                        todayCount > 1 -> "今天 · ${todayMood.label} · 记了 $todayCount 次"
                        else -> "今天 · ${todayMood.label}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = todayMood?.let { Color(it.colorHex).readableOnSurface(isDark) }
                        ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "近 7 天记了 $logged / 7 天",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    week.forEach { d ->
                        val m = MoodCatalog.byId(moodDaily[d.toString()]?.dominantMoodId)
                        MoodGlyph(mood = m, size = 18.dp, filled = m != null)
                    }
                }
            }
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "查看情绪轨迹",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
