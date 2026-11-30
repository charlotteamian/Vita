package com.vita.healthtracker.domain

import com.vita.healthtracker.data.local.entity.HabitCheckIn
import java.time.LocalDate

/** 习惯打卡连续天数计算。 */
object HabitStreakCalculator {

    fun longestStreak(checkIns: List<HabitCheckIn>, habitId: String? = null): Int {
        val doneDates = doneDates(checkIns, habitId).sorted()
        if (doneDates.isEmpty()) return 0

        var longest = 1
        var current = 1
        for (index in 1 until doneDates.size) {
            current = if (doneDates[index - 1].plusDays(1) == doneDates[index]) {
                current + 1
            } else {
                1
            }
            if (current > longest) longest = current
        }
        return longest
    }

    fun currentStreak(
        checkIns: List<HabitCheckIn>,
        today: LocalDate = LocalDate.now(),
        habitId: String? = null,
    ): Int {
        val doneDates = doneDates(checkIns, habitId).toSet()
        var current = today
        var count = 0
        while (current in doneDates) {
            count += 1
            current = current.minusDays(1)
        }
        return count
    }

    private fun doneDates(checkIns: List<HabitCheckIn>, habitId: String?): List<LocalDate> =
        checkIns
            .asSequence()
            .filter { it.status == HabitCheckIn.StatusDone }
            .filter { habitId == null || it.habitId == habitId }
            .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
            .distinct()
            .toList()
}
