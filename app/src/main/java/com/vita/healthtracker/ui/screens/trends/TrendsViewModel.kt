package com.vita.healthtracker.ui.screens.trends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vita.healthtracker.data.ai.AiInsight
import com.vita.healthtracker.data.ai.AiInsightManager
import com.vita.healthtracker.data.prefs.SettingsPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 趋势页专注于跨周期 AI 健康洞察；未配置 AI 时引导用户前往设置完成配置。 */
class TrendsViewModel(
    private val aiManager: AiInsightManager,
    private val prefs: SettingsPreferences,
) : ViewModel() {

    /** AI 洞察状态保存在应用级 manager 中，切换页面不会中断正在进行的分析。 */
    val aiStatus: StateFlow<AiInsightManager.Status> = aiManager.status

    /** 当前是否已配置可用的直连 HTTPS AI 服务商与 API Key。 */
    val isAiConfigured: StateFlow<Boolean> = aiManager.isConfiguredFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** 用户是否已同意首次 AI 数据传输隐私说明。 */
    val aiConsentAccepted: StateFlow<Boolean> = prefs.aiConsentAccepted
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** 分析区间偏好 (近三月/近一年/全部)，持久化保存。 */
    val aiRange: StateFlow<String> = prefs.aiAnalysisRange
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsPreferences.AI_RANGE_YEAR)

    /** 展示的洞察跟随所选区间：每个区间各有一份本地缓存，切换即回看上次结果。 */
    @OptIn(ExperimentalCoroutinesApi::class)
    val aiInsight: StateFlow<AiInsight?> = prefs.aiAnalysisRange
        .flatMapLatest { range -> aiManager.lastInsightFor(range) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setAiRange(range: String) {
        viewModelScope.launch { prefs.setAiAnalysisRange(range) }
    }

    fun acceptAiConsent() {
        viewModelScope.launch { prefs.setAiConsentAccepted(true) }
    }

    fun acceptAiConsentAndAnalyze() {
        viewModelScope.launch {
            prefs.setAiConsentAccepted(true)
            aiManager.requestAnalysis()
        }
    }

    fun requestAiAnalysis() = aiManager.requestAnalysis()
    fun cancelAiAnalysis() = aiManager.cancelAnalysis()
    fun clearAiError() = aiManager.clearError()
}
