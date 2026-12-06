package com.vita.healthtracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vita.healthtracker.R
import com.vita.healthtracker.data.ai.AiInsightItem
import com.vita.healthtracker.ui.theme.VitaColors

/**
 * AI 运行中前台提示横幅：在组合期间保持屏幕常亮（[LocalView.keepScreenOn]），
 * 左侧左对齐提示保持前台，右侧纵向堆叠加载指示器与取消按钮，避免中间排版局促。
 */
@Composable
fun AiRunningNoticeBanner(
    onCancel: () -> Unit,
    cancelLabel: String,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    DisposableEffect(view) {
        val prev = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = prev }
    }

    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(color = VitaColors.active.copy(alpha = 0.11f), shape = shape)
            .border(width = 1.dp, color = VitaColors.active.copy(alpha = 0.26f), shape = shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.ai_analyzing_foreground_title),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineBreak = LineBreak.Heading,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.ai_analyzing_foreground_subtitle),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.2.dp,
                color = VitaColors.active,
            )
            Surface(
                onClick = onCancel,
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.38f)),
            ) {
                Text(
                    text = cancelLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/**
 * AI 洞察分节标题：左侧强调竖条 + 15.sp 粗体标题。
 */
@Composable
fun AiSectionHeader(
    title: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 3.5.dp, height = 16.dp)
                .background(color = accentColor, shape = RoundedCornerShape(999.dp)),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                lineBreak = LineBreak.Heading,
            ),
            color = accentColor,
        )
    }
}

/**
 * AI 观察 / 规律卡片：醒目的 16.sp 粗体小标题 + 淡分割线 + 两端对齐舒展正文。
 */
@Composable
fun AiObservationCard(
    item: AiInsightItem,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    AiInsightCardContainer(
        accentColor = accentColor,
        bgAlpha = 0.07f,
        borderAlpha = 0.20f,
        modifier = modifier,
    ) {
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Bold,
                lineBreak = LineBreak.Heading,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
        HorizontalDivider(color = accentColor.copy(alpha = 0.16f))
        AiInsightBodyText(text = item.body)
    }
}

/**
 * AI 行动建议卡片（方案 A）：左侧序号胶囊（01/02/03）替代圆点列表 + 16.sp 粗体建议标题 + 两端对齐正文。
 */
@Composable
fun AiActionSuggestionCard(
    index: Int,
    item: AiInsightItem,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    AiInsightCardContainer(
        accentColor = accentColor,
        bgAlpha = 0.08f,
        borderAlpha = 0.22f,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(
                        color = accentColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(7.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "%02d".format(index + 1),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = accentColor,
                )
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    lineBreak = LineBreak.Heading,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        AiInsightBodyText(text = item.body)
    }
}

@Composable
private fun AiInsightCardContainer(
    accentColor: Color,
    bgAlpha: Float,
    borderAlpha: Float,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(color = accentColor.copy(alpha = bgAlpha), shape = shape)
            .border(width = 1.dp, color = accentColor.copy(alpha = borderAlpha), shape = shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun AiInsightBodyText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(
            fontSize = 13.5.sp,
            lineHeight = 21.sp,
            lineBreak = LineBreak.Paragraph,
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Justify,
    )
}
