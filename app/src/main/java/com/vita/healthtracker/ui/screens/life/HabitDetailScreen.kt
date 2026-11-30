package com.vita.healthtracker.ui.screens.life

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vita.healthtracker.R
import com.vita.healthtracker.VitaApplication
import com.vita.healthtracker.data.local.entity.HabitCheckIn
import com.vita.healthtracker.data.local.entity.HabitDefinition
import com.vita.healthtracker.ui.theme.VitaGradients
import com.vita.healthtracker.ui.theme.VitaOnSurfaceMuted
import com.vita.healthtracker.ui.theme.VitaPrimary
import com.vita.healthtracker.ui.vitaViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitDetailScreen(onBack: () -> Unit) {
    val vm = vitaViewModel<LifeViewModel>()
    val state by vm.state.collectAsStateWithLifecycle()
    val appContext = LocalContext.current.applicationContext as VitaApplication
    val weekStartDay by appContext.container.settingsPreferences.weekStartDay
        .collectAsStateWithLifecycle(initialValue = DayOfWeek.MONDAY)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.refreshToday()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var rangeDays by rememberSaveable { mutableIntStateOf(7) }
    var selectedDateText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var showHabitDialog by rememberSaveable { mutableStateOf(false) }
    var showManageDialog by rememberSaveable { mutableStateOf(false) }
    var newHabitName by rememberSaveable { mutableStateOf("") }
    var pendingDeleteHabit by remember { mutableStateOf<HabitDefinition?>(null) }
    var pendingRenameHabit by remember { mutableStateOf<HabitDefinition?>(null) }
    var renamedHabitName by rememberSaveable { mutableStateOf("") }
    val today = state.today
    val selectedDate = remember(selectedDateText, today) {
        val parsed = runCatching { LocalDate.parse(selectedDateText) }.getOrDefault(today)
        if (parsed.isAfter(today)) today else parsed
    }
    val dates = remember(rangeDays, today) { (rangeDays - 1 downTo 0).map { today.minusDays(it.toLong()) } }
    val calendarDates = remember(dates, weekStartDay) { buildHabitCalendarDates(dates, weekStartDay) }
    val statusMap = remember(state.habitCheckIns) { state.habitCheckIns.associateBy { it.habitId to it.date } }

    LaunchedEffect(rangeDays) {
        if (selectedDate !in dates) {
            selectedDateText = today.toString()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("习惯记录") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(onClick = { showManageDialog = true }) {
                        Text("管理")
                    }
                    IconButton(onClick = { showHabitDialog = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = "新增习惯")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                HabitProgressHeader(state.habitCurrentStreakDays, state.habitLongestStreakDays)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(1 to "1天", 7 to "7天", 28 to "4周", 84 to "12周").forEach { (days, label) ->
                        FilterChip(
                            selected = rangeDays == days,
                            onClick = { rangeDays = days },
                            label = { Text(label) },
                        )
                    }
                }
            }
            if (state.habits.isEmpty()) {
                item {
                    Text(
                        "还没有习惯。点右上角 + 添加一个。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                item {
                    HabitCalendarGrid(
                        calendarDates = calendarDates,
                        activeDates = dates.toSet(),
                        today = today,
                        weekStartDay = weekStartDay,
                        selectedDate = selectedDate,
                        habits = state.habits,
                        statusMap = statusMap,
                        onSelect = { date ->
                            if (!date.isAfter(today)) {
                                selectedDateText = date.toString()
                            }
                        },
                    )
                }
                item {
                    SelectedDateHabitEditor(
                        date = selectedDate,
                        habits = state.habits,
                        statusMap = statusMap,
                        onMark = { habit, date, status ->
                            val current = statusMap[habit.id to date.toString()]?.status
                            vm.markHabit(habit.id, date, status, current)
                        },
                    )
                }
                item {
                    HabitStatsSection(
                        habits = state.habits,
                        dates = dates,
                        statusMap = statusMap,
                    )
                }
            }
        }
    }

    if (showHabitDialog) {
        HabitCreateDialog(
            name = newHabitName,
            onNameChange = { newHabitName = it },
            onDismiss = {
                showHabitDialog = false
                newHabitName = ""
            },
            onConfirm = {
                vm.createHabit(newHabitName)
                showHabitDialog = false
                newHabitName = ""
            },
        )
    }

    if (showManageDialog) {
        HabitManageDialog(
            habits = state.habits,
            onDismiss = { showManageDialog = false },
            onRequestDelete = { habit ->
                showManageDialog = false
                pendingDeleteHabit = habit
            },
            onRequestRename = { habit ->
                showManageDialog = false
                pendingRenameHabit = habit
                renamedHabitName = habit.name
            },
        )
    }

    pendingRenameHabit?.let { habit ->
        AlertDialog(
            onDismissRequest = {
                pendingRenameHabit = null
                renamedHabitName = ""
            },
            title = { Text("修改习惯名称") },
            text = {
                OutlinedTextField(
                    value = renamedHabitName,
                    onValueChange = { renamedHabitName = it },
                    label = { Text("习惯名称") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.renameHabit(habit.id, renamedHabitName)
                        pendingRenameHabit = null
                        renamedHabitName = ""
                    },
                    enabled = renamedHabitName.isNotBlank(),
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingRenameHabit = null
                    renamedHabitName = ""
                }) { Text("取消") }
            },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }

    pendingDeleteHabit?.let { habit ->
        AlertDialog(
            onDismissRequest = { pendingDeleteHabit = null },
            title = { Text("删除习惯") },
            text = { Text("确定删除「${habit.name}」吗？历史打卡记录会保留在本机，但这个习惯不会再显示。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.archiveHabit(habit.id)
                        pendingDeleteHabit = null
                    },
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteHabit = null }) {
                    Text("取消")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}

@Composable
private fun HabitProgressHeader(currentStreak: Int, longestStreak: Int) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.Transparent), shape = MaterialTheme.shapes.medium) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.primaryAccent, MaterialTheme.shapes.medium)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("连续打卡", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Bottom) {
                Text("$currentStreak", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                Text("天当前连续", style = MaterialTheme.typography.bodyMedium, color = VitaOnSurfaceMuted, modifier = Modifier.padding(bottom = 9.dp))
                Spacer(modifier = Modifier.weight(1f))
                Text("最长 $longestStreak 天", style = MaterialTheme.typography.bodySmall, color = VitaOnSurfaceMuted)
            }
        }
    }
}

