package com.vita.healthtracker.domain

import com.vita.healthtracker.data.local.entity.DailyHealthSnapshot
import com.vita.healthtracker.data.local.entity.ExerciseSession
import com.vita.healthtracker.data.local.entity.HabitCheckIn
import com.vita.healthtracker.data.local.entity.HabitDefinition
import com.vita.healthtracker.data.prefs.SettingsPreferences
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

enum class RingMetric {
    STEPS,
    ACTIVE_CALORIES,
    EXERCISE_MINUTES,
    HABITS,
}

data class RingProgress(
    val metric: RingMetric,
    val current: Double,
    val goal: Double,
    val ratio: Float,
)

enum class HabitBadgeStatus {
    HIDDEN,
    NONE_DONE,
    PARTIAL,
    ALL_DONE,
}

data class DayHabitItem(
    val habitId: String,
    val name: String,
    val colorHex: Long,
    val checked: Boolean,
    val isArchived: Boolean = false,
)

data class DailyGoals(
    val stepGoal: Int = SettingsPreferences.DEFAULT_DAILY_STEP_GOAL,
    val activeCalorieGoal: Int = SettingsPreferences.DEFAULT_DAILY_ACTIVE_CALORIE_GOAL,
    val exerciseMinutesGoal: Int = SettingsPreferences.DEFAULT_DAILY_EXERCISE_MINUTES_GOAL,
)

data class DayGoalSummary(
    val rings: List<RingProgress>,
    val steps: Long,
    val stepGoal: Int,
    val activeCalories: Double?,
    val activeCalorieGoal: Int,
    val exerciseMinutes: Long,
    val exerciseMinutesGoal: Int,
    val habitsCompleted: Int,
    val habitsExpected: Int,
    val habitBadgeStatus: HabitBadgeStatus,
    val hasAnyPhysiologicalData: Boolean,
    val allActiveRingsClosed: Boolean,
)

data class MonthRingSummary(
    val fullClosedDays: Int,
    val habitFullDays: Int,
    val isPhoneOnlyDegraded: Boolean,
)

/**
 * Pure domain calculator for Option A calendar activity rings, top-right habit micro-badges,
 * phone-only graceful degradation, and monthly completion summaries.
 */
object CalendarRingsCalculator {

    private const val SOURCE_PHONE = "phone"

    /**
     * Detects whether a displayed month should degrade from 3 physiological rings to 1-2 crisp
     * rings (Steps + optional Habits). Degrades only when the month has at least one non-empty
     * [DailyHealthSnapshot], every non-empty snapshot in the month has `source == "phone"`,
     * and there are zero [ExerciseSession] records in that month.
     */
    fun isPhoneOnlyMonth(
        month: YearMonth,
        dailyByDate: Map<String, DailyHealthSnapshot>,
        exercisesByDate: Map<LocalDate?, List<ExerciseSession>>,
    ): Boolean {
        val monthDates = (1..month.lengthOfMonth()).map { month.atDay(it) }
        val nonEmptyDaily = monthDates.mapNotNull { date ->
            dailyByDate[date.toString()]?.takeIf { it.hasAnyPhysiologicalMetrics() }
        }
        if (nonEmptyDaily.isEmpty()) return false
        val hasAnyExercise = monthDates.any { date ->
            exercisesByDate[date].orEmpty().isNotEmpty()
        }
        return !hasAnyExercise && nonEmptyDaily.all { it.source == SOURCE_PHONE }
    }

