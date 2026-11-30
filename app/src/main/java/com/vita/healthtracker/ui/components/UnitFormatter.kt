package com.vita.healthtracker.ui.components

import com.vita.healthtracker.data.prefs.UnitSystem
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure unit conversion and formatting helper for Metric (km, kg, min/km, m)
 * and Imperial (mi, lb, min/mi, ft) display across Vita screens.
 */
object UnitFormatter {
    const val METERS_PER_KM = 1000.0
    const val METERS_PER_MILE = 1609.344
    const val POUNDS_PER_KG = 2.20462262185
    const val FEET_PER_METER = 3.28083989501
    const val MPS_TO_KMH = 3.6
    const val MPS_TO_MPH = 2.23693629205

    fun distanceValue(meters: Double, unitSystem: UnitSystem): Double {
        if (!meters.isFinite()) return 0.0
        return when (unitSystem) {
            UnitSystem.METRIC -> meters / METERS_PER_KM
            UnitSystem.IMPERIAL -> meters / METERS_PER_MILE
        }
    }

    fun distanceUnit(unitSystem: UnitSystem): String = when (unitSystem) {
        UnitSystem.METRIC -> "km"
        UnitSystem.IMPERIAL -> "mi"
    }

    fun formatDistanceValue(meters: Double, unitSystem: UnitSystem, decimals: Int = 2): String {
        val converted = distanceValue(meters, unitSystem)
        return String.format(Locale.US, "%.${decimals.coerceAtLeast(0)}f", converted)
    }

    fun formatDistanceCompact(meters: Double, unitSystem: UnitSystem): String {
        val converted = distanceValue(meters, unitSystem)
        return String.format(Locale.US, "%,.0f", converted)
    }

    fun formatDistance(meters: Double, unitSystem: UnitSystem, decimals: Int = 2): String =
        "${formatDistanceValue(meters, unitSystem, decimals)} ${distanceUnit(unitSystem)}"

    fun weightValue(kg: Double, unitSystem: UnitSystem): Double {
        if (!kg.isFinite()) return 0.0
        return when (unitSystem) {
            UnitSystem.METRIC -> kg
            UnitSystem.IMPERIAL -> kg * POUNDS_PER_KG
        }
    }

    fun weightUnit(unitSystem: UnitSystem): String = when (unitSystem) {
        UnitSystem.METRIC -> "kg"
        UnitSystem.IMPERIAL -> "lb"
    }

    fun formatWeightValue(kg: Double, unitSystem: UnitSystem, decimals: Int = 1): String {
        val converted = weightValue(kg, unitSystem)
        return String.format(Locale.US, "%.${decimals.coerceAtLeast(0)}f", converted)
    }

    fun formatWeight(kg: Double, unitSystem: UnitSystem, decimals: Int = 1): String =
        "${formatWeightValue(kg, unitSystem, decimals)} ${weightUnit(unitSystem)}"

    fun speedValue(metersPerSecond: Double, unitSystem: UnitSystem): Double {
        if (!metersPerSecond.isFinite()) return 0.0
        return when (unitSystem) {
            UnitSystem.METRIC -> metersPerSecond * MPS_TO_KMH
            UnitSystem.IMPERIAL -> metersPerSecond * MPS_TO_MPH
        }
    }

    fun speedUnit(unitSystem: UnitSystem): String = when (unitSystem) {
        UnitSystem.METRIC -> "km/h"
        UnitSystem.IMPERIAL -> "mph"
    }

    fun formatSpeed(metersPerSecond: Double, unitSystem: UnitSystem, decimals: Int = 1): String =
        String.format(Locale.US, "%.${decimals.coerceAtLeast(0)}f %s", speedValue(metersPerSecond, unitSystem), speedUnit(unitSystem))

    fun paceUnit(unitSystem: UnitSystem): String = when (unitSystem) {
        UnitSystem.METRIC -> "min/km"
        UnitSystem.IMPERIAL -> "min/mi"
    }

    /** Formats running/walking pace from meters/second as "M:SS min/km" or "M:SS min/mi". */
    fun formatPace(metersPerSecond: Double, unitSystem: UnitSystem): String? {
        if (!metersPerSecond.isFinite() || metersPerSecond <= 0.0) return null
        val metersPerUnit = when (unitSystem) {
            UnitSystem.METRIC -> METERS_PER_KM
            UnitSystem.IMPERIAL -> METERS_PER_MILE
        }
        val totalSeconds = (metersPerUnit / metersPerSecond).roundToInt().coerceAtLeast(1)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.US, "%d:%02d %s", minutes, seconds, paceUnit(unitSystem))
    }

    fun elevationValue(meters: Double, unitSystem: UnitSystem): Double {
        if (!meters.isFinite()) return 0.0
        return when (unitSystem) {
            UnitSystem.METRIC -> meters
            UnitSystem.IMPERIAL -> meters * FEET_PER_METER
        }
    }

    fun elevationUnit(unitSystem: UnitSystem): String = when (unitSystem) {
        UnitSystem.METRIC -> "m"
        UnitSystem.IMPERIAL -> "ft"
    }

    fun formatElevation(meters: Double, unitSystem: UnitSystem, decimals: Int = 0): String =
        String.format(Locale.US, "%.${decimals.coerceAtLeast(0)}f %s", elevationValue(meters, unitSystem), elevationUnit(unitSystem))
}
