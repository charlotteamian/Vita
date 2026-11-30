package com.vita.healthtracker.data.weather

import java.util.Locale
import kotlin.math.round
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Open-Meteo weather client (free, no API key or registration).
 * Rounds coordinates to 0.1 degree (~11 km coarse precision) before making any network request.
 */
class OpenMeteoClient(
    private val client: OkHttpClient = OkHttpClient(),
) {
    data class DailyWeather(
        val date: String,
        val code: Int,
        val tMax: Double?,
        val tMin: Double?,
    )

    suspend fun recentDaily(lat: Double, lon: Double, pastDays: Int): List<DailyWeather> =
        withContext(Dispatchers.IO) {
            val url = buildForecastUrl(lat, lon, pastDays)
            runCatching {
                client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList<DailyWeather>()
                    parse(resp.body?.string().orEmpty())
                }
            }.getOrDefault(emptyList())
        }

    private fun parse(json: String): List<DailyWeather> {
        if (json.isBlank()) return emptyList()
        val daily = JSONObject(json).optJSONObject("daily") ?: return emptyList()
        val times = daily.optJSONArray("time") ?: return emptyList()
        val codes = daily.optJSONArray("weather_code")
        val tMax = daily.optJSONArray("temperature_2m_max")
        val tMin = daily.optJSONArray("temperature_2m_min")
        return (0 until times.length()).mapNotNull { i ->
            val date = times.optString(i).takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val code = codes?.optInt(i, -1) ?: -1
            if (code < 0) return@mapNotNull null
            DailyWeather(
                date = date,
                code = code,
                tMax = tMax?.optDouble(i)?.takeIf { !it.isNaN() },
                tMin = tMin?.optDouble(i)?.takeIf { !it.isNaN() },
            )
        }
    }

    companion object {
        /**
         * Builds the Open-Meteo forecast URL using coarse 0.1-degree (~11 km) rounded coordinates
         * formatted strictly with [Locale.US].
         */
        internal fun buildForecastUrl(lat: Double, lon: Double, pastDays: Int): String {
            val coarseLat = roundToTenth(lat.coerceIn(-90.0, 90.0))
            val coarseLon = roundToTenth(lon.coerceIn(-180.0, 180.0))
            return String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.1f&longitude=%.1f" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                    "&past_days=%d&forecast_days=1&timezone=auto",
                coarseLat,
                coarseLon,
                pastDays.coerceIn(0, 92),
            )
        }

        private fun roundToTenth(value: Double): Double {
            val rounded = round(value * 10.0) / 10.0
            return if (rounded == 0.0) 0.0 else rounded
        }
    }
}
