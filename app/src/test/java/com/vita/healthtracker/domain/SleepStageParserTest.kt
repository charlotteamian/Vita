package com.vita.healthtracker.domain

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepStageParserTest {

    @Test
    fun `parses ISO Z timestamps cleanly`() {
        val payload = """
            {
              "sleepLevels": [
                {"startGMT": "2026-06-07T14:00:00Z", "endGMT": "2026-06-07T14:30:00Z", "activityLevel": 1.0},
                {"startGMT": "2026-06-07T14:30:00.000Z", "endGMT": "2026-06-07T15:15:00.000Z", "activityLevel": 0.0},
                {"startGMT": "2026-06-07T15:15:00Z", "endGMT": "2026-06-07T15:45:00Z", "activityLevel": 2.0},
                {"startGMT": "2026-06-07T15:45:00Z", "endGMT": "2026-06-07T15:50:00Z", "activityLevel": 3.0}
              ]
            }
        """.trimIndent()

        val segments = SleepStageParser.parse(payload)

        assertEquals(4, segments.size)
        assertEquals(SleepStage.LIGHT, segments[0].stage)
        assertEquals(Instant.parse("2026-06-07T14:00:00Z").toEpochMilli(), segments[0].startEpochMs)
        assertEquals(SleepStage.DEEP, segments[1].stage)
        assertEquals(Instant.parse("2026-06-07T14:30:00Z").toEpochMilli(), segments[1].startEpochMs)
        assertEquals(SleepStage.REM, segments[2].stage)
        assertEquals(SleepStage.AWAKE, segments[3].stage)
        assertEquals(Instant.parse("2026-06-07T15:50:00Z").toEpochMilli(), segments[3].endEpochMs)
    }

    @Test
    fun `parses standard Garmin fractional GMT format and merges adjacent identical stages`() {
        val payload = """
            {
              "sleepLevels": [
                {"startGMT": "2026-06-07T14:00:00.0", "endGMT": "2026-06-07T14:20:00.0", "activityLevel": 1.0},
                {"startGMT": "2026-06-07T14:20:00.0", "endGMT": "2026-06-07T14:50:00.0", "activityLevel": 1.0},
                {"startGMT": "2026-06-07T14:50:00", "endGMT": "2026-06-07T15:10:00", "activityLevel": 0.0}
              ]
            }
        """.trimIndent()

        val segments = SleepStageParser.parse(payload)

        assertEquals(2, segments.size)
        assertEquals(SleepStage.LIGHT, segments[0].stage)
        assertEquals(Instant.parse("2026-06-07T14:00:00Z").toEpochMilli(), segments[0].startEpochMs)
        assertEquals(Instant.parse("2026-06-07T14:50:00Z").toEpochMilli(), segments[0].endEpochMs)
        assertEquals(SleepStage.DEEP, segments[1].stage)
    }

    @Test
    fun `invalid json or missing sleepLevels returns empty list`() {
        assertTrue(SleepStageParser.parse("not-json").isEmpty())
        assertTrue(SleepStageParser.parse("{}").isEmpty())
    }
}
