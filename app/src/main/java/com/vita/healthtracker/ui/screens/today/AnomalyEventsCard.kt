package com.vita.healthtracker.ui.screens.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vita.healthtracker.domain.AnomalyEvent
import com.vita.healthtracker.domain.AnomalySeverity
import com.vita.healthtracker.ui.components.preventCjkWidow
import com.vita.healthtracker.ui.theme.LocalVitaDarkTheme
import com.vita.healthtracker.ui.theme.VitaColors

/** 只在连续变化比较明显时出现；没有内容时不占位。 */
@Composable
fun AnomalyEventsCard(
    events: List<AnomalyEvent>,
    modifier: Modifier = Modifier,
) {
    if (events.isEmpty()) return
    val isDark = LocalVitaDarkTheme.current
    val strongest = events.first().severity
    val accent = severityColor(strongest)
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            accent.copy(alpha = if (isDark) 0.17f else 0.10f),
                            MaterialTheme.colorScheme.surface,
                        ),
                    ),
                    MaterialTheme.shapes.large,
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "最近几天",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                )
                Text(
                    text = "这些变化来自连续几天的记录，仅供日常参考",
                    style = MaterialTheme.typography.bodySmall.copy(
                        lineBreak = LineBreak.Paragraph,
                        lineHeight = 18.sp,
                    ),
                    textAlign = TextAlign.Justify,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            events.forEach { event -> EventBlock(event) }
        }
    }
}

@Composable
private fun EventBlock(event: AnomalyEvent) {
    val accent = severityColor(event.severity)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(accent.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(accent, CircleShape),
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = event.severity.label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
            )
        }
        Text(
            text = event.title.preventCjkWidow(),
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                lineBreak = LineBreak.Heading,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = event.summary,
            style = MaterialTheme.typography.bodySmall.copy(
                lineBreak = LineBreak.Paragraph,
                lineHeight = 18.sp,
            ),
            textAlign = TextAlign.Justify,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        event.evidence.forEach { line ->
            Row(verticalAlignment = Alignment.Top) {
                Text("·", color = accent, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall.copy(
                        lineBreak = LineBreak.Paragraph,
                        lineHeight = 18.sp,
                    ),
                    textAlign = TextAlign.Justify,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Text(
            text = event.guidance,
            style = MaterialTheme.typography.bodySmall.copy(
                lineBreak = LineBreak.Paragraph,
                lineHeight = 18.sp,
            ),
            textAlign = TextAlign.Justify,
            color = accent.copy(alpha = 0.92f),
        )
    }
}

@Composable
private fun severityColor(severity: AnomalySeverity): Color = when (severity) {
    AnomalySeverity.ALERT -> VitaColors.error
    AnomalySeverity.WATCH -> VitaColors.active
    AnomalySeverity.NOTICE -> VitaColors.primary
}
