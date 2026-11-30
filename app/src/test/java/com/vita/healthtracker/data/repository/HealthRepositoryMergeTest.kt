package com.vita.healthtracker.data.repository

import com.vita.healthtracker.data.local.entity.DailyHealthSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthRepositoryMergeTest {

    @Test
    fun `mergeDailySnapshots detects and persists advanced metric updates`() {
        val base = DailyHealthSnapshot(
            date = "2026-06-10",
            steps = 8000,
            updatedAtEpochMs = 1_000L,
            source = "health_connect",
        )
        val incoming = DailyHealthSnapshot(
            date = "2026-06-10",
            steps = 8000,
            avgStress = 31,
            maxStress = 78,
            bodyBatteryHigh = 92,
            bodyBatteryLow = 28,
            avgSpo2 = 97,
            avgRespiration = 14.5,
            hrv = 64,
            weightKg = 55.2,
            updatedAtEpochMs = 2_000L,
            source = "health_connect",
        )

        val merged = HealthRepository.mergeDailySnapshots(base, incoming, nowEpochMs = 5_000L)

        assertEquals(31, merged.avgStress)
        assertEquals(78, merged.maxStress)
        assertEquals(92, merged.bodyBatteryHigh)
        assertEquals(28, merged.bodyBatteryLow)
        assertEquals(97, merged.avgSpo2)
        assertEquals(14.5, merged.avgRespiration ?: 0.0, 0.01)
        assertEquals(64, merged.hrv)
        assertEquals(55.2, merged.weightKg ?: 0.0, 0.01)
        assertEquals(5_000L, merged.updatedAtEpochMs)
    }

    @Test
    fun `mergeDailySnapshots keeps updatedAt unchanged when nothing actually changed`() {
        val base = DailyHealthSnapshot(
            date = "2026-06-10",
            steps = 8000,
            avgStress = 31,
            hrv = 64,
            updatedAtEpochMs = 1_000L,
            source = "health_connect",
        )
        val merged = HealthRepository.mergeDailySnapshots(base, base.copy(updatedAtEpochMs = 9_999L), nowEpochMs = 5_000L)
        assertEquals(1_000L, merged.updatedAtEpochMs)
        assertTrue(merged == base)
    }
}
