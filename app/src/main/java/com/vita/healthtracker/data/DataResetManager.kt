package com.vita.healthtracker.data

import android.content.Context
import com.vita.healthtracker.data.garmin.GarminAuthClient
import com.vita.healthtracker.data.local.VitaDatabase
import com.vita.healthtracker.data.prefs.SettingsPreferences
import com.vita.healthtracker.data.sensor.StepSensorManager
import com.vita.healthtracker.data.update.AppUpdateManager
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Performs a complete local wipe of user data, credentials, preferences, step baselines,
 * and cached update APKs without uninstalling the app.
 */
class DataResetManager(
    context: Context,
    private val database: VitaDatabase,
    private val settingsPreferences: SettingsPreferences,
    private val stepSensorManager: StepSensorManager,
    private val garminAuthClient: GarminAuthClient,
) {
    private val appContext = context.applicationContext

    suspend fun clearAllUserData() = withContext(Dispatchers.IO) {
        runCatching { stepSensorManager.stopListening() }
        runCatching { stepSensorManager.resetBaseline() }

        GARMIN_DOMAINS.forEach { domain ->
            runCatching { garminAuthClient.logout(domain) }
        }

        database.clearAllTables()
        settingsPreferences.clearAll()

        runCatching {
            val updatesDir = File(appContext.cacheDir, AppUpdateManager.UPDATES_DIR_NAME)
            updatesDir.listFiles()?.forEach { file ->
                file.deleteRecursively()
            }
        }
    }

    companion object {
        private val GARMIN_DOMAINS = listOf("garmin.com", "garmin.cn")
    }
}
