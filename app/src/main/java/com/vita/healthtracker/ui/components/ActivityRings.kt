package com.vita.healthtracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vita.healthtracker.domain.HabitBadgeStatus
import com.vita.healthtracker.domain.RingMetric
import com.vita.healthtracker.domain.RingProgress
import com.vita.healthtracker.ui.theme.LocalVitaDarkTheme
import com.vita.healthtracker.ui.theme.VitaActive
import com.vita.healthtracker.ui.theme.VitaPrimary

// ─── Semantic Ring Colors (Dark & Light Theme Aware) ──────────
private val RingStepsLight = Color(0xFF0284C7)          // Strong sky blue
private val RingCaloriesLight = Color(0xFFD97706)       // Warm amber
private val RingExerciseDark = Color(0xFF6EE7B7)        // Mint green (dark)
private val RingExerciseLight = Color(0xFF10B981)       // Mint green (light)
private val RingHabitsDark = Color(0xFFC4B5FD)          // Lavender (dark)
private val RingHabitsLight = Color(0xFF8B5CF6)         // Lavender (light)

/** Theme-aware semantic color for each activity ring / habit badge metric. */
fun ringColorFor(metric: RingMetric, isDark: Boolean): Color = when (metric) {
    RingMetric.STEPS -> if (isDark) VitaPrimary else RingStepsLight
    RingMetric.ACTIVE_CALORIES -> if (isDark) VitaActive else RingCaloriesLight
    RingMetric.EXERCISE_MINUTES -> if (isDark) RingExerciseDark else RingExerciseLight
    RingMetric.HABITS -> if (isDark) RingHabitsDark else RingHabitsLight
}

@Composable
fun ringColorFor(metric: RingMetric): Color =
    ringColorFor(metric, LocalVitaDarkTheme.current)

/**
 * Reusable static Canvas rendering 1 to 3 concentric Apple-Health-style activity rings.
 * Intentionally stateless and animation-free so 42 calendar cells scroll smoothly at 60fps.
 */
@Composable
fun ActivityRings(
    rings: List<RingProgress>,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    alpha: Float = 1f,
) {
    val isDark = LocalVitaDarkTheme.current
    val visibleRings = rings.take(3)
    val isThreeRingLayout = visibleRings.size >= 3
    val strokeWidthDp = if (isThreeRingLayout) 2.4.dp else 3.2.dp
    val ringGapDp = if (isThreeRingLayout) 1.4.dp else 2.0.dp
    val trackAlpha = (if (isDark) 0.14f else 0.16f) * alpha
    val glowAlpha = (if (isDark) 0.22f else 0.14f) * alpha

    Canvas(modifier = modifier.size(size)) {
        if (visibleRings.isEmpty()) return@Canvas

        val strokePx = strokeWidthDp.toPx()
        val gapPx = ringGapDp.toPx()
        val glowStrokePx = strokePx * 1.75f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val outerRadius = (minOf(this.size.width, this.size.height) - strokePx) / 2f

        visibleRings.forEachIndexed { index, ring ->
            val radius = outerRadius - index * (strokePx + gapPx)
            if (radius <= 0f) return@forEachIndexed

            val baseColor = ringColorFor(ring.metric, isDark)
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            // 1. Subtle background track ring (0%)
            drawCircle(
                color = baseColor.copy(alpha = trackAlpha),
                radius = radius,
                center = center,
                style = Stroke(width = strokePx),
            )

            // 2. Progress arc or closed 360° ring + subtle outer glow
            val ratio = ring.ratio
            when {
                ratio >= 1f -> {
                    drawCircle(
                        color = baseColor.copy(alpha = glowAlpha),
                        radius = radius,
                        center = center,
                        style = Stroke(width = glowStrokePx),
                    )
                    drawCircle(
                        color = baseColor.copy(alpha = alpha),
                        radius = radius,
                        center = center,
                        style = Stroke(width = strokePx),
                    )
                }
                ratio > 0f -> {
                    val sweep = (ratio * 360f).coerceIn(12f, 360f)
                    drawArc(
                        color = baseColor.copy(alpha = alpha),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }
            }
        }
    }
}

/**
 * Compact 6.dp top-right habit check-in micro-badge for calendar cells.
 * - [HabitBadgeStatus.ALL_DONE]: solid lavender dot
 * - [HabitBadgeStatus.PARTIAL]: hollow lavender ring
 * - [HabitBadgeStatus.NONE_DONE] / [HabitBadgeStatus.HIDDEN]: invisible (renders nothing)
 */
@Composable
fun HabitMicroBadge(
    status: HabitBadgeStatus,
    modifier: Modifier = Modifier,
    size: Dp = 6.dp,
    alpha: Float = 1f,
) {
    if (status == HabitBadgeStatus.HIDDEN || status == HabitBadgeStatus.NONE_DONE) return
    val color = ringColorFor(RingMetric.HABITS).copy(alpha = alpha)
    Canvas(modifier = modifier.size(size)) {
        val radius = minOf(this.size.width, this.size.height) / 2f
        when (status) {
            HabitBadgeStatus.ALL_DONE -> {
                drawCircle(color = color, radius = radius)
            }
            HabitBadgeStatus.PARTIAL -> {
                val stroke = 1.5.dp.toPx()
                drawCircle(
                    color = color,
                    radius = (radius - stroke / 2f).coerceAtLeast(0.5f),
                    style = Stroke(width = stroke),
                )
            }
            HabitBadgeStatus.NONE_DONE, HabitBadgeStatus.HIDDEN -> Unit
        }
    }
}
