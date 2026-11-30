package com.vita.healthtracker.data.garmin

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GarminDataFetcherLogicTest {

    @Test
    fun `parseGarminTime supports numeric epoch millis and seconds and respects local zone fallback`() {
        assertEquals(1_716_540_000_000L, GarminDataFetcher.parseGarminTime("1716540000000"))
        assertEquals(1_716_540_000_000L, GarminDataFetcher.parseGarminTime("1716540000"))

        val shanghai = ZoneId.of("Asia/Shanghai")
        val utcMs = GarminDataFetcher.parseGarminTime("2026-06-07 08:00:00", isLocalTime = false, zone = shanghai)
        val localMs = GarminDataFetcher.parseGarminTime("2026-06-07 08:00:00", isLocalTime = true, zone = shanghai)

        assertEquals(
            LocalDateTime.of(2026, 6, 7, 8, 0, 0).toInstant(ZoneOffset.UTC).toEpochMilli(),
            utcMs,
        )
        assertEquals(
            LocalDateTime.of(2026, 6, 7, 8, 0, 0).atZone(shanghai).toInstant().toEpochMilli(),
            localMs,
        )
        assertEquals(8L * 3600L * 1000L, (utcMs!! - localMs!!))
    }

    @Test
    fun `encodePathSegment safely encodes spaces slashes and special chars in displayName`() {
        assertEquals("john%20doe", GarminDataFetcher.encodePathSegment("john doe"))
        assertEquals("user%2Fname%3F1", GarminDataFetcher.encodePathSegment("user/name?1"))
    }

    @Test
    fun `runCatchingGarminNonFatal rethrows CancellationException and 401 403 429 while swallowing other errors`() {
        assertThrows(CancellationException::class.java) {
            runCatchingGarminNonFatal { throw CancellationException("cancelled") }
        }
        for (fatalCode in listOf(401, 403, 429)) {
            val thrown = assertThrows(GarminApiException::class.java) {
                runCatchingGarminNonFatal { throw GarminApiException(fatalCode, "fatal") }
            }
            assertEquals(fatalCode, thrown.code)
        }

        // Non-fatal 500 or generic runtime error returns null
        assertNull(runCatchingGarminNonFatal { throw GarminApiException(500, "server error") })
        assertNull(runCatchingGarminNonFatal { throw IllegalStateException("parse error") })
    }

    @Test
    fun `GarminDailySummary treats null restingHeartRate as no signal when other metrics are zero`() {
        val empty = GarminDailySummary(
            totalSteps = 0,
            totalDistanceMeters = 0.0,
            activeKilocalories = 0,
            totalKilocalories = 1450,
            activeMinutes = 0,
            averageHeartRate = null,
            restingHeartRate = null,
            floorsAscended = 0.0,
        )
        assertFalse(empty.hasData)

        val withRhr = empty.copy(restingHeartRate = 58)
        assertTrue(withRhr.hasData)
    }
}
