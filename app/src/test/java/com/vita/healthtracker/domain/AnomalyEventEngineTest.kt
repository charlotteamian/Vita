package com.vita.healthtracker.domain

import com.vita.healthtracker.data.local.entity.DailyHealthSnapshot
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnomalyEventEngineTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    @Test
    fun `spo2 sentinel zero does not trigger respiratory low oxygen alert`() {
        val today = LocalDate.of(2026, 6, 15)
        val history = listOf(
            DailyHealthSnapshot(date = today.minusDays(2).toString(), avgSpo2 = 0),
            DailyHealthSnapshot(date = today.minusDays(1).toString(), avgSpo2 = 0),
        )
        val todaySnapshot = DailyHealthSnapshot(date = today.toString(), avgSpo2 = 0)

        val events = AnomalyEventEngine.detect(
            date = today,
            today = todaySnapshot,
            lastSleep = null,
            historyDaily = history,
            historySleep = emptyList(),
            habits = emptyList(),
            habitCheckIns = emptyList(),
            moods = emptyList(),
            cycleEntries = emptyList(),
            zone = zone,
        )

        assertFalse(
            "avgSpo2 = 0 must never trigger false low-oxygen respiratory signal",
            events.any { it.id == "respiratory_signal" },
        )
    }

    @Test
    fun `repeated spo2 92 triggers respiratory low oxygen signal`() {
        val today = LocalDate.of(2026, 6, 15)
        val history = listOf(
            DailyHealthSnapshot(date = today.minusDays(1).toString(), avgSpo2 = 92),
        )
        val todaySnapshot = DailyHealthSnapshot(date = today.toString(), avgSpo2 = 92)

        val events = AnomalyEventEngine.detect(
            date = today,
            today = todaySnapshot,
            lastSleep = null,
            historyDaily = history,
            historySleep = emptyList(),
            habits = emptyList(),
            habitCheckIns = emptyList(),
            moods = emptyList(),
            cycleEntries = emptyList(),
            zone = zone,
        )

        assertTrue(
            "Two recent days with avgSpo2 = 92 must trigger respiratory_signal",
            events.any { it.id == "respiratory_signal" && it.category == AnomalyCategory.RESPIRATORY },
        )
    }
}
