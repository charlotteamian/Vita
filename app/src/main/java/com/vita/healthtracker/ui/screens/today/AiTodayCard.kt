package com.vita.healthtracker.ui.screens.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vita.healthtracker.R
import com.vita.healthtracker.data.ai.AiInsight
import com.vita.healthtracker.data.ai.AiInsightItem
import com.vita.healthtracker.data.ai.AiInsightManager
import com.vita.healthtracker.ui.theme.VitaColors
import com.vita.healthtracker.ui.theme.VitaGradients
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 洞察的分析日期 (按本机时区); 用来判断结果是不是今天的。 */
fun aiInsightDate(insight: AiInsight): LocalDate =
    Instant.ofEpochMilli(insight.analyzedAtEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()

/**
 * AI 今日解读卡：结合昨晚睡眠判断今天的状态 + 近 3-7 天短期趋势 (长期规律归趋势页)。
 * 未配置 AI 时展示引导入口；运行中始终展示进度与取消按钮（包括重新分析已有解读时）。
 */
@Composable
fun AiTodayCard(
    insight: AiInsight?,
    status: AiInsightManager.Status,
    isAiConfigured: Boolean,
    onAnalyze: () -> Unit,
    onCancel: () -> Unit,
    onConfigureAi: () -> Unit,
) {
    val running = status is AiInsightManager.Status.Running
    val fresh = insight != null && aiInsightDate(insight) == LocalDate.now()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.large)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.today_ai_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = VitaColors.active,
                    modifier = Modifier.weight(1f),
                )
                if (isAiConfigured && fresh && !running) {
                    TextButton(onClick = onAnalyze) {
                        Text(
                            text = stringResource(R.string.today_ai_reanalyze),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!isAiConfigured && !running) {
                Text(
                    text = stringResource(R.string.today_ai_setup_prompt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onConfigureAi,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.today_ai_configure_cta),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                return@Column
            }

            if (running) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = VitaColors.active.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = VitaColors.active,
                    )
                    Text(
                        text = stringResource(R.string.today_ai_analyzing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onCancel) {
                        Text(
                            text = stringResource(R.string.today_ai_cancel),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            (status as? AiInsightManager.Status.Failed)?.let { failed ->
                Text(
                    text = failed.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (fresh) {
                val hhmm = remember { DateTimeFormatter.ofPattern("HH:mm") }
                val time = remember(insight.analyzedAtEpochMs) {
                    Instant.ofEpochMilli(insight.analyzedAtEpochMs)
                        .atZone(ZoneId.systemDefault()).toLocalTime().format(hhmm)
                }
                Text(
                    text = stringResource(R.string.today_ai_meta, time, insight.daysCovered),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = insight.overall,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                AiTodaySection(
                    title = stringResource(R.string.today_ai_section_recent),
                    items = insight.recentPatterns,
                )
                AiTodaySection(
                    title = stringResource(R.string.today_ai_section_actions),
                    items = insight.actions,
                )
                insight.watch.forEach { line ->
                    Text(
                        text = stringResource(R.string.today_ai_watch_prefix, line),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (!running) {
                Text(
                    text = if (insight != null) {
                        val fmt = remember { DateTimeFormatter.ofPattern("M月d日") }
                        stringResource(R.string.today_ai_stale_hint, aiInsightDate(insight).format(fmt))
                    } else {
                        stringResource(R.string.today_ai_empty_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onAnalyze,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VitaColors.active.copy(alpha = 0.92f),
                        contentColor = VitaColors.buttonOnActive,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.today_ai_analyze_cta),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun AiTodaySection(title: String, items: List<AiInsightItem>) {
    if (items.isEmpty()) return
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = VitaColors.active,
    )
    items.forEach { item ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaColors.active.copy(alpha = 0.07f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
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
