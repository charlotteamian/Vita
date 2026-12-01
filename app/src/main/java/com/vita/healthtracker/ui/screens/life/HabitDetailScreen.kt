package com.vita.healthtracker.ui.screens.life

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vita.healthtracker.R
import com.vita.healthtracker.data.local.entity.HabitCheckIn
import com.vita.healthtracker.data.local.entity.HabitDefinition
import com.vita.healthtracker.domain.HabitStreakCalculator
import com.vita.healthtracker.ui.theme.VitaGradients
import com.vita.healthtracker.ui.vitaViewModel
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitDetailScreen(onBack: () -> Unit) {
    val vm = vitaViewModel<LifeViewModel>()
    val state by vm.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.refreshToday()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showHabitDialog by rememberSaveable { mutableStateOf(false) }
    var showManageDialog by rememberSaveable { mutableStateOf(false) }
    var newHabitName by rememberSaveable { mutableStateOf("") }
    var pendingArchiveHabit by remember { mutableStateOf<HabitDefinition?>(null) }
    var pendingRenameHabit by remember { mutableStateOf<HabitDefinition?>(null) }
    var renamedHabitName by rememberSaveable { mutableStateOf("") }

    val today = state.today
    val recentSevenDays = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
    val statusMap = remember(state.habitCheckIns) {
        state.habitCheckIns.associateBy { it.habitId to it.date }
    }
    val totalDoneByHabit = remember(state.habitCheckIns) {
        state.habitCheckIns
            .asSequence()
            .filter { it.status == HabitCheckIn.StatusDone }
            .groupingBy { it.habitId }
            .eachCount()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.habit_detail_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.habit_detail_back),
                        )
                    }
                },
                actions = {
                    TextButton(onClick = { showManageDialog = true }) {
                        Text(stringResource(R.string.habit_detail_manage))
                    }
                    IconButton(onClick = { showHabitDialog = true }) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.habit_detail_add),
                        )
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
                HabitProgressHeader(
                    currentStreak = state.habitCurrentStreakDays,
                    longestStreak = state.habitLongestStreakDays,
                )
            }

            item {
                CalendarBackfillTipBanner()
            }

            if (state.habits.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.habit_detail_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                item {
                    Text(
                        text = stringResource(R.string.habit_detail_summary_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                items(items = state.habits, key = { it.id }) { habit ->
                    val currentStreak = remember(state.habitCheckIns, today, habit.id) {
                        HabitStreakCalculator.currentStreak(state.habitCheckIns, today, habit.id)
                    }
                    val longestStreak = remember(state.habitCheckIns, habit.id) {
                        HabitStreakCalculator.longestStreak(state.habitCheckIns, habit.id)
                    }
                    val totalDone = totalDoneByHabit[habit.id] ?: 0
                    HabitSummaryCard(
                        habit = habit,
                        currentStreak = currentStreak,
                        longestStreak = longestStreak,
                        totalDone = totalDone,
                        recentSevenDays = recentSevenDays,
                        statusMap = statusMap,
                        onRename = {
                            pendingRenameHabit = habit
                            renamedHabitName = habit.name
                        },
                        onArchive = { pendingArchiveHabit = habit },
                    )
                }
            }

            if (state.archivedHabits.isNotEmpty()) {
                item {
                    ArchivedHabitsCard(
                        archivedHabits = state.archivedHabits,
                        totalDoneByHabit = totalDoneByHabit,
                        onRestore = { habit -> vm.restoreHabit(habit.id) },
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
            activeHabits = state.habits,
            archivedHabits = state.archivedHabits,
            onDismiss = { showManageDialog = false },
            onRequestArchive = { habit ->
                showManageDialog = false
                pendingArchiveHabit = habit
            },
            onRequestRename = { habit ->
                showManageDialog = false
                pendingRenameHabit = habit
                renamedHabitName = habit.name
            },
            onRequestRestore = { habit ->
                vm.restoreHabit(habit.id)
            },
        )
    }

    pendingRenameHabit?.let { habit ->
        AlertDialog(
            onDismissRequest = {
                pendingRenameHabit = null
                renamedHabitName = ""
            },
            title = { Text(stringResource(R.string.habit_detail_dialog_rename_title)) },
            text = {
                OutlinedTextField(
                    value = renamedHabitName,
                    onValueChange = { renamedHabitName = it },
                    label = { Text(stringResource(R.string.habit_detail_dialog_name_label)) },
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
                ) { Text(stringResource(R.string.habit_detail_dialog_save)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingRenameHabit = null
                    renamedHabitName = ""
                }) { Text(stringResource(R.string.habit_detail_dialog_cancel)) }
            },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }

    pendingArchiveHabit?.let { habit ->
        AlertDialog(
            onDismissRequest = { pendingArchiveHabit = null },
            title = { Text(stringResource(R.string.habit_detail_dialog_archive_title)) },
            text = {
                Text(stringResource(R.string.habit_detail_dialog_archive_body, habit.name))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.archiveHabit(habit.id)
                        pendingArchiveHabit = null
                    },
                ) {
                    Text(stringResource(R.string.habit_detail_action_archive))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingArchiveHabit = null }) {
                    Text(stringResource(R.string.habit_detail_dialog_cancel))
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
            Text(
                text = stringResource(R.string.habit_detail_streak_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "$currentStreak",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.habit_detail_current_streak_suffix),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 9.dp),
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.habit_detail_longest_streak, longestStreak),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CalendarBackfillTipBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = stringResource(R.string.habit_detail_backfill_tip),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitSummaryCard(
    habit: HabitDefinition,
    currentStreak: Int,
    longestStreak: Int,
    totalDone: Int,
    recentSevenDays: List<LocalDate>,
    statusMap: Map<Pair<String, String>, HabitCheckIn>,
    onRename: () -> Unit,
    onArchive: () -> Unit,
) {
    val accent = Color(habit.colorHex)
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.size(10.dp).background(accent, CircleShape))
                Text(
                    text = habit.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onRename,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = stringResource(R.string.habit_detail_action_rename),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                TextButton(
                    onClick = onArchive,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = stringResource(R.string.habit_detail_action_archive),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HabitStatPill(
                    text = stringResource(R.string.habit_detail_stat_current_streak, currentStreak),
                    accent = accent,
                )
                HabitStatPill(
                    text = stringResource(R.string.habit_detail_stat_longest_streak, longestStreak),
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HabitStatPill(
                    text = stringResource(R.string.habit_detail_stat_total_done, totalDone),
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.habit_detail_recent_7_days),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    recentSevenDays.forEach { date ->
                        val done = statusMap[habit.id to date.toString()]?.status == HabitCheckIn.StatusDone
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .then(
                                    if (done) {
                                        Modifier.background(accent, CircleShape)
                                    } else {
                                        Modifier.border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                            shape = CircleShape,
                                        )
                                    },
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitStatPill(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ArchivedHabitsCard(
    archivedHabits: List<HabitDefinition>,
    totalDoneByHabit: Map<String, Int>,
    onRestore: (HabitDefinition) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.habit_detail_archived_section),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
            archivedHabits.forEachIndexed { index, habit ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .background(Color(habit.colorHex).copy(alpha = 0.55f), CircleShape),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = habit.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(
                                R.string.habit_detail_stat_total_done,
                                totalDoneByHabit[habit.id] ?: 0,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { onRestore(habit) }) {
                        Text(stringResource(R.string.habit_detail_action_restore))
                    }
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
        title = { Text(stringResource(R.string.habit_detail_dialog_create_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.habit_detail_dialog_name_label)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.habit_detail_dialog_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.habit_detail_dialog_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@Composable
private fun HabitManageDialog(
    activeHabits: List<HabitDefinition>,
    archivedHabits: List<HabitDefinition>,
    onDismiss: () -> Unit,
    onRequestArchive: (HabitDefinition) -> Unit,
    onRequestRename: (HabitDefinition) -> Unit,
    onRequestRestore: (HabitDefinition) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.habit_detail_dialog_manage_title)) },
        text = {
            // B-M8: 添加 verticalScroll，习惯数量多时不溢出弹窗。
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (activeHabits.isEmpty() && archivedHabits.isEmpty()) {
                    Text(
                        text = stringResource(R.string.habit_detail_dialog_manage_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    activeHabits.forEach { habit ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.size(9.dp).background(Color(habit.colorHex), CircleShape))
                            Text(
                                text = habit.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onRequestRename(habit) }) {
                                Text(stringResource(R.string.habit_detail_action_rename))
                            }
                            TextButton(onClick = { onRequestArchive(habit) }) {
                                Text(stringResource(R.string.habit_detail_action_archive))
                            }
                        }
                    }
                    if (archivedHabits.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.habit_detail_archived_section),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        archivedHabits.forEach { habit ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.14f))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .background(Color(habit.colorHex).copy(alpha = 0.5f), CircleShape),
                                )
                                Text(
                                    text = habit.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { onRequestRestore(habit) }) {
                                    Text(stringResource(R.string.habit_detail_action_restore))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.habit_detail_dialog_done))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}