@Composable
private fun HabitCalendarGrid(
    calendarDates: List<LocalDate>,
    activeDates: Set<LocalDate>,
    today: LocalDate,
    weekStartDay: DayOfWeek,
    selectedDate: LocalDate,
    habits: List<HabitDefinition>,
    statusMap: Map<Pair<String, String>, HabitCheckIn>,
    onSelect: (LocalDate) -> Unit,
) {
    val weeks = remember(calendarDates) { calendarDates.chunked(7) }
    val weekdayHeaders = if (weekStartDay == DayOfWeek.SUNDAY) {
        listOf(
            stringResource(R.string.weekday_sun_short),
            stringResource(R.string.weekday_mon_short),
            stringResource(R.string.weekday_tue_short),
            stringResource(R.string.weekday_wed_short),
            stringResource(R.string.weekday_thu_short),
            stringResource(R.string.weekday_fri_short),
            stringResource(R.string.weekday_sat_short),
        )
    } else {
        listOf(
            stringResource(R.string.weekday_mon_short),
            stringResource(R.string.weekday_tue_short),
            stringResource(R.string.weekday_wed_short),
            stringResource(R.string.weekday_thu_short),
            stringResource(R.string.weekday_fri_short),
            stringResource(R.string.weekday_sat_short),
            stringResource(R.string.weekday_sun_short),
        )
    }
    Card(colors = CardDefaults.cardColors(containerColor = Color.Transparent), shape = MaterialTheme.shapes.medium) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                weekdayHeaders.forEach { label ->
                    Text(
                        label,
                        style = MaterialTheme.typography.bodySmall,
                        color = VitaOnSurfaceMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            weeks.forEachIndexed { index, week ->
                val monthTitle = monthTitleForWeek(week, index == 0)
                if (monthTitle != null) {
                    Text(
                        monthTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = if (index == 0) 0.dp else 6.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        HabitCalendarDateCell(
                            date = date,
                            isActive = date in activeDates,
                            isFuture = date.isAfter(today),
                            isSelected = date == selectedDate,
                            habits = habits,
                            statusMap = statusMap,
                            onClick = { onSelect(date) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitCalendarDateCell(
    date: LocalDate,
    isActive: Boolean,
    isFuture: Boolean,
    isSelected: Boolean,
    habits: List<HabitDefinition>,
    statusMap: Map<Pair<String, String>, HabitCheckIn>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val background = when {
        isFuture -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.04f)
        isSelected -> VitaPrimary.copy(alpha = 0.22f)
        isActive -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.08f)
    }
    val dayColor = when {
        isFuture -> VitaOnSurfaceMuted.copy(alpha = 0.25f)
        isSelected -> MaterialTheme.colorScheme.onSurface
        isActive -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> VitaOnSurfaceMuted.copy(alpha = 0.38f)
    }
    Column(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(enabled = !isFuture, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodySmall,
            color = dayColor,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            habits.take(4).forEach { habit ->
                val status = statusMap[habit.id to date.toString()]?.status
                val color = when (status) {
                    HabitCheckIn.StatusDone -> Color(habit.colorHex)
                    HabitCheckIn.StatusMissed -> VitaOnSurfaceMuted.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isActive) 0.7f else 0.2f)
                }
                Box(modifier = Modifier.size(5.dp).background(color, CircleShape))
            }
        }
    }
}

@Composable
private fun SelectedDateHabitEditor(
    date: LocalDate,
    habits: List<HabitDefinition>,
    statusMap: Map<Pair<String, String>, HabitCheckIn>,
    onMark: (HabitDefinition, LocalDate, Int) -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.Transparent), shape = MaterialTheme.shapes.medium) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        date.format(DateTimeFormatter.ofPattern("M月d日")),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "打卡记录",
                        style = MaterialTheme.typography.bodySmall,
                        color = VitaOnSurfaceMuted,
                    )
                }
            }
            habits.forEach { habit ->
                val accent = Color(habit.colorHex)
                val status = statusMap[habit.id to date.toString()]?.status
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(modifier = Modifier.size(10.dp).background(accent, CircleShape))
                    Text(
                        text = habit.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    HabitStatusMiniButton(
                        selected = status == HabitCheckIn.StatusMissed,
                        icon = Icons.Outlined.Close,
                        color = VitaOnSurfaceMuted,
                        contentDescription = "未完成",
                        onClick = { onMark(habit, date, HabitCheckIn.StatusMissed) },
                    )
                    HabitStatusMiniButton(
                        selected = status == HabitCheckIn.StatusDone,
                        icon = Icons.Outlined.Check,
                        color = accent,
                        contentDescription = "完成",
                        onClick = { onMark(habit, date, HabitCheckIn.StatusDone) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HabitStatusMiniButton(
    selected: Boolean,
    icon: ImageVector,
    color: Color,
    contentDescription: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) color.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f)),
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun HabitStatsSection(
    habits: List<HabitDefinition>,
    dates: List<LocalDate>,
    statusMap: Map<Pair<String, String>, HabitCheckIn>,
) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.Transparent), shape = MaterialTheme.shapes.medium) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "本周期统计",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            habits.forEach { habit ->
                val accent = Color(habit.colorHex)
                val doneDays = dates.count { date -> statusMap[habit.id to date.toString()]?.status == HabitCheckIn.StatusDone }
                val missedDays = dates.count { date -> statusMap[habit.id to date.toString()]?.status == HabitCheckIn.StatusMissed }
                val progress = if (dates.isEmpty()) 0f else doneDays.toFloat() / dates.size.toFloat()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.padding(top = 7.dp).size(8.dp).background(accent, CircleShape))
                        Text(
                            habit.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "$doneDays 天",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        color = accent,
                        trackColor = accent.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth().height(5.dp),
                    )
                    Text(
                        "完成 $doneDays 天 · 未完成 $missedDays 天 · 未记录 ${dates.size - doneDays - missedDays} 天",
                        style = MaterialTheme.typography.bodySmall,
                        color = VitaOnSurfaceMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun HabitCreateDialog(
    name: String,
    onNameChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增习惯") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                label = { Text("习惯名称") },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = name.isNotBlank()) {
                Text("添加")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@Composable
private fun HabitManageDialog(
    habits: List<HabitDefinition>,
    onDismiss: () -> Unit,
    onRequestDelete: (HabitDefinition) -> Unit,
    onRequestRename: (HabitDefinition) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("管理习惯") },
        text = {
            // B-M8: 添加 verticalScroll，习惯数量多时不溢出弹窗。
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (habits.isEmpty()) {
                    Text(
                        "还没有习惯。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    habits.forEach { habit ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(modifier = Modifier.size(9.dp).background(Color(habit.colorHex), CircleShape))
                            Text(
                                habit.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onRequestRename(habit) }) {
                                Text("改名")
                            }
                            TextButton(onClick = { onRequestDelete(habit) }) {
                                Text("删除")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("完成")
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

/** B-L4: 按 weekStartDay 偏好对齐日历网格起止日（周一或周日为第一列）。 */
private fun buildHabitCalendarDates(
    activeDates: List<LocalDate>,
    weekStart: DayOfWeek = DayOfWeek.MONDAY,
): List<LocalDate> {
    if (activeDates.isEmpty()) return emptyList()
    val start = activeDates.minOrNull() ?: return emptyList()
    val end = activeDates.maxOrNull() ?: start
    val startOffset = (start.dayOfWeek.value - weekStart.value + 7) % 7
    val endOffset = (end.dayOfWeek.value - weekStart.value + 7) % 7
    val gridStart = start.minusDays(startOffset.toLong())
    val gridEnd = end.plusDays((6 - endOffset).toLong())
    val days = ChronoUnit.DAYS.between(gridStart, gridEnd).toInt()
    return (0..days).map { gridStart.plusDays(it.toLong()) }
}

private fun monthTitleForWeek(week: List<LocalDate>, isFirstWeek: Boolean): String? {
    if (week.isEmpty()) return null
    val titleDate = if (isFirstWeek) week.first() else week.firstOrNull { it.dayOfMonth == 1 }
    return titleDate?.format(DateTimeFormatter.ofPattern("yyyy年M月"))
}
