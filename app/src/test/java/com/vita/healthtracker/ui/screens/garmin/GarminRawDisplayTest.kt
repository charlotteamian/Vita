package com.vita.healthtracker.ui.screens.garmin

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class GarminRawDisplayTest {

    @Test
    fun `prefers startTimeLocal over startTimeGMT when both are present`() {
        val fields = mapOf(
            "startTimeGMT" to "2026-05-01T00:30:00.0",
            "startTimeLocal" to "2026-05-01T09:15:00.0",
        )
        val hour = GarminRawDisplay.extractHourFromTimestampFields(
            lookup = { fields[it] },
            date = LocalDate.of(2026, 5, 1),
            zone = ZoneId.of("Asia/Shanghai"),
        )
        assertNotNull(hour)
        assertEquals(9.25, hour!!, 0.001)
    }

    @Test
    fun `converts GMT timestamps without Z suffix from UTC to local timezone`() {
        val gmtIso = mapOf("startTimeGMT" to "2026-05-01T00:30:00.0")
        val shanghaiHour = GarminRawDisplay.extractHourFromTimestampFields(
            lookup = { gmtIso[it] },
            date = LocalDate.of(2026, 5, 1),
            zone = ZoneId.of("Asia/Shanghai"),
        )
        assertNotNull(shanghaiHour)
        assertEquals(8.5, shanghaiHour!!, 0.001)

        val gmtSpace = mapOf("startGMT" to "2026-05-01 12:00:00")
        val nyHour = GarminRawDisplay.extractHourFromTimestampFields(
            lookup = { gmtSpace[it] },
            date = LocalDate.of(2026, 5, 1),
            zone = ZoneId.of("America/New_York"),
        )
        assertNotNull(nyHour)
        assertEquals(8.0, nyHour!!, 0.001)
    }
}
