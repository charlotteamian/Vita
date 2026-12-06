package com.vita.healthtracker.ui.screens.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vita.healthtracker.R
import com.vita.healthtracker.data.ai.AiInsight
import com.vita.healthtracker.data.ai.AiInsightItem
import com.vita.healthtracker.data.ai.AiInsightManager
import com.vita.healthtracker.data.prefs.ThemeMode
import com.vita.healthtracker.ui.components.AiActionSuggestionCard
import com.vita.healthtracker.ui.components.AiObservationCard
import com.vita.healthtracker.ui.components.AiRunningNoticeBanner
import com.vita.healthtracker.ui.components.AiSectionHeader
import com.vita.healthtracker.ui.theme.VitaColors
import com.vita.healthtracker.ui.theme.VitaGradients
import com.vita.healthtracker.ui.theme.VitaTheme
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
                    style = MaterialTheme.typography.bodySmall.copy(
                        lineHeight = 21.sp,
                        lineBreak = LineBreak.Paragraph,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Justify,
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
                AiRunningNoticeBanner(
                    onCancel = onCancel,
                    cancelLabel = stringResource(R.string.today_ai_cancel),
                )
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
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 21.sp,
                        lineBreak = LineBreak.Paragraph,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Justify,
                )
                if (insight.recentPatterns.isNotEmpty()) {
                    AiSectionHeader(
                        title = stringResource(R.string.today_ai_section_recent),
                        accentColor = VitaColors.active,
                    )
                    insight.recentPatterns.forEach { item ->
                        AiObservationCard(
                            item = item,
                            accentColor = VitaColors.active,
                        )
                    }
                }
                if (insight.actions.isNotEmpty()) {
                    AiSectionHeader(
                        title = stringResource(R.string.today_ai_section_actions),
                        accentColor = VitaColors.active,
                    )
                    insight.actions.forEachIndexed { index, item ->
                        AiActionSuggestionCard(
                            index = index,
                            item = item,
                            accentColor = VitaColors.active,
                        )
                    }
                }
                insight.watch.forEach { line ->
                    Text(
                        text = stringResource(R.string.today_ai_watch_prefix, line),
                        style = MaterialTheme.typography.bodySmall.copy(
                            lineHeight = 21.sp,
                            lineBreak = LineBreak.Paragraph,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Justify,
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
                    style = MaterialTheme.typography.bodySmall.copy(
                        lineHeight = 21.sp,
                        lineBreak = LineBreak.Paragraph,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Justify,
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

private val PreviewSampleInsight = AiInsight(
    overall = "昨晚睡眠时长与深睡比例均较近 7 天均值回升，清晨身体电量充沛，今天适合保持常规节奏与中等强度活动。",
    recentPatterns = listOf(
        AiInsightItem(
            title = "睡眠从波动期回到稳定",
            body = "近三晚入睡时间集中在 23:10 前后，连续睡眠时长稳定在 7 小时 15 分以上，夜间静息心率逐步回落。",
        ),
    ),
    actions = listOf(
        AiInsightItem(
            title = "优先完成核心工作",
            body = "上午精力与专注窗口较好，适合安排需要深度思考的任务，午后可穿插 15 分钟户外步行。",
        ),
        AiInsightItem(
            title = "傍晚控制训练负荷",
            body = "保留 30 分钟轻中强度有氧或拉伸即可，避免睡前 2 小时高强度运动影响入睡。",
        ),
    ),
    watch = listOf("连续三天午后电量偏低，留意补充水分与短暂闭目休息。"),
    analyzedAtEpochMs = System.currentTimeMillis(),
    daysCovered = 7,
)

@Preview(showBackground = true, backgroundColor = 0xFF06080F, widthDp = 390)
@Composable
private fun AiTodayCardRunningDarkPreview() {
    VitaTheme(themeMode = ThemeMode.DARK) {
        Box(modifier = Modifier.padding(16.dp)) {
            AiTodayCard(
                insight = null,
                status = AiInsightManager.Status.Running,
                isAiConfigured = true,
                onAnalyze = {},
                onCancel = {},
                onConfigureAi = {},
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F5FA, widthDp = 390)
@Composable
private fun AiTodayCardRunningLightPreview() {
    VitaTheme(themeMode = ThemeMode.LIGHT) {
        Box(modifier = Modifier.padding(16.dp)) {
            AiTodayCard(
                insight = null,
                status = AiInsightManager.Status.Running,
                isAiConfigured = true,
                onAnalyze = {},
                onCancel = {},
                onConfigureAi = {},
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF06080F, widthDp = 390)
@Composable
private fun AiTodayCardFreshDarkPreview() {
    VitaTheme(themeMode = ThemeMode.DARK) {
        Box(modifier = Modifier.padding(16.dp)) {
            AiTodayCard(
                insight = PreviewSampleInsight,
                status = AiInsightManager.Status.Idle,
                isAiConfigured = true,
                onAnalyze = {},
                onCancel = {},
                onConfigureAi = {},
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F5FA, widthDp = 390)
@Composable
private fun AiTodayCardFreshLightPreview() {
    VitaTheme(themeMode = ThemeMode.LIGHT) {
        Box(modifier = Modifier.padding(16.dp)) {
            AiTodayCard(
                insight = PreviewSampleInsight,
                status = AiInsightManager.Status.Idle,
                isAiConfigured = true,
                onAnalyze = {},
                onCancel = {},
                onConfigureAi = {},
            )
        }
    }
}
