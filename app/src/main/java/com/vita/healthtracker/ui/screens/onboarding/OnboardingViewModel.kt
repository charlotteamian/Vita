package com.vita.healthtracker.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vita.healthtracker.data.prefs.SettingsPreferences
import com.vita.healthtracker.domain.OnboardingCatalog
import com.vita.healthtracker.domain.OnboardingGateState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val prefs: SettingsPreferences,
) : ViewModel() {

    val gateState: StateFlow<OnboardingGateState> = prefs.hasCompletedOnboarding
        .map { completed -> OnboardingCatalog.resolveGateState(completed) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = OnboardingGateState.Loading,
        )

    fun completeOnboarding() {
        viewModelScope.launch {
            prefs.setOnboardingCompleted(true)
        }
    }
}
