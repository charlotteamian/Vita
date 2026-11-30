package com.vita.healthtracker.domain

import com.vita.healthtracker.data.local.entity.HabitCheckIn
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HabitStreakCalculatorTest {

    @Test
    fun `empty check-ins produce zero streaks`() {
        val today = LocalDate.of(2026, 6, 15)
        assertEquals(0, HabitStreakCalculator.currentStreak(emptyList(), today, "h1"))
        assertEquals(0, HabitStreakCalculator.longestStreak(emptyList(), "h1"))
    }

    @Test
    fun `currentStreak counts consecutive done days ending today`() {
        val today = LocalDate.of(2026, 6, 15)
        val checkIns = listOf(
            HabitCheckIn("h1", "2026-06-15", HabitCheckIn.StatusDone),
            HabitCheckIn("h1", "2026-06-14", HabitCheckIn.StatusDone),
            HabitCheckIn("h1", "2026-06-13", HabitCheckIn.StatusDone),
            HabitCheckIn("h1", "2026-06-12", HabitCheckIn.StatusMissed),
            HabitCheckIn("h1", "2026-06-11", HabitCheckIn.StatusDone),
            HabitCheckIn("h2", "2026-06-12", HabitCheckIn.StatusDone),
        )
        assertEquals(3, HabitStreakCalculator.currentStreak(checkIns, today, "h1"))
        assertEquals(0, HabitStreakCalculator.currentStreak(checkIns, today, "h2"))
    }

    @Test
    fun `longestStreak finds maximum run per habit and ignores missed or malformed dates`() {
        val checkIns = listOf(
            HabitCheckIn("h1", "2026-06-01", HabitCheckIn.StatusDone),
            HabitCheckIn("h1", "2026-06-02", HabitCheckIn.StatusDone),
            HabitCheckIn("h1", "2026-06-03", HabitCheckIn.StatusDone),
            HabitCheckIn("h1", "2026-06-04", HabitCheckIn.StatusDone),
            HabitCheckIn("h1", "2026-06-05", HabitCheckIn.StatusMissed),
            HabitCheckIn("h1", "2026-06-06", HabitCheckIn.StatusDone),
            HabitCheckIn("h1", "2026-06-07", HabitCheckIn.StatusDone),
            HabitCheckIn("h1", "not-a-date", HabitCheckIn.StatusDone),
            HabitCheckIn("h2", "2026-06-05", HabitCheckIn.StatusDone),
        )
        assertEquals(4, HabitStreakCalculator.longestStreak(checkIns, "h1"))
        assertEquals(1, HabitStreakCalculator.longestStreak(checkIns, "h2"))
        assertEquals(7, HabitStreakCalculator.longestStreak(checkIns, habitId = null))
    }
}
