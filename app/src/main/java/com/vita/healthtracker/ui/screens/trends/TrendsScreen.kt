package com.vita.healthtracker.ui.screens.trends

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.vita.healthtracker.R
import com.vita.healthtracker.data.ai.AiInsight
import com.vita.healthtracker.data.ai.AiInsightItem
import com.vita.healthtracker.data.ai.AiInsightManager
import com.vita.healthtracker.data.prefs.SettingsPreferences
import com.vita.healthtracker.ui.components.AiConsentDialog
import com.vita.healthtracker.ui.theme.VitaColors
import com.vita.healthtracker.ui.theme.VitaGradients
import com.vita.healthtracker.ui.vitaViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 趋势页：专注于跨周期 AI 健康解读；未配置 AI 时引导前往设置完成配置。 */
@Composable
fun TrendsScreen(navController: NavController) {
    val vm = vitaViewModel<TrendsViewModel>()
    val aiStatus by vm.aiStatus.collectAsStateWithLifecycle()
    val aiInsight by vm.aiInsight.collectAsStateWithLifecycle()
    val aiRange by vm.aiRange.collectAsStateWithLifecycle()
    val isAiConfigured by vm.isAiConfigured.collectAsStateWithLifecycle()
    val aiConsentAccepted by vm.aiConsentAccepted.collectAsStateWithLifecycle()
    var showConsentDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!isAiConfigured) {
            AiSetupGuideCard(
                onConfigureAi = {
                    navController.navigate("settings?section=ai") {
                        launchSingleTop = true
                    }
                },
            )
        } else {
            AiInsightCard(
                insight = aiInsight,
                status = aiStatus,
                range = aiRange,
                onRangeChange = vm::setAiRange,
                onAnalyze = {
                    if (aiConsentAccepted) {
                        vm.requestAiAnalysis()
                    } else {
                        showConsentDialog = true
                    }
                },
                onCancel = vm::cancelAiAnalysis,
            )
        }
    }

    if (showConsentDialog) {
        AiConsentDialog(
            onConfirm = {
                showConsentDialog = false
                vm.acceptAiConsentAndAnalyze()
            },
            onDismiss = { showConsentDialog = false },
        )
    }
}

@Composable
private fun AiSetupGuideCard(onConfigureAi: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(brush = VitaGradients.cardSurface, shape = MaterialTheme.shapes.large)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.trends_setup_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                text = stringResource(R.string.trends_setup_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SetupStepItem(
                title = stringResource(R.string.trends_setup_step_1_title),
                body = stringResource(R.string.trends_setup_step_1_body),
            )
            SetupStepItem(
                title = stringResource(R.string.trends_setup_step_2_title),
                body = stringResource(R.string.trends_setup_step_2_body),
            )

            Button(
                onClick = onConfigureAi,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.trends_setup_cta),
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Text(
                text = stringResource(R.string.trends_setup_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SetupStepItem(
    title: String,
    body: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(12.dp),
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val AI_RANGE_OPTIONS = listOf(
    SettingsPreferences.AI_RANGE_QUARTER to R.string.trends_range_quarter,
    SettingsPreferences.AI_RANGE_YEAR to R.string.trends_range_year,
    SettingsPreferences.AI_RANGE_ALL to R.string.trends_range_all,
)

@Composable
private fun aiRangeLabel(key: String?): String? {
    val resId = AI_RANGE_OPTIONS.firstOrNull { it.first == key }?.second ?: return null
    return stringResource(resId)
}

/**
 * AI 洞察卡：把所选时间段的聚合记录交由用户在设置中配置的直连 HTTPS 大模型做跨维度分析。
 * 区间自选 (近三月/近一年/全部)，每个区间各自缓存上次结果。
 */
@Composable
private fun AiInsightCard(
    insight: AiInsight?,
    status: AiInsightManager.Status,
    range: String,
    onRangeChange: (String) -> Unit,
    onAnalyze: () -> Unit,
    onCancel: () -> Unit,
) {
    TrendCard(title = stringResource(R.string.trends_card_title), accentColor = VitaColors.active) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val running = status is AiInsightManager.Status.Running

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AI_RANGE_OPTIONS.forEach { (key, labelRes) ->
                    FilterChip(
                        selected = range == key,
                        onClick = { onRangeChange(key) },
                        enabled = !running,
                        modifier = Modifier.weight(1f),
                        label = {
                            Text(
                                text = stringResource(labelRes),
                                maxLines = 1,
                                softWrap = false,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VitaColors.active.copy(alpha = 0.22f),
                            selectedLabelColor = VitaColors.active,
                        ),
                    )
                }
            }

            if (running) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = VitaColors.active.copy(alpha = 0.25f),
                            disabledContentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = VitaColors.active,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.trends_analyzing),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(onClick = onCancel) {
                        Text(stringResource(R.string.trends_cancel_analyze))
                    }
                }
            } else {
                Button(
                    onClick = onAnalyze,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VitaColors.active.copy(alpha = 0.92f),
                        contentColor = VitaColors.buttonOnActive,
                    ),
                ) {
                    Text(
                        text = if (insight == null) {
                            stringResource(R.string.trends_start_analyze)
                        } else {
                            stringResource(R.string.trends_reanalyze)
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            (status as? AiInsightManager.Status.Failed)?.let { failed ->
                Text(
                    text = failed.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (insight == null) {
                Text(
                    text = stringResource(R.string.trends_empty_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val fmt = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm") }
                val time = remember(insight.analyzedAtEpochMs) {
                    Instant.ofEpochMilli(insight.analyzedAtEpochMs)
                        .atZone(ZoneId.systemDefault()).toLocalDateTime().format(fmt)
                }
                val rangeText = aiRangeLabel(insight.rangeKey)?.let { " · $it" }.orEmpty()
                Text(
                    text = stringResource(R.string.trends_analyzed_meta, time, rangeText, insight.daysCovered),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = insight.overall,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                InsightSection(
                    title = stringResource(R.string.trends_section_recent_patterns),
                    items = insight.recentPatterns,
                    accentColor = VitaColors.active,
                )
                if (insight.longTermFindings.isEmpty() && insight.recentPatterns.isEmpty()) {
                    InsightSection(
                        title = stringResource(R.string.trends_section_findings),
                        items = insight.findings,
                        accentColor = VitaColors.active,
                    )
                }
                if (insight.actions.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.trends_section_actions),
                        style = MaterialTheme.typography.labelLarge,
                        color = VitaColors.active,
                    )
                    insight.actions.forEach { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "· ${item.title}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = item.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (insight.rangeKey == null || insight.rangeKey == SettingsPreferences.AI_RANGE_ALL) {
                    InsightSection(
                        title = stringResource(R.string.trends_section_long_term),
                        items = insight.longTermFindings,
                        accentColor = VitaColors.primary,
                    )
                }
                insight.watch.forEach { line ->
                    Text(
                        text = stringResource(R.string.trends_watch_prefix, line),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = stringResource(R.string.trends_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InsightSection(
    title: String,
    items: List<AiInsightItem>,
    accentColor: Color,
) {
    if (items.isEmpty()) return
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = accentColor,
    )
    items.forEach { item ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(accentColor.copy(alpha = 0.07f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = item.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TrendCard(
    title: String,
    accentColor: Color,
    content: @Composable () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .background(brush = VitaGradients.cardSurface, shape = MaterialTheme.shapes.medium)
                .padding(16.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = accentColor,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            content()
        }
    }
}
