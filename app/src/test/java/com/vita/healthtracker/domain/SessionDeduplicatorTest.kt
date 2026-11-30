package com.vita.healthtracker.domain

import com.vita.healthtracker.data.local.entity.ExerciseSession
import com.vita.healthtracker.data.local.entity.SleepSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionDeduplicatorTest {

    @Test
    fun `deleted exercise tombstone is preserved across cross-source duplicate cluster`() {
        val start = 1_780_000_000_000L
        val end = start + 40L * 60_000L
        val garminDeleted = ExerciseSession(
            id = "garmin-1001",
            type = "running",
            name = "Morning Run",
            startEpochMs = start,
            endEpochMs = end,
            durationMinutes = 40,
            distanceMeters = 6000.0,
            activeCalories = 400.0,
            avgHeartRate = 152,
            maxHeartRate = 175,
            isDeleted = true,
            source = "garmin_api",
        )
        val hcDuplicate = ExerciseSession(
            id = "hc-2002",
            type = "56",
            name = null,
            startEpochMs = start + 10_000L,
            endEpochMs = end + 10_000L,
            durationMinutes = 40,
            distanceMeters = null,
            activeCalories = null,
            avgHeartRate = null,
            maxHeartRate = null,
            isDeleted = false,
            source = "com.garmin.android.apps.connectmobile",
        )

        val merged = SessionDeduplicator.mergeExerciseSessions(listOf(garminDeleted, hcDuplicate))

        assertEquals(1, merged.sessions.size)
        val survivor = merged.sessions.single()
        assertTrue("Deleted tombstone must not be resurrected by cross-source duplicate", survivor.isDeleted)
        assertEquals("garmin-1001", survivor.id)
        assertEquals(setOf("hc-2002"), merged.duplicateIds)
    }

    @Test
    fun `deleted HC duplicate still marks Garmin cluster as deleted`() {
        val start = 1_780_000_000_000L
        val end = start + 30L * 60_000L
        val garminActive = ExerciseSession(
            id = "garmin-3003",
            type = "walking",
            startEpochMs = start,
            endEpochMs = end,
            durationMinutes = 30,
            distanceMeters = 2500.0,
            activeCalories = 120.0,
            avgHeartRate = 105,
            maxHeartRate = 120,
            isDeleted = false,
            source = "garmin_api",
        )
        val hcDeleted = ExerciseSession(
            id = "hc-4004",
            type = "79",
            startEpochMs = start,
            endEpochMs = end,
            durationMinutes = 30,
            distanceMeters = null,
            activeCalories = null,
            avgHeartRate = null,
            maxHeartRate = null,
            isDeleted = true,
            source = "health_connect",
        )

        val merged = SessionDeduplicator.mergeExerciseSessions(listOf(garminActive, hcDeleted))

        assertEquals(1, merged.sessions.size)
        assertTrue(merged.sessions.single().isDeleted)
        assertEquals(setOf("garmin-3003"), merged.duplicateIds)
    }

    @Test
    fun `non-deleted cross-source exercises merge metrics and keep Garmin priority`() {
        val start = 1_780_000_000_000L
        val end = start + 35L * 60_000L
        val garmin = ExerciseSession(
            id = "garmin-5005",
            type = "running",
            name = "Tempo Run",
            startEpochMs = start,
            endEpochMs = end,
            durationMinutes = 35,
            distanceMeters = 7000.0,
            activeCalories = 450.0,
            avgHeartRate = 160,
            maxHeartRate = 180,
            isDeleted = false,
            source = "garmin_api",
        )
        val hc = ExerciseSession(
            id = "hc-6006",
            type = "56",
            startEpochMs = start + 5_000L,
            endEpochMs = end + 5_000L,
            durationMinutes = 35,
            distanceMeters = null,
            activeCalories = null,
            avgHeartRate = null,
            maxHeartRate = null,
            isDeleted = false,
            source = "health_connect",
        )

        val merged = SessionDeduplicator.mergeExerciseSessions(listOf(hc, garmin))
        assertEquals(1, merged.sessions.size)
        val survivor = merged.sessions.single()
        assertFalse(survivor.isDeleted)
        assertEquals("garmin-5005", survivor.id)
        assertEquals(7000.0, survivor.distanceMeters ?: 0.0, 0.01)
    }

    @Test
    fun `deleted sleep session tombstone propagates across overlapping cluster`() {
        val start = 1_780_000_000_000L
        val end = start + 450L * 60_000L
        val deleted = SleepSession(
            id = "garmin-sleep-1",
            startEpochMs = start,
            endEpochMs = end,
            totalMinutes = 450,
            deepMinutes = 90,
            lightMinutes = 260,
            remMinutes = 100,
            awakeMinutes = 15,
            isDeleted = true,
            source = "garmin_api",
        )
        val incoming = deleted.copy(id = "hc-sleep-1", isDeleted = false, source = "health_connect")

        val merged = SessionDeduplicator.mergeSleepSessions(listOf(deleted, incoming))
        assertEquals(1, merged.sessions.size)
        assertTrue(merged.sessions.single().isDeleted)
    }
}
