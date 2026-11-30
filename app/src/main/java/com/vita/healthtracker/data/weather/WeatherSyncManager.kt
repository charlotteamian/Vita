package com.vita.healthtracker.data.weather

import com.vita.healthtracker.data.local.entity.WeatherEntry
import com.vita.healthtracker.data.location.LocationProvider
import com.vita.healthtracker.data.prefs.SettingsPreferences
import com.vita.healthtracker.data.repository.WeatherRepository
import com.vita.healthtracker.domain.WeatherCodeMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Coordinates best-effort automatic weather sync on the application scope.
 * Only runs when the user explicitly enabled auto weather and granted coarse location permission.
 */
class WeatherSyncManager(
    private val scope: CoroutineScope,
    private val locationProvider: LocationProvider,
    private val client: OpenMeteoClient,
    private val weatherRepo: WeatherRepository,
    private val prefs: SettingsPreferences,
) {
    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }

    fun refreshIfEnabled() {
        scope.launch(exceptionHandler) {
            runCatching {
                if (!prefs.weatherAutoEnabled.first()) return@runCatching
                val location = locationProvider.lastKnown() ?: return@runCatching
                val daily = client.recentDaily(location.first, location.second, pastDays = 7)
                if (daily.isEmpty()) return@runCatching
                val now = System.currentTimeMillis()
                val entries = daily.mapNotNull { day ->
                    val weatherId = WeatherCodeMapper.toWeatherId(day.code) ?: return@mapNotNull null
                    WeatherEntry(
                        date = day.date,
                        weatherId = weatherId,
                        source = "auto",
                        tempMaxC = day.tMax,
                        tempMinC = day.tMin,
                        weatherCode = day.code,
                        updatedAtEpochMs = now,
                    )
                }
                weatherRepo.upsertAuto(entries)
            }.onFailure { error ->
                if (error is CancellationException) throw error
            }
        }
    }
}
