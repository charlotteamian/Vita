package com.vita.healthtracker.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vita.healthtracker.R
import com.vita.healthtracker.data.DataResetManager
import com.vita.healthtracker.data.ai.AiApiPresets
import com.vita.healthtracker.data.ai.DirectApiInsightProvider
import com.vita.healthtracker.data.backup.BackupImportResult
import com.vita.healthtracker.data.backup.BackupManager
import com.vita.healthtracker.data.healthconnect.HealthConnectManager
import com.vita.healthtracker.data.prefs.SettingsPreferences
import com.vita.healthtracker.data.prefs.ThemeMode
import com.vita.healthtracker.data.prefs.UnitSystem
import com.vita.healthtracker.data.reminder.ReminderScheduler
import com.vita.healthtracker.data.repository.CycleRepository
import com.vita.healthtracker.data.repository.HealthRepository
import com.vita.healthtracker.data.sensor.StepSensorManager
import com.vita.healthtracker.data.update.AppUpdateManager
import com.vita.healthtracker.data.weather.WeatherSyncManager
import com.vita.healthtracker.domain.HomeMetric
import java.time.DayOfWeek
import java.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface SettingsMessage {
    data class Res(@StringRes val resId: Int, val args: List<Any> = emptyList()) : SettingsMessage
    data class Raw(val text: String) : SettingsMessage
}

data class SettingsUiState(
    val availability: HealthConnectManager.Availability = HealthConnectManager.Availability.NotSupported,
    val grantedCount: Int = 0,
    val totalPermissions: Int = HealthConnectManager.ALL_PERMISSIONS.size,
    val message: SettingsMessage? = null,
    val busy: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
    val homeMetrics: Set<String> = HomeMetric.DEFAULT_KEYS,
    val cycleTrackingEnabled: Boolean = true,
    val hideShortNightWalks: Boolean = false,
    val privacyScreenEnabled: Boolean = false,
    val dailyStepGoal: Int = SettingsPreferences.DEFAULT_DAILY_STEP_GOAL,
    val dailyActiveCalorieGoal: Int = SettingsPreferences.DEFAULT_DAILY_ACTIVE_CALORIE_GOAL,
    val dailyExerciseMinutesGoal: Int = SettingsPreferences.DEFAULT_DAILY_EXERCISE_MINUTES_GOAL,
    val strideLengthMeters: Float = SettingsPreferences.DEFAULT_STRIDE_LENGTH_METERS,
    val phoneStepSensorAvailable: Boolean = false,
    val phoneStepSensorRunning: Boolean = false,
    val aiApiPreset: String = SettingsPreferences.DEFAULT_AI_PRESET,
    val aiApiBaseUrl: String = "",
    val aiApiKey: String = "",
    val aiApiModel: String = "",
    val aiApiTesting: Boolean = false,
    val aiApiTestResult: String? = null,
    val aiApiTestSuccess: Boolean = false,
    val weatherAutoEnabled: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderTimes: List<LocalTime> = emptyList(),
    val pendingEncryptedImportUri: Uri? = null,
    @StringRes val importPassphraseErrorRes: Int? = null,
    val clearingAllData: Boolean = false,
)

