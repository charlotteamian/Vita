package com.vita.healthtracker.ui.components

import com.vita.healthtracker.data.prefs.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UnitFormatterTest {

    @Test
    fun `distance formats accurately in metric and imperial`() {
        assertEquals("5.00 km", UnitFormatter.formatDistance(5000.0, UnitSystem.METRIC))
        assertEquals("3.11 mi", UnitFormatter.formatDistance(5000.0, UnitSystem.IMPERIAL))
        assertEquals("1.0 mi", UnitFormatter.formatDistance(1609.344, UnitSystem.IMPERIAL, decimals = 1))
        assertEquals("km", UnitFormatter.distanceUnit(UnitSystem.METRIC))
        assertEquals("mi", UnitFormatter.distanceUnit(UnitSystem.IMPERIAL))
        assertEquals("1,000", UnitFormatter.formatDistanceCompact(1_000_000.0, UnitSystem.METRIC))
        assertEquals("621", UnitFormatter.formatDistanceCompact(1_000_000.0, UnitSystem.IMPERIAL))
    }

    @Test
    fun `weight formats accurately in metric and imperial`() {
        assertEquals("60.0 kg", UnitFormatter.formatWeight(60.0, UnitSystem.METRIC))
        assertEquals("132.3 lb", UnitFormatter.formatWeight(60.0, UnitSystem.IMPERIAL))
        assertEquals("60.0", UnitFormatter.formatWeightValue(60.0, UnitSystem.METRIC))
        assertEquals("132.3", UnitFormatter.formatWeightValue(60.0, UnitSystem.IMPERIAL))
        assertEquals("kg", UnitFormatter.weightUnit(UnitSystem.METRIC))
        assertEquals("lb", UnitFormatter.weightUnit(UnitSystem.IMPERIAL))
    }

    @Test
    fun `speed and pace convert accurately and handle edge values`() {
        // 3.3333... m/s = 12.0 km/h = 5:00 min/km ≈ 8:03 min/mi
        val speed = 1000.0 / 300.0
        assertEquals("12.0 km/h", UnitFormatter.formatSpeed(speed, UnitSystem.METRIC))
        assertEquals("7.5 mph", UnitFormatter.formatSpeed(speed, UnitSystem.IMPERIAL))
        assertEquals("5:00 min/km", UnitFormatter.formatPace(speed, UnitSystem.METRIC))
        assertEquals("8:03 min/mi", UnitFormatter.formatPace(speed, UnitSystem.IMPERIAL))

        // Rounding across minute boundary (59.7s -> 1:00)
        assertEquals("1:00 min/km", UnitFormatter.formatPace(1000.0 / 59.7, UnitSystem.METRIC))

        // Invalid speeds return null
        assertNull(UnitFormatter.formatPace(0.0, UnitSystem.METRIC))
        assertNull(UnitFormatter.formatPace(-2.0, UnitSystem.IMPERIAL))
        assertNull(UnitFormatter.formatPace(Double.NaN, UnitSystem.METRIC))
        assertNull(UnitFormatter.formatPace(Double.POSITIVE_INFINITY, UnitSystem.IMPERIAL))
    }

    @Test
    fun `elevation converts meters to feet cleanly`() {
        assertEquals("100 m", UnitFormatter.formatElevation(100.0, UnitSystem.METRIC))
        assertEquals("328 ft", UnitFormatter.formatElevation(100.0, UnitSystem.IMPERIAL))
        assertEquals("1.00 m", UnitFormatter.formatElevation(1.0, UnitSystem.METRIC, decimals = 2))
        assertEquals("3.28 ft", UnitFormatter.formatElevation(1.0, UnitSystem.IMPERIAL, decimals = 2))
    }

    @Test
    fun `non finite inputs fall back safely to zero`() {
        assertEquals("0.00 km", UnitFormatter.formatDistance(Double.NaN, UnitSystem.METRIC))
        assertEquals("0.0 lb", UnitFormatter.formatWeight(Double.POSITIVE_INFINITY, UnitSystem.IMPERIAL))
        assertEquals("0 ft", UnitFormatter.formatElevation(Double.NEGATIVE_INFINITY, UnitSystem.IMPERIAL))
    }
}
