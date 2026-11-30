package com.vita.healthtracker.ui.screens.life

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vita.healthtracker.data.local.entity.SleepSession
import com.vita.healthtracker.data.repository.HealthRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class SleepDetailUiState(
    val sleeps: List<SleepSession> = emptyList(),
)

class SleepDetailViewModel(
    healthRepo: HealthRepository,
) : ViewModel() {

    // B-H10: 使用开放上界 (Long.MAX_VALUE) 替代冻结的 Instant.now()，新同步的睡眠会立即出现而无需重启应用。
    val state: StateFlow<SleepDetailUiState> = healthRepo.sleepRange(
        from = LocalDate.of(2010, 1, 1).atStartOfDay(ZoneId.systemDefault()).toInstant(),
        to = Instant.ofEpochMilli(Long.MAX_VALUE),
    ).map { sleeps ->
        SleepDetailUiState(sleeps.sortedByDescending { it.startEpochMs })
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SleepDetailUiState(),
    )
}