class SettingsViewModel(
    val healthConnect: HealthConnectManager,
    @Suppress("UNUSED_PARAMETER") private val healthRepo: HealthRepository,
    @Suppress("UNUSED_PARAMETER") private val cycleRepo: CycleRepository,
    private val backupManager: BackupManager,
    private val prefs: SettingsPreferences,
    private val stepSensorManager: StepSensorManager,
    private val weatherSyncManager: WeatherSyncManager,
    private val reminderScheduler: ReminderScheduler,
    private val directApiProvider: DirectApiInsightProvider,
    private val appUpdateManager: AppUpdateManager,
    private val dataResetManager: DataResetManager,
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()
    val updateState = appUpdateManager.state

    fun checkForAppUpdate() = appUpdateManager.checkForUpdate()
    fun downloadAppUpdate() = appUpdateManager.downloadUpdate()
    fun installVerifiedApk(activityContext: Context? = null) = appUpdateManager.installVerifiedApk(activityContext)
    fun reportUpdateInstallerUnavailable() = appUpdateManager.reportInstallerUnavailable()

    init {
        refreshStatus()
        refreshPhoneDataSource()
        viewModelScope.launch {
            prefs.themeMode.collect { mode -> _state.update { it.copy(themeMode = mode) } }
        }
        viewModelScope.launch {
            prefs.unitSystem.collect { system -> _state.update { it.copy(unitSystem = system) } }
        }
        viewModelScope.launch {
            prefs.weekStartDay.collect { day -> _state.update { it.copy(weekStartDay = day) } }
        }
        viewModelScope.launch {
            prefs.homeMetrics.collect { metrics -> _state.update { it.copy(homeMetrics = metrics) } }
        }
        viewModelScope.launch {
            prefs.cycleTrackingEnabled.collect { enabled ->
                _state.update { it.copy(cycleTrackingEnabled = enabled) }
                refreshStatus(includeMenstruationOverride = enabled)
            }
        }
        viewModelScope.launch {
            prefs.hideShortNightWalks.collect { hide -> _state.update { it.copy(hideShortNightWalks = hide) } }
        }
        viewModelScope.launch {
            prefs.privacyScreenEnabled.collect { enabled -> _state.update { it.copy(privacyScreenEnabled = enabled) } }
        }
        viewModelScope.launch {
            prefs.dailyStepGoal.collect { goal -> _state.update { it.copy(dailyStepGoal = goal) } }
        }
        viewModelScope.launch {
            prefs.dailyActiveCalorieGoal.collect { goal -> _state.update { it.copy(dailyActiveCalorieGoal = goal) } }
        }
        viewModelScope.launch {
            prefs.dailyExerciseMinutesGoal.collect { goal -> _state.update { it.copy(dailyExerciseMinutesGoal = goal) } }
        }
        viewModelScope.launch {
            prefs.strideLengthMeters.collect { meters -> _state.update { it.copy(strideLengthMeters = meters) } }
        }
        viewModelScope.launch {
            prefs.aiApiPreset.collect { id -> _state.update { it.copy(aiApiPreset = id) } }
        }
        viewModelScope.launch {
            prefs.aiApiBaseUrl.collect { url -> _state.update { it.copy(aiApiBaseUrl = url) } }
        }
        viewModelScope.launch {
            prefs.activeAiApiKey.collect { key -> _state.update { it.copy(aiApiKey = key) } }
        }
        viewModelScope.launch {
            prefs.aiApiModel.collect { model -> _state.update { it.copy(aiApiModel = model) } }
        }
        viewModelScope.launch {
            prefs.weatherAutoEnabled.collect { on -> _state.update { it.copy(weatherAutoEnabled = on) } }
        }
        viewModelScope.launch {
            prefs.reminderEnabled.collect { on -> _state.update { it.copy(reminderEnabled = on) } }
        }
        viewModelScope.launch {
            prefs.reminderTimes.collect { times -> _state.update { it.copy(reminderTimes = times) } }
        }
    }

    // ─── Appearance, Units & General Preferences ─────────────

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setUnitSystem(system: UnitSystem) {
        viewModelScope.launch { prefs.setUnitSystem(system) }
    }

    fun setWeekStartDay(day: DayOfWeek) {
        viewModelScope.launch { prefs.setWeekStartDay(day) }
    }

    fun setCycleTrackingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setCycleTrackingEnabled(enabled)
        }
    }

    fun setHideShortNightWalks(hide: Boolean) {
        viewModelScope.launch { prefs.setHideShortNightWalks(hide) }
    }

    fun setPrivacyScreenEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setPrivacyScreenEnabled(enabled) }
    }

    // ─── Daily Goals & Stride Calibration ────────────────────

    fun setDailyStepGoal(goal: Int) {
        viewModelScope.launch {
            prefs.setDailyStepGoal(goal)
            showResMessage(R.string.settings_goal_saved)
        }
    }

    fun setDailyActiveCalorieGoal(goal: Int) {
        viewModelScope.launch {
            prefs.setDailyActiveCalorieGoal(goal)
            showResMessage(R.string.settings_goal_saved)
        }
    }

    fun setDailyExerciseMinutesGoal(goal: Int) {
        viewModelScope.launch {
            prefs.setDailyExerciseMinutesGoal(goal)
            showResMessage(R.string.settings_goal_saved)
        }
    }

    fun setStrideLengthMeters(meters: Float) {
        viewModelScope.launch {
            prefs.setStrideLengthMeters(meters)
            showResMessage(R.string.settings_goal_saved)
        }
    }

    // ─── Weather & Mood Check-in Reminders ───────────────────

    fun setWeatherAutoEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setWeatherAutoEnabled(enabled)
            if (enabled) weatherSyncManager.refreshIfEnabled()
        }
    }

    fun setReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setReminderEnabled(enabled)
            reminderScheduler.reschedule()
        }
    }

    fun addReminderTime(time: LocalTime) {
        viewModelScope.launch {
            val normalized = LocalTime.of(time.hour, time.minute)
            val current = _state.value.reminderTimes
            if (normalized in current) {
                showResMessage(R.string.settings_reminder_time_exists)
                return@launch
            }
            prefs.setReminderTimes((current + normalized).sorted())
            reminderScheduler.reschedule()
        }
    }

    fun removeReminderTime(time: LocalTime) {
        viewModelScope.launch {
            val current = _state.value.reminderTimes
            val next = current.filterNot { it.hour == time.hour && it.minute == time.minute }
            if (next.isEmpty()) {
                showResMessage(R.string.settings_reminder_keep_one)
                return@launch
            }
            prefs.setReminderTimes(next.sorted())
            reminderScheduler.reschedule()
        }
    }

    // ─── AI Direct HTTPS API (Per-Preset Encrypted Keys) ─────

    fun setAiApiPreset(id: String) {
        viewModelScope.launch {
            prefs.setAiApiPreset(id)
            prefs.setAiApiBaseUrl("")
            prefs.setAiApiModel("")
            _state.update { it.copy(aiApiTestResult = null, aiApiTestSuccess = false) }
        }
    }

    fun saveAiApiConfig(presetId: String, baseUrl: String, key: String, model: String) {
        val trimmedUrl = baseUrl.trim()
        if (trimmedUrl.isNotEmpty() && !DirectApiInsightProvider.isValidHttpsBaseUrl(trimmedUrl)) {
            showResMessage(R.string.settings_ai_https_error)
            return
        }
        viewModelScope.launch {
            prefs.setAiApiBaseUrl(trimmedUrl)
            prefs.setApiKeyForPreset(presetId, key)
            prefs.setAiApiModel(model)
            showResMessage(R.string.settings_ai_saved)
        }
    }

    fun saveAndTestAiApi(presetId: String, baseUrl: String, key: String, model: String) {
        if (_state.value.aiApiTesting) return
        val preset = AiApiPresets.byId(presetId)
        val trimmedUrl = baseUrl.trim()
        val effectiveUrl = trimmedUrl.ifEmpty { preset.baseUrl }
        if (effectiveUrl.isNotEmpty() && !DirectApiInsightProvider.isValidHttpsBaseUrl(effectiveUrl)) {
            showResMessage(R.string.settings_ai_https_error)
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(aiApiTesting = true, aiApiTestResult = null, aiApiTestSuccess = false) }
            prefs.setAiApiBaseUrl(trimmedUrl)
            prefs.setApiKeyForPreset(presetId, key)
            prefs.setAiApiModel(model)
            val outcome = runCatching { directApiProvider.testConnection() }
            _state.update {
                it.copy(
                    aiApiTesting = false,
                    aiApiTestSuccess = outcome.isSuccess,
                    aiApiTestResult = outcome.getOrElse { e -> e.message ?: "Connection failed" },
                )
            }
        }
    }

    // ─── Health Connect & Phone Step Sensor ──────────────────

    fun refreshStatus(includeMenstruationOverride: Boolean? = null) {
        viewModelScope.launch {
            val includeMenstruation = includeMenstruationOverride ?: _state.value.cycleTrackingEnabled
            val avail = healthConnect.availability
            val target = healthConnect.allPermissions(includeMenstruation)
            val granted = healthConnect.grantedPermissions().count { it in target }
            _state.update {
                it.copy(
                    availability = avail,
                    grantedCount = granted,
                    totalPermissions = target.size,
                )
            }
        }
    }

    fun installHealthConnect(): Intent = healthConnect.installHealthConnectIntent()

    fun systemPermissionSettingsIntent(packageName: String): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }

    fun refreshPhoneDataSource() {
        _state.update {
            it.copy(
                phoneStepSensorAvailable = stepSensorManager.isAvailable,
                phoneStepSensorRunning = stepSensorManager.isListening,
            )
        }
    }

    fun startPhoneStepSensor() {
        val ok = stepSensorManager.startListening()
        _state.update {
            it.copy(
                phoneStepSensorAvailable = stepSensorManager.isAvailable,
                phoneStepSensorRunning = stepSensorManager.isListening,
                message = SettingsMessage.Res(
                    when {
                        ok -> R.string.settings_phone_sensor_started
                        !stepSensorManager.isAvailable -> R.string.settings_phone_sensor_unavailable
                        else -> R.string.settings_phone_sensor_perm_required
                    }
                ),
            )
        }
    }

    fun stopPhoneStepSensor() {
        stepSensorManager.stopListening()
        _state.update {
            it.copy(
                phoneStepSensorAvailable = stepSensorManager.isAvailable,
                phoneStepSensorRunning = stepSensorManager.isListening,
                message = SettingsMessage.Res(R.string.settings_phone_sensor_stopped),
            )
        }
    }

    fun reportPermissionResult(grantedAll: Boolean, grantedAny: Boolean) {
        refreshStatus()
        showResMessage(
            when {
                grantedAll -> R.string.settings_hc_perm_all
                grantedAny -> R.string.settings_hc_perm_partial
                else -> R.string.settings_hc_perm_denied
            }
        )
    }

    // ─── Encrypted & Plaintext JSON Backup ───────────────────

    fun exportTo(uri: Uri, passphrase: String?) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null) }
            val encrypted = !passphrase.isNullOrEmpty()
            val ok = backupManager.exportToUri(uri, passphrase)
            _state.update {
                it.copy(
                    busy = false,
                    message = SettingsMessage.Res(
                        when {
                            ok && encrypted -> R.string.settings_backup_export_encrypted_ok
                            ok -> R.string.settings_backup_export_plain_ok
                            else -> R.string.settings_backup_export_failed
                        }
                    ),
                )
            }
        }
    }

    fun onImportUriSelected(uri: Uri) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null, importPassphraseErrorRes = null) }
            val isEncrypted = backupManager.isEncryptedBackup(uri)
            if (isEncrypted) {
                _state.update {
                    it.copy(
                        busy = false,
                        pendingEncryptedImportUri = uri,
                        importPassphraseErrorRes = null,
                    )
                }
            } else {
                importInternal(uri, passphrase = null)
            }
        }
    }

    fun submitEncryptedImportPassphrase(passphrase: String) {
        val uri = _state.value.pendingEncryptedImportUri ?: return
        if (_state.value.busy) return
        if (passphrase.isEmpty()) {
            _state.update { it.copy(importPassphraseErrorRes = R.string.settings_backup_passphrase_empty) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(busy = true, importPassphraseErrorRes = null) }
            importInternal(uri, passphrase)
        }
    }

    fun cancelEncryptedImport() {
        _state.update { it.copy(pendingEncryptedImportUri = null, importPassphraseErrorRes = null) }
    }

    private suspend fun importInternal(uri: Uri, passphrase: String?) {
        when (val result = backupManager.importFromUriDetailed(uri, passphrase)) {
            is BackupImportResult.Success -> {
                _state.update {
                    it.copy(
                        busy = false,
                        pendingEncryptedImportUri = null,
                        importPassphraseErrorRes = null,
                        message = SettingsMessage.Res(
                            R.string.settings_backup_import_ok,
                            listOf(result.envelope.totalRows),
                        ),
                    )
                }
            }
            BackupImportResult.PassphraseRequired -> {
                _state.update {
                    it.copy(
                        busy = false,
                        pendingEncryptedImportUri = uri,
                        importPassphraseErrorRes = R.string.settings_backup_passphrase_required,
                    )
                }
            }
            BackupImportResult.WrongPassphrase -> {
                _state.update {
                    it.copy(
                        busy = false,
                        pendingEncryptedImportUri = uri,
                        importPassphraseErrorRes = R.string.settings_backup_passphrase_wrong,
                    )
                }
            }
            BackupImportResult.FileTooLarge -> {
                _state.update {
                    it.copy(
                        busy = false,
                        pendingEncryptedImportUri = null,
                        importPassphraseErrorRes = null,
                        message = SettingsMessage.Res(R.string.settings_backup_import_too_large),
                    )
                }
            }
            BackupImportResult.InvalidFormat -> {
                _state.update {
                    it.copy(
                        busy = false,
                        pendingEncryptedImportUri = null,
                        importPassphraseErrorRes = null,
                        message = SettingsMessage.Res(R.string.settings_backup_import_invalid),
                    )
                }
            }
            is BackupImportResult.IoError -> {
                _state.update {
                    it.copy(
                        busy = false,
                        pendingEncryptedImportUri = null,
                        importPassphraseErrorRes = null,
                        message = SettingsMessage.Res(R.string.settings_backup_import_io_error),
                    )
                }
            }
        }
    }

    // ─── Home Metrics & Full Data Reset ──────────────────────

    fun setHomeMetricEnabled(key: String, enabled: Boolean) {
        viewModelScope.launch {
            val cur = _state.value.homeMetrics.toMutableSet()
            if (enabled) cur.add(key) else cur.remove(key)
            if (cur.isEmpty()) {
                showResMessage(R.string.settings_home_metrics_keep_one)
                return@launch
            }
            prefs.setHomeMetrics(cur)
        }
    }

    fun clearAllUserData(onCompleted: () -> Unit) {
        if (_state.value.clearingAllData || _state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(clearingAllData = true, busy = true) }
            runCatching { dataResetManager.clearAllUserData() }
            refreshPhoneDataSource()
            refreshStatus()
            _state.update {
                it.copy(
                    clearingAllData = false,
                    busy = false,
                    aiApiTestResult = null,
                    aiApiTestSuccess = false,
                )
            }
            onCompleted()
        }
    }

    fun showResMessage(@StringRes resId: Int, vararg args: Any) {
        _state.update { it.copy(message = SettingsMessage.Res(resId, args.toList())) }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }
}
