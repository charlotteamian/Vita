package com.vita.healthtracker.data.weather

import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenMeteoClientTest {

    @Test
    fun `forecast url rounds coordinates to coarse 0_1 degree precision using Locale US`() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.FRANCE)
            val url = OpenMeteoClient.buildForecastUrl(lat = 37.774929, lon = -122.419418, pastDays = 7)
            assertTrue("Expected coarse latitude=37.8 in $url", url.contains("latitude=37.8&"))
            assertTrue("Expected coarse longitude=-122.4 in $url", url.contains("longitude=-122.4&"))
            assertTrue("Expected past_days=7 in $url", url.contains("past_days=7"))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