    /**
     * Computes expected habits for [date] with historical denominator anti-drift:
     * `(habits where createdDate <= date && !isArchived) union (habits with a HabitCheckIn on date)`.
     *
     * Adding a new habit today never breaks last month's full-completion record, and archiving
     * an old habit never erases past check-ins.
     */
    fun expectedHabitsForDate(
        date: LocalDate,
        allHabits: List<HabitDefinition>,
        dayCheckIns: List<HabitCheckIn>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<HabitDefinition> {
        val checkedOrLoggedIds = dayCheckIns
            .asSequence()
            .filter { it.date == date.toString() }
            .map { it.habitId }
            .toSet()

        return allHabits.filter { habit ->
            val createdDate = Instant.ofEpochMilli(habit.createdAtEpochMs)
                .atZone(zone)
                .toLocalDate()
            (!habit.isArchived && !createdDate.isAfter(date)) || (habit.id in checkedOrLoggedIds)
        }
    }

    /**
     * Builds the interactive habit list for [SelectedDaySummary] on [date].
     * Includes all currently active habits (allowing historical backfill even for recently created
     * habits) plus any archived habit that already has a check-in recorded on [date].
     */
    fun dayHabitItems(
        date: LocalDate,
        allHabits: List<HabitDefinition>,
        dayCheckIns: List<HabitCheckIn>,
    ): List<DayHabitItem> {
        val dateStr = date.toString()
        val checkInByHabitId = dayCheckIns
            .asSequence()
            .filter { it.date == dateStr }
            .associateBy { it.habitId }

        return allHabits
            .filter { habit -> !habit.isArchived || habit.id in checkInByHabitId }
            .map { habit ->
                val checked = checkInByHabitId[habit.id]?.status == HabitCheckIn.StatusDone
                DayHabitItem(
                    habitId = habit.id,
                    name = habit.name,
                    colorHex = habit.colorHex,
                    checked = checked,
                    isArchived = habit.isArchived,
                )
            }
    }

    fun calculateDay(
        date: LocalDate,
        daily: DailyHealthSnapshot?,
        dayExercises: List<ExerciseSession>,
        allHabits: List<HabitDefinition>,
        dayCheckIns: List<HabitCheckIn>,
        goals: DailyGoals = DailyGoals(),
        isPhoneOnlyDegraded: Boolean = false,
        hasSleep: Boolean = false,
        zone: ZoneId = ZoneId.systemDefault(),
    ): DayGoalSummary {
        val steps = (daily?.steps ?: 0L).coerceAtLeast(0L)

        // Prefer daily activeCalories > 0, fallback to workout activeCalories sum.
        // NEVER use totalCalories (which includes BMR).
        val activeCalories = daily?.activeCalories?.takeIf { it > 0.0 }
            ?: dayExercises.sumOf { (it.activeCalories ?: 0.0).coerceAtLeast(0.0) }
                .takeIf { it > 0.0 }

        // Prevent double counting Garmin intensity minutes vs workout durations.
        val workoutMinutes = dayExercises.sumOf { it.durationMinutes.coerceAtLeast(0L) }
        val exerciseMinutes = maxOf((daily?.activeMinutes ?: 0L).coerceAtLeast(0L), workoutMinutes)

        val dateStr = date.toString()
        val expectedHabits = expectedHabitsForDate(date, allHabits, dayCheckIns, zone)
        val expectedIds = expectedHabits.mapTo(mutableSetOf()) { it.id }
        val habitsExpected = expectedHabits.size
        val habitsCompleted = dayCheckIns
            .asSequence()
            .filter { it.date == dateStr && it.status == HabitCheckIn.StatusDone && it.habitId in expectedIds }
            .map { it.habitId }
            .distinct()
            .count()

        val rawHabitBadgeStatus = when {
            habitsExpected == 0 -> HabitBadgeStatus.HIDDEN
            habitsCompleted >= habitsExpected -> HabitBadgeStatus.ALL_DONE
            habitsCompleted > 0 -> HabitBadgeStatus.PARTIAL
            else -> HabitBadgeStatus.NONE_DONE
        }

        val rings = buildList {
            if (isPhoneOnlyDegraded) {
                if (goals.stepGoal > 0) {
                    add(ringProgress(RingMetric.STEPS, steps.toDouble(), goals.stepGoal.toDouble()))
                }
                if (habitsExpected > 0) {
                    add(ringProgress(RingMetric.HABITS, habitsCompleted.toDouble(), habitsExpected.toDouble()))
                }
            } else {
                if (goals.stepGoal > 0) {
                    add(ringProgress(RingMetric.STEPS, steps.toDouble(), goals.stepGoal.toDouble()))
                }
                if (goals.activeCalorieGoal > 0) {
                    add(
                        ringProgress(
                            RingMetric.ACTIVE_CALORIES,
                            activeCalories ?: 0.0,
                            goals.activeCalorieGoal.toDouble(),
                        ),
                    )
                }
                if (goals.exerciseMinutesGoal > 0) {
                    add(
                        ringProgress(
                            RingMetric.EXERCISE_MINUTES,
                            exerciseMinutes.toDouble(),
                            goals.exerciseMinutesGoal.toDouble(),
                        ),
                    )
                }
            }
        }

        // In phone-only degraded mode, habits are already shown as the inner ring, so hide the
        // duplicate top-right corner badge.
        val habitBadgeStatus = if (isPhoneOnlyDegraded) {
            HabitBadgeStatus.HIDDEN
        } else {
            rawHabitBadgeStatus
        }

        val hasAnyPhysiologicalData = steps > 0L ||
            (activeCalories ?: 0.0) > 0.0 ||
            exerciseMinutes > 0L ||
            daily?.hasAnyPhysiologicalMetrics() == true ||
            dayExercises.isNotEmpty() ||
            hasSleep

        val allActiveRingsClosed = rings.isNotEmpty() && rings.all { it.ratio >= 1f }

        return DayGoalSummary(
            rings = rings,
            steps = steps,
            stepGoal = goals.stepGoal,
            activeCalories = activeCalories,
            activeCalorieGoal = goals.activeCalorieGoal,
            exerciseMinutes = exerciseMinutes,
            exerciseMinutesGoal = goals.exerciseMinutesGoal,
            habitsCompleted = habitsCompleted,
            habitsExpected = habitsExpected,
            habitBadgeStatus = habitBadgeStatus,
            hasAnyPhysiologicalData = hasAnyPhysiologicalData,
            allActiveRingsClosed = allActiveRingsClosed,
        )
    }

    fun calculateMonthSummary(
        inMonthDaySummaries: List<DayGoalSummary>,
        isPhoneOnlyDegraded: Boolean,
    ): MonthRingSummary {
        val fullClosedDays = inMonthDaySummaries.count { summary ->
            summary.rings.isNotEmpty() && summary.rings.all { it.ratio >= 1f }
        }
        val habitFullDays = inMonthDaySummaries.count { summary ->
            if (isPhoneOnlyDegraded) {
                summary.habitsExpected > 0 && summary.habitsCompleted >= summary.habitsExpected
            } else {
                summary.habitBadgeStatus == HabitBadgeStatus.ALL_DONE
            }
        }
        return MonthRingSummary(
            fullClosedDays = fullClosedDays,
            habitFullDays = habitFullDays,
            isPhoneOnlyDegraded = isPhoneOnlyDegraded,
        )
    }

    private fun ringProgress(metric: RingMetric, current: Double, goal: Double): RingProgress {
        val safeCurrent = current.coerceAtLeast(0.0)
        val safeGoal = goal.coerceAtLeast(0.0)
        val ratio = if (safeGoal > 0.0) (safeCurrent / safeGoal).toFloat().coerceAtLeast(0f) else 0f
        return RingProgress(
            metric = metric,
            current = safeCurrent,
            goal = safeGoal,
            ratio = ratio,
        )
    }

    private fun DailyHealthSnapshot.hasAnyPhysiologicalMetrics(): Boolean =
        steps > 0L ||
            (distanceMeters ?: 0.0) > 0.0 ||
            (activeCalories ?: 0.0) > 0.0 ||
            (activeMinutes ?: 0L) > 0L ||
            (floorsClimbed ?: 0.0) > 0.0 ||
            (avgHeartRate ?: 0) > 0 ||
            (restingHeartRate ?: 0) > 0 ||
            (avgStress ?: 0) > 0 ||
            (maxStress ?: 0) > 0 ||
            (avgSpo2 ?: 0) > 0 ||
            (avgRespiration ?: 0.0) > 0.0 ||
            (hrv ?: 0) > 0 ||
            (weightKg ?: 0.0) > 0.0
}
