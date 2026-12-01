package com.vita.healthtracker.domain

import com.vita.healthtracker.data.local.entity.DailyHealthSnapshot
import com.vita.healthtracker.data.local.entity.ExerciseSession
import com.vita.healthtracker.data.local.entity.HabitCheckIn
import com.vita.healthtracker.data.local.entity.HabitDefinition
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarRingsCalculatorTest {

    private val utc = ZoneOffset.UTC
    private val defaultGoals = DailyGoals(stepGoal = 10_000, activeCalorieGoal = 400, exerciseMinutesGoal = 30)

    private fun epochMs(date: LocalDate): Long =
        date.atStartOfDay(utc).toInstant().toEpochMilli()

    private fun sampleExercise(
        id: String = "ex1",
        date: LocalDate,
        durationMinutes: Long = 35L,
        activeCalories: Double? = 280.0,
        totalCalories: Double? = 320.0,
    ): ExerciseSession {
        val start = epochMs(date)
        return ExerciseSession(
            id = id,
            type = "running",
            startEpochMs = start,
            endEpochMs = start + durationMinutes * 60_000L,
            durationMinutes = durationMinutes,
            distanceMeters = 5000.0,
            activeCalories = activeCalories,
            totalCalories = totalCalories,
            avgHeartRate = 145,
            maxHeartRate = 170,
            source = "garmin_api",
        )
    }

    @Test
    fun standardThreeRingCalculationAndAllClosedFlag() {
        val date = LocalDate.of(2026, 5, 10)
        val daily = DailyHealthSnapshot(
            date = date.toString(),
            steps = 12_500L,
            activeCalories = 450.0,
            totalCalories = 2100.0,
            activeMinutes = 40L,
            source = "garmin_api",
        )
        val summary = CalendarRingsCalculator.calculateDay(
            date = date,
            daily = daily,
            dayExercises = emptyList(),
            allHabits = emptyList(),
            dayCheckIns = emptyList(),
            goals = defaultGoals,
            isPhoneOnlyDegraded = false,
            zone = utc,
        )

        assertEquals(3, summary.rings.size)
        assertEquals(RingMetric.STEPS, summary.rings[0].metric)
        assertEquals(1.25f, summary.rings[0].ratio, 0.001f)
        assertEquals(RingMetric.ACTIVE_CALORIES, summary.rings[1].metric)
        assertEquals(1.125f, summary.rings[1].ratio, 0.001f)
        assertEquals(RingMetric.EXERCISE_MINUTES, summary.rings[2].metric)
        assertEquals(40f / 30f, summary.rings[2].ratio, 0.001f)
        assertTrue(summary.allActiveRingsClosed)
        assertTrue(summary.hasAnyPhysiologicalData)
        assertEquals(HabitBadgeStatus.HIDDEN, summary.habitBadgeStatus)
    }

    @Test
    fun activeCaloriesFallsBackToWorkoutsAndNeverUsesTotalCalories() {
        val date = LocalDate.of(2026, 5, 11)
        // Daily has BMR-inflated totalCalories=1950 but null/0 activeCalories.
        val dailyOnlyTotal = DailyHealthSnapshot(
            date = date.toString(),
            steps = 5_000L,
            activeCalories = null,
            totalCalories = 1950.0,
            activeMinutes = 10L,
            source = "health_connect",
        )

        val noWorkouts = CalendarRingsCalculator.calculateDay(
            date = date,
            daily = dailyOnlyTotal,
            dayExercises = emptyList(),
            allHabits = emptyList(),
            dayCheckIns = emptyList(),
            goals = defaultGoals,
            zone = utc,
        )
        assertNull(noWorkouts.activeCalories)
        assertEquals(0f, noWorkouts.rings.first { it.metric == RingMetric.ACTIVE_CALORIES }.ratio, 0.0001f)
        assertFalse(noWorkouts.allActiveRingsClosed)

        val withWorkouts = CalendarRingsCalculator.calculateDay(
            date = date,
            daily = dailyOnlyTotal,
            dayExercises = listOf(
                sampleExercise(id = "e1", date = date, durationMinutes = 20L, activeCalories = 180.0),
                sampleExercise(id = "e2", date = date, durationMinutes = 15L, activeCalories = 120.0),
            ),
            allHabits = emptyList(),
            dayCheckIns = emptyList(),
            goals = defaultGoals,
            zone = utc,
        )
        assertEquals(300.0, withWorkouts.activeCalories!!, 0.001)
        assertEquals(0.75f, withWorkouts.rings.first { it.metric == RingMetric.ACTIVE_CALORIES }.ratio, 0.001f)
    }

    @Test
    fun exerciseMinutesUsesMaxOfActiveMinutesAndWorkoutDurationSum() {
        val date = LocalDate.of(2026, 5, 12)
        // Case A: Garmin activeMinutes (50) > workout sum (35) -> must pick 50, NOT 85
        val summaryGarminHigher = CalendarRingsCalculator.calculateDay(
            date = date,
            daily = DailyHealthSnapshot(date = date.toString(), activeMinutes = 50L, source = "garmin_api"),
            dayExercises = listOf(sampleExercise(date = date, durationMinutes = 35L)),
            allHabits = emptyList(),
            dayCheckIns = emptyList(),
            goals = defaultGoals,
            zone = utc,
        )
        assertEquals(50L, summaryGarminHigher.exerciseMinutes)

        // Case B: Workout sum (25 + 20 = 45) > daily activeMinutes (15) -> must pick 45, NOT 60
        val summaryWorkoutsHigher = CalendarRingsCalculator.calculateDay(
            date = date,
            daily = DailyHealthSnapshot(date = date.toString(), activeMinutes = 15L, source = "health_connect"),
            dayExercises = listOf(
                sampleExercise(id = "e1", date = date, durationMinutes = 25L),
                sampleExercise(id = "e2", date = date, durationMinutes = 20L),
            ),
            allHabits = emptyList(),
            dayCheckIns = emptyList(),
            goals = defaultGoals,
            zone = utc,
        )
        assertEquals(45L, summaryWorkoutsHigher.exerciseMinutes)
    }

    @Test
    fun habitHistoricalDenominatorAntiDriftForNewAndArchivedHabits() {
        val april10 = LocalDate.of(2026, 4, 10)
        val may01 = LocalDate.of(2026, 5, 1)

        val oldActiveHabit = HabitDefinition(
            id = "h_water",
            name = "Drink Water",
            colorHex = 0xFF74C0FC,
            createdAtEpochMs = epochMs(LocalDate.of(2026, 3, 1)),
            isArchived = false,
        )
        val newlyCreatedHabit = HabitDefinition(
            id = "h_read",
            name = "Read 20m",
            colorHex = 0xFF8CE99A,
            createdAtEpochMs = epochMs(may01),
            isArchived = false,
        )
        val archivedHabit = HabitDefinition(
            id = "h_stretch",
            name = "Stretch",
            colorHex = 0xFFFFD166,
            createdAtEpochMs = epochMs(LocalDate.of(2026, 3, 1)),
            isArchived = true,
        )
        val allHabits = listOf(oldActiveHabit, newlyCreatedHabit, archivedHabit)

        // On April 10: user completed oldActiveHabit + archivedHabit (newlyCreatedHabit didn't exist yet).
        val aprilCheckIns = listOf(
            HabitCheckIn("h_water", april10.toString(), HabitCheckIn.StatusDone),
            HabitCheckIn("h_stretch", april10.toString(), HabitCheckIn.StatusDone),
        )
        val aprilSummary = CalendarRingsCalculator.calculateDay(
            date = april10,
            daily = null,
            dayExercises = emptyList(),
            allHabits = allHabits,
            dayCheckIns = aprilCheckIns,
            goals = defaultGoals,
            zone = utc,
        )
        // Expected on April 10 = {h_water (active & created <= Apr 10), h_stretch (has checkIn on Apr 10)}.
        // h_read created on May 1 MUST NOT break April 10's ALL_DONE status!
        assertEquals(2, aprilSummary.habitsExpected)
        assertEquals(2, aprilSummary.habitsCompleted)
        assertEquals(HabitBadgeStatus.ALL_DONE, aprilSummary.habitBadgeStatus)

        // On May 1: user only completed h_water; h_read is active & created <= May 1; h_stretch is archived with no check-in.
        val mayCheckIns = listOf(
            HabitCheckIn("h_water", may01.toString(), HabitCheckIn.StatusDone),
        )
        val maySummary = CalendarRingsCalculator.calculateDay(
            date = may01,
            daily = null,
            dayExercises = emptyList(),
            allHabits = allHabits,
            dayCheckIns = mayCheckIns,
            goals = defaultGoals,
            zone = utc,
        )
        assertEquals(2, maySummary.habitsExpected)
        assertEquals(1, maySummary.habitsCompleted)
        assertEquals(HabitBadgeStatus.PARTIAL, maySummary.habitBadgeStatus)

        // On May 2 with zero check-ins: expected = 2, completed = 0 -> NONE_DONE
        val may02Summary = CalendarRingsCalculator.calculateDay(
            date = LocalDate.of(2026, 5, 2),
            daily = null,
            dayExercises = emptyList(),
            allHabits = allHabits,
            dayCheckIns = emptyList(),
            goals = defaultGoals,
            zone = utc,
        )
        assertEquals(2, may02Summary.habitsExpected)
        assertEquals(0, may02Summary.habitsCompleted)
        assertEquals(HabitBadgeStatus.NONE_DONE, may02Summary.habitBadgeStatus)
    }

    @Test
    fun phoneOnlyMonthDegradesToOneOrTwoRingsAndHidesCornerBadge() {
        val month = YearMonth.of(2026, 5)
        val day1 = LocalDate.of(2026, 5, 1)
        val day2 = LocalDate.of(2026, 5, 2)

        val phoneDailyMap = mapOf(
            day1.toString() to DailyHealthSnapshot(date = day1.toString(), steps = 10_200L, source = "phone"),
            day2.toString() to DailyHealthSnapshot(date = day2.toString(), steps = 5_000L, source = "phone"),
        )
        assertTrue(CalendarRingsCalculator.isPhoneOnlyMonth(month, phoneDailyMap, emptyMap()))

        // Empty month must NOT degrade
        assertFalse(CalendarRingsCalculator.isPhoneOnlyMonth(month, emptyMap(), emptyMap()))

        // Any exercise in month prevents phone-only degradation
        assertFalse(
            CalendarRingsCalculator.isPhoneOnlyMonth(
                month,
                phoneDailyMap,
                mapOf(day1 to listOf(sampleExercise(date = day1))),
            ),
        )

        // Any watch/HC snapshot prevents phone-only degradation
        val mixedDaily = phoneDailyMap + (day2.toString() to DailyHealthSnapshot(date = day2.toString(), steps = 6_000L, source = "health_connect"))
        assertFalse(CalendarRingsCalculator.isPhoneOnlyMonth(month, mixedDaily, emptyMap()))

        // Degraded with NO habits -> 1 ring (STEPS), badge HIDDEN
        val oneRing = CalendarRingsCalculator.calculateDay(
            date = day1,
            daily = phoneDailyMap[day1.toString()],
            dayExercises = emptyList(),
            allHabits = emptyList(),
            dayCheckIns = emptyList(),
            goals = defaultGoals,
            isPhoneOnlyDegraded = true,
            zone = utc,
        )
        assertEquals(listOf(RingMetric.STEPS), oneRing.rings.map { it.metric })
        assertEquals(HabitBadgeStatus.HIDDEN, oneRing.habitBadgeStatus)
        assertTrue(oneRing.allActiveRingsClosed)

        // Degraded WITH habits -> 2 rings (STEPS, HABITS), duplicate corner badge HIDDEN
        val habit = HabitDefinition("h1", "Walk", 0xFF74C0FC, createdAtEpochMs = epochMs(day1))
        val twoRings = CalendarRingsCalculator.calculateDay(
            date = day1,
            daily = phoneDailyMap[day1.toString()],
            dayExercises = emptyList(),
            allHabits = listOf(habit),
            dayCheckIns = listOf(HabitCheckIn("h1", day1.toString(), HabitCheckIn.StatusDone)),
            goals = defaultGoals,
            isPhoneOnlyDegraded = true,
            zone = utc,
        )
        assertEquals(listOf(RingMetric.STEPS, RingMetric.HABITS), twoRings.rings.map { it.metric })
        assertEquals(HabitBadgeStatus.HIDDEN, twoRings.habitBadgeStatus)
        assertTrue(twoRings.allActiveRingsClosed)
    }

    @Test
    fun zeroGoalHidesCorrespondingRing() {
        val date = LocalDate.of(2026, 5, 15)
        val goals = DailyGoals(stepGoal = 10_000, activeCalorieGoal = 0, exerciseMinutesGoal = 30)
        val summary = CalendarRingsCalculator.calculateDay(
            date = date,
            daily = DailyHealthSnapshot(date = date.toString(), steps = 10_000L, activeMinutes = 30L),
            dayExercises = emptyList(),
            allHabits = emptyList(),
            dayCheckIns = emptyList(),
            goals = goals,
            zone = utc,
        )
        assertEquals(listOf(RingMetric.STEPS, RingMetric.EXERCISE_MINUTES), summary.rings.map { it.metric })
        assertTrue(summary.allActiveRingsClosed)
    }

    @Test
    fun monthlySummaryCountsFullClosedDaysAndHabitFullDays() {
        val day1 = LocalDate.of(2026, 5, 1)
        val day2 = LocalDate.of(2026, 5, 2)
        val day3 = LocalDate.of(2026, 5, 3)
        val habit = HabitDefinition("h1", "Hydrate", 0xFF74C0FC, createdAtEpochMs = epochMs(day1))

        val s1 = CalendarRingsCalculator.calculateDay(
            date = day1,
            daily = DailyHealthSnapshot(day1.toString(), steps = 10_000L, activeCalories = 420.0, activeMinutes = 35L),
            dayExercises = emptyList(),
            allHabits = listOf(habit),
            dayCheckIns = listOf(HabitCheckIn("h1", day1.toString(), HabitCheckIn.StatusDone)),
            goals = defaultGoals,
            zone = utc,
        )
        val s2 = CalendarRingsCalculator.calculateDay(
            date = day2,
            daily = DailyHealthSnapshot(day2.toString(), steps = 4_000L, activeCalories = 200.0, activeMinutes = 10L),
            dayExercises = emptyList(),
            allHabits = listOf(habit),
            dayCheckIns = listOf(HabitCheckIn("h1", day2.toString(), HabitCheckIn.StatusDone)),
            goals = defaultGoals,
            zone = utc,
        )
        val s3 = CalendarRingsCalculator.calculateDay(
            date = day3,
            daily = DailyHealthSnapshot(day3.toString(), steps = 11_000L, activeCalories = 500.0, activeMinutes = 40L),
            dayExercises = emptyList(),
            allHabits = listOf(habit),
            dayCheckIns = emptyList(),
            goals = defaultGoals,
            zone = utc,
        )

        val monthSummary = CalendarRingsCalculator.calculateMonthSummary(
            inMonthDaySummaries = listOf(s1, s2, s3),
            isPhoneOnlyDegraded = false,
        )
        assertEquals(2, monthSummary.fullClosedDays)
        assertEquals(2, monthSummary.habitFullDays)
        assertFalse(monthSummary.isPhoneOnlyDegraded)
    }
}
