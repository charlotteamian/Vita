package com.vita.healthtracker.ui.screens.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import com.vita.healthtracker.R
import com.vita.healthtracker.data.local.entity.BodyBatterySample
import com.vita.healthtracker.ui.theme.VitaGradients
import com.vita.healthtracker.ui.theme.VitaPrimary
import com.vita.healthtracker.ui.theme.VitaTertiary
import com.vita.healthtracker.ui.vitaViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyBatteryDetailScreen(onBack: () -> Unit) {
    val vm = vitaViewModel<BodyBatteryDetailViewModel>()
    val state by vm.state.collectAsStateWithLifecycle()

    // B-L1: 接收从今日页传入的可选日期参数 (body_battery?date=yyyy-MM-dd)
    val navBackStackEntry = LocalViewModelStoreOwner.current as? NavBackStackEntry
    val initialDateArg = navBackStackEntry?.arguments?.getString("date")
    LaunchedEffect(initialDateArg) {
        initialDateArg?.let { raw ->
            runCatching { LocalDate.parse(raw) }.getOrNull()?.let { vm.setDate(it) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.body_battery_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = vm::previousDay) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "前一天")
                }
                Text(
                    text = state.date.format(DateTimeFormatter.ofPattern("yyyy年M月d日")),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (state.date != LocalDate.now()) {
                    AssistChip(
                        onClick = vm::jumpToToday,
                        label = { Text("今日") },
                        leadingIcon = { Icon(Icons.Outlined.Today, contentDescription = null) },
                        colors = AssistChipDefaults.assistChipColors(
                            labelColor = VitaPrimary,
                            leadingIconContentColor = VitaPrimary,
                        ),
                    )
                }
                IconButton(
                    onClick = vm::nextDay,
                    enabled = state.date.isBefore(LocalDate.now()),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "后一天")
                }
            }

            if (state.samples.isEmpty()) {
                BodyBatteryCard {
                    Text(
                        text = stringResource(R.string.body_battery_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val latest = state.samples.last().level
                val high = state.samples.maxOf { it.level }
                val low = state.samples.minOf { it.level }
                BodyBatteryCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        BodyBatteryNumber(stringResource(R.string.body_battery_current), latest)
                        BodyBatteryNumber(stringResource(R.string.body_battery_high), high)
                        BodyBatteryNumber(stringResource(R.string.body_battery_low), low)
                    }
                }

                BodyBatteryCard {
                    Text(
                        text = stringResource(R.string.body_battery_chart_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = VitaTertiary,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    if (state.samples.size >= 2) {
                        BodyBatteryCurveChart(
                            samples = state.samples,
                            accent = VitaTertiary,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.body_battery_single_point, latest),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 纯 Compose Canvas 绘制的全天身体电量平滑曲线 (0–100 纵轴 / 0–24h 横轴)。
 * 彻底规避 Vico 2.0.0-beta.3 在跨日切换样本数量变化时的空标签崩溃 (B-C4)。
 */
@Composable
private fun BodyBatteryCurveChart(
    samples: List<BodyBatterySample>,
    accent: Color,
) {
    val zone = remember { ZoneId.systemDefault() }
    val points = remember(samples) {
        samples
            .sortedBy { it.timeEpochMs }
            .map { sample ->
                val localTime = Instant.ofEpochMilli(sample.timeEpochMs).atZone(zone).toLocalTime()
                val hour = (localTime.hour + localTime.minute / 60.0 + localTime.second / 3600.0)
                    .coerceIn(0.0, 24.0)
                hour to sample.level.coerceIn(0, 100).toDouble()
            }
    }
    if (points.size < 2) return
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.14f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.height(200.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text("100", style = MaterialTheme.typography.labelSmall, color = labelColor)
                Text("50", style = MaterialTheme.typography.labelSmall, color = labelColor)
                Text("0", style = MaterialTheme.typography.labelSmall, color = labelColor)
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(200.dp),
            ) {
                val horizontalPadding = 4.dp.toPx()
                val topPadding = 8.dp.toPx()
                val bottomPadding = 8.dp.toPx()
                val chartWidth = (size.width - horizontalPadding * 2).coerceAtLeast(1f)
                val chartHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)
                val baseY = topPadding + chartHeight

                for (i in 0..4) {
                    val y = topPadding + chartHeight * i / 4f
                    drawLine(
                        color = gridColor,
                        start = Offset(horizontalPadding, y),
                        end = Offset(horizontalPadding + chartWidth, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                fun xFor(hour: Double) =
                    horizontalPadding + (hour / 24.0).coerceIn(0.0, 1.0).toFloat() * chartWidth
                fun yFor(level: Double) =
                    baseY - ((level / 100.0).coerceIn(0.0, 1.0).toFloat() * chartHeight)

                // 相邻采样间隔超过 2 小时分段，避免未佩戴时段被强行连成直线。
                val segments = mutableListOf<MutableList<Offset>>()
                var current = mutableListOf<Offset>()
                points.forEachIndexed { index, (hour, level) ->
                    val prevHour = points.getOrNull(index - 1)?.first
                    if (prevHour != null && hour - prevHour > 2.0 && current.isNotEmpty()) {
                        segments.add(current)
                        current = mutableListOf()
                    }
                    current.add(Offset(xFor(hour), yFor(level)))
                }
                if (current.isNotEmpty()) segments.add(current)

                segments.forEach { seg ->
                    if (seg.size == 1) {
                        drawCircle(color = accent, radius = 3.dp.toPx(), center = seg.first())
                        return@forEach
                    }
                    val linePath = buildSmoothCurvePath(seg)
                    val areaPath = Path().apply {
                        addPath(linePath)
                        lineTo(seg.last().x, baseY)
                        lineTo(seg.first().x, baseY)
                        close()
                    }
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.02f)),
                            startY = topPadding,
                            endY = baseY,
                        ),
                    )
                    drawPath(
                        path = linePath,
                        color = accent.copy(alpha = 0.16f),
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawPath(
                        path = linePath,
                        color = accent,
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 28.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor,
                )
            }
        }
    }
}

private fun buildSmoothCurvePath(pts: List<Offset>): Path {
    val path = Path()
    if (pts.isEmpty()) return path
    path.moveTo(pts.first().x, pts.first().y)
    if (pts.size < 3) {
        for (i in 1 until pts.size) path.lineTo(pts[i].x, pts[i].y)
        return path
    }
    for (i in 0 until pts.size - 1) {
        val p0 = pts[if (i - 1 < 0) i else i - 1]
        val p1 = pts[i]
        val p2 = pts[i + 1]
        val p3 = pts[if (i + 2 >= pts.size) i + 1 else i + 2]
        val c1x = p1.x + (p2.x - p0.x) / 6f
        val c1y = p1.y + (p2.y - p0.y) / 6f
        val c2x = p2.x - (p3.x - p1.x) / 6f
        val c2y = p2.y - (p3.y - p1.y) / 6f
        path.cubicTo(c1x, c1y, c2x, c2y, p2.x, p2.y)
    }
    return path
}

@Composable
private fun BodyBatteryCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(18.dp),
            content = content,
        )
    }
}

@Composable
private fun BodyBatteryNumber(label: String, value: Int) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = VitaTertiary,
        )
    }
}
