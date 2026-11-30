package com.vita.healthtracker.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vita.healthtracker.domain.HomeMetric
import java.time.DayOfWeek
import java.time.LocalTime
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Process-wide DataStore for local non-secret user preferences. */
private val Context.vitaDataStore: DataStore<Preferences> by preferencesDataStore(name = "vita_settings")

enum class ThemeMode { DARK, LIGHT, SYSTEM }

enum class UnitSystem { METRIC, IMPERIAL }

/**
 * App-level user preferences persisted locally via DataStore, with sensitive secrets
 * (per-preset AI API keys) isolated and encrypted via [SecureSecretStore].
 */
class SettingsPreferences(
    context: Context,
    private val secretStore: SecureSecretStore = SecureSecretStore(context),
) {

    private val ds = context.applicationContext.vitaDataStore
    private val migrationMutex = Mutex()
    private val secretRevision = MutableStateFlow(0L)
    @Volatile private var legacyMigrationChecked = false

    // ─── Appearance & Units ──────────────────────────────────

    val themeMode: Flow<ThemeMode> = ds.data.map { prefs ->
        parseEnum(prefs[KEY_THEME_MODE], ThemeMode.DARK)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        ds.edit { it[KEY_THEME_MODE] = mode.name }
    }

    val unitSystem: Flow<UnitSystem> = ds.data.map { prefs ->
        parseEnum(prefs[KEY_UNIT_SYSTEM], UnitSystem.METRIC)
    }

    suspend fun setUnitSystem(system: UnitSystem) {
        ds.edit { it[KEY_UNIT_SYSTEM] = system.name }
    }

    // ─── Calendar, Dashboard & Feature Toggles ───────────────

    val weekStartDay: Flow<DayOfWeek> = ds.data.map { prefs ->
        when (prefs[KEY_WEEK_START]) {
            DayOfWeek.SUNDAY.name -> DayOfWeek.SUNDAY
            else -> DayOfWeek.MONDAY
        }
    }

    suspend fun setWeekStartDay(day: DayOfWeek) {
        ds.edit { it[KEY_WEEK_START] = day.name }
    }

    val homeMetrics: Flow<Set<String>> = ds.data.map { prefs ->
        prefs[KEY_HOME_METRICS] ?: HomeMetric.DEFAULT_KEYS
    }

    suspend fun setHomeMetrics(keys: Set<String>) {
        val safe = if (keys.isEmpty()) HomeMetric.DEFAULT_KEYS else keys
        ds.edit { it[KEY_HOME_METRICS] = safe }
    }

    /** Optional cycle tracking visibility & AI inclusion (defaults true for upgrade compatibility). */
    val cycleTrackingEnabled: Flow<Boolean> = ds.data.map { prefs ->
        prefs[KEY_CYCLE_TRACKING_ENABLED] ?: true
    }

    suspend fun setCycleTrackingEnabled(enabled: Boolean) {
        ds.edit { it[KEY_CYCLE_TRACKING_ENABLED] = enabled }
    }

    /** Optional filter to hide very short overnight walking sessions from exercise lists. */
    val hideShortNightWalks: Flow<Boolean> = ds.data.map { prefs ->
        prefs[KEY_HIDE_SHORT_NIGHT_WALKS] ?: false
    }

    suspend fun setHideShortNightWalks(hide: Boolean) {
        ds.edit { it[KEY_HIDE_SHORT_NIGHT_WALKS] = hide }
    }

    /** Optional app privacy screen (FLAG_SECURE / recents blur). */
    val privacyScreenEnabled: Flow<Boolean> = ds.data.map { prefs ->
        prefs[KEY_PRIVACY_SCREEN_ENABLED] ?: false
    }

    suspend fun setPrivacyScreenEnabled(enabled: Boolean) {
        ds.edit { it[KEY_PRIVACY_SCREEN_ENABLED] = enabled }
    }

    /** Explicit user acknowledgement before sending health summaries to a third-party AI API. */
    val aiConsentAccepted: Flow<Boolean> = ds.data.map { prefs ->
        prefs[KEY_AI_CONSENT_ACCEPTED] ?: false
    }

    suspend fun setAiConsentAccepted(accepted: Boolean) {
        ds.edit { it[KEY_AI_CONSENT_ACCEPTED] = accepted }
    }

    // ─── Daily Goals & Body Calibration ──────────────────────

    val dailyStepGoal: Flow<Int> = ds.data.map { prefs ->
        prefs[KEY_DAILY_STEP_GOAL] ?: DEFAULT_DAILY_STEP_GOAL
    }

    suspend fun setDailyStepGoal(goal: Int) {
        ds.edit { it[KEY_DAILY_STEP_GOAL] = goal.coerceIn(MIN_STEP_GOAL, MAX_STEP_GOAL) }
    }

    val dailyActiveCalorieGoal: Flow<Int> = ds.data.map { prefs ->
        prefs[KEY_DAILY_ACTIVE_CALORIE_GOAL] ?: DEFAULT_DAILY_ACTIVE_CALORIE_GOAL
    }

    suspend fun setDailyActiveCalorieGoal(goal: Int) {
        ds.edit { it[KEY_DAILY_ACTIVE_CALORIE_GOAL] = goal.coerceIn(MIN_CALORIE_GOAL, MAX_CALORIE_GOAL) }
    }

    val dailyExerciseMinutesGoal: Flow<Int> = ds.data.map { prefs ->
        prefs[KEY_DAILY_EXERCISE_MINUTES_GOAL] ?: DEFAULT_DAILY_EXERCISE_MINUTES_GOAL
    }

    suspend fun setDailyExerciseMinutesGoal(goal: Int) {
        ds.edit { it[KEY_DAILY_EXERCISE_MINUTES_GOAL] = goal.coerceIn(MIN_EXERCISE_MINUTES_GOAL, MAX_EXERCISE_MINUTES_GOAL) }
    }

    val strideLengthMeters: Flow<Float> = ds.data.map { prefs ->
        prefs[KEY_STRIDE_LENGTH_METERS] ?: DEFAULT_STRIDE_LENGTH_METERS
    }

    suspend fun setStrideLengthMeters(meters: Float) {
        val safe = if (meters.isFinite()) meters.coerceIn(MIN_STRIDE_METERS, MAX_STRIDE_METERS) else DEFAULT_STRIDE_LENGTH_METERS
        ds.edit { it[KEY_STRIDE_LENGTH_METERS] = safe }
    }

    // ─── AI Direct API Config & Per-Preset Encrypted Keys ────

    /** Active AI provider preset id (see AiApiPresets). */
    val aiApiPreset: Flow<String> = ds.data.map { prefs ->
        prefs[KEY_AI_API_PRESET]?.takeIf { it.isNotBlank() } ?: DEFAULT_AI_PRESET
    }

    suspend fun setAiApiPreset(id: String) {
        ds.edit { it[KEY_AI_API_PRESET] = id.trim().ifEmpty { DEFAULT_AI_PRESET } }
    }

    /** Optional HTTPS base URL override; blank uses the preset default. */
    val aiApiBaseUrl: Flow<String> = ds.data.map { prefs ->
        prefs[KEY_AI_API_BASE_URL] ?: ""
    }

    suspend fun setAiApiBaseUrl(url: String) {
        ds.edit { it[KEY_AI_API_BASE_URL] = url.trim() }
    }

    /** Optional model name override; blank uses the preset default. */
    val aiApiModel: Flow<String> = ds.data.map { prefs ->
        prefs[KEY_AI_API_MODEL] ?: ""
    }

    suspend fun setAiApiModel(model: String) {
        ds.edit { it[KEY_AI_API_MODEL] = model.trim() }
    }

    /** Reads the encrypted API key scoped to [presetId], migrating any legacy plaintext key on first read. */
    suspend fun getApiKeyForPreset(presetId: String): String {
        ensureLegacyApiKeyMigrated()
        return secretStore.getSecret(apiKeySlot(presetId))
    }

    /** Stores the API key encrypted in [SecureSecretStore] scoped to [presetId]. */
    suspend fun setApiKeyForPreset(presetId: String, key: String) {
        ensureLegacyApiKeyMigrated()
        val trimmed = key.trim()
        val slot = apiKeySlot(presetId)
        if (trimmed.isEmpty()) {
            secretStore.removeSecret(slot)
        } else {
            secretStore.putSecret(slot, trimmed)
        }
        secretRevision.value += 1L
    }

    /** Clears all stored per-preset encrypted API keys and any legacy plaintext key entry. */
    suspend fun clearAllApiKeys() {
        secretStore.removeByPrefix(SECRET_API_KEY_PREFIX)
        ds.edit {
            it.remove(KEY_AI_API_KEY)
            it.remove(KEY_AI_SERVER_TOKEN)
        }
        legacyMigrationChecked = true
        secretRevision.value += 1L
    }

    /** Reactive flow of the encrypted API key for a specific [presetId]. */
    fun apiKeyForPresetFlow(presetId: String): Flow<String> = secretRevision.map {
        getApiKeyForPreset(presetId)
    }

    /** Reactive flow of the encrypted API key for the currently selected [aiApiPreset]. */
    val activeAiApiKey: Flow<String> = combine(aiApiPreset, secretRevision) { presetId, _ ->
        getApiKeyForPreset(presetId)
    }

    private suspend fun ensureLegacyApiKeyMigrated() {
        if (legacyMigrationChecked) return
        migrationMutex.withLock {
            if (legacyMigrationChecked) return
            val prefs = ds.data.first()
            val legacyKey = prefs[KEY_AI_API_KEY]
            val hasLegacyFields = prefs.contains(KEY_AI_API_KEY) || prefs.contains(KEY_AI_SERVER_TOKEN)
            if (!legacyKey.isNullOrBlank()) {
                val activePreset = prefs[KEY_AI_API_PRESET]?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_AI_PRESET
                val slot = apiKeySlot(activePreset)
                if (secretStore.getSecret(slot).isBlank()) {
                    secretStore.putSecret(slot, legacyKey.trim())
                }
            }
            if (hasLegacyFields) {
                ds.edit {
                    it.remove(KEY_AI_API_KEY)
                    it.remove(KEY_AI_SERVER_TOKEN)
                }
                secretRevision.value += 1L
            }
            legacyMigrationChecked = true
        }
    }

    private fun apiKeySlot(presetId: String): String {
        val normalized = presetId.trim().lowercase(Locale.US).ifEmpty { DEFAULT_AI_PRESET }
        return "$SECRET_API_KEY_PREFIX$normalized"
    }

    // ─── Deprecated Wave 1 Compatibility Shims ───────────────

    @Deprecated("Use activeAiApiKey or getApiKeyForPreset(presetId)")
    val aiApiKey: Flow<String> = activeAiApiKey

    @Deprecated("Use setApiKeyForPreset(presetId, key)")
    suspend fun setAiApiKey(key: String) {
        val activePreset = aiApiPreset.first()
        setApiKeyForPreset(activePreset, key)
    }

    @Deprecated("LAN bridge removed; Vita uses direct HTTPS API only")
    val aiServerAddress: Flow<String> = flowOf("")

    @Deprecated("LAN bridge removed; Vita uses direct HTTPS API only")
    suspend fun setAiServerAddress(@Suppress("UNUSED_PARAMETER") address: String) = Unit

    @Deprecated("LAN bridge removed; Vita uses direct HTTPS API only")
    val aiServerToken: Flow<String> = flowOf("")

    @Deprecated("LAN bridge removed; Vita uses direct HTTPS API only")
    suspend fun setAiServerToken(@Suppress("UNUSED_PARAMETER") token: String) = Unit

    @Deprecated("LAN bridge removed; Vita uses direct HTTPS API only")
    val aiMode: Flow<String> = flowOf(AI_MODE_API)

    @Deprecated("LAN bridge removed; Vita uses direct HTTPS API only")
    suspend fun setAiMode(@Suppress("UNUSED_PARAMETER") mode: String) = Unit

    // ─── AI Analysis Range & Cached Results ──────────────────

    val aiAnalysisRange: Flow<String> = ds.data.map { prefs ->
        prefs[KEY_AI_ANALYSIS_RANGE] ?: AI_RANGE_YEAR
    }

    suspend fun setAiAnalysisRange(range: String) {
        ds.edit { it[KEY_AI_ANALYSIS_RANGE] = range }
    }

    fun aiLastInsightJson(range: String): Flow<String?> = ds.data.map { prefs ->
        prefs[stringPreferencesKey("ai_last_insight_$range")]?.takeIf { it.isNotBlank() }
    }

    suspend fun saveAiInsight(range: String, insightJson: String) {
        ds.edit { it[stringPreferencesKey("ai_last_insight_$range")] = insightJson }
    }

    val legacyAiInsightJson: Flow<String?> = ds.data.map { prefs ->
        prefs[KEY_AI_LAST_INSIGHT]?.takeIf { it.isNotBlank() }
    }

    // ─── Weather & Mood Check-in Reminders ───────────────────

    val weatherAutoEnabled: Flow<Boolean> = ds.data.map { it[KEY_WEATHER_AUTO] ?: false }

    suspend fun setWeatherAutoEnabled(enabled: Boolean) {
        ds.edit { it[KEY_WEATHER_AUTO] = enabled }
    }

    val reminderEnabled: Flow<Boolean> = ds.data.map { it[KEY_REMINDER_ENABLED] ?: false }

    suspend fun setReminderEnabled(enabled: Boolean) {
        ds.edit { it[KEY_REMINDER_ENABLED] = enabled }
    }

    /** Daily reminder times supporting arbitrary validated HH:mm times (sorted, deduplicated). */
    val reminderTimes: Flow<List<LocalTime>> = ds.data.map { prefs ->
        val raw = prefs[KEY_REMINDER_TIMES] ?: DEFAULT_REMINDER_TIMES
        raw.split(",")
            .mapNotNull(::parseValidatedTime)
            .distinct()
            .sorted()
    }

    suspend fun setReminderTimes(times: List<LocalTime>) {
        val normalized = times
            .map { LocalTime.of(it.hour, it.minute) }
            .distinct()
            .sorted()
        val encoded = normalized.joinToString(",") { formatTime(it) }
        ds.edit { it[KEY_REMINDER_TIMES] = encoded }
    }

    /** String-formatted ("HH:mm") reminder times supporting arbitrary validated HH:mm values. */
    val moodReminderTimes: Flow<List<String>> = reminderTimes.map { list ->
        list.map(::formatTime)
    }

    /** Validates and saves arbitrary "HH:mm" reminder times (drops malformed entries, sorts & deduplicates). */
    suspend fun setMoodReminderTimes(times: List<String>) {
        val parsed = times.mapNotNull(::parseValidatedTime)
        setReminderTimes(parsed)
    }

    // ─── Onboarding & Full Reset ─────────────────────────────

    val hasCompletedOnboarding: Flow<Boolean> = ds.data.map { prefs ->
        prefs[KEY_ONBOARDING_COMPLETED] ?: false
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        ds.edit { it[KEY_ONBOARDING_COMPLETED] = completed }
    }

    /** Clears all local preferences in DataStore and all encrypted secrets in [SecureSecretStore]. */
    suspend fun clearAll() {
        ds.edit { it.clear() }
        secretStore.clearAll()
        legacyMigrationChecked = true
        secretRevision.value += 1L
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T =
        raw?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: fallback

    companion object {
        @Deprecated("LAN bridge removed")
        const val AI_MODE_LAN = "lan"

        @Deprecated("Direct HTTPS API is always used")
        const val AI_MODE_API = "api"

        const val AI_RANGE_QUARTER = "quarter"
        const val AI_RANGE_YEAR = "year"
        const val AI_RANGE_ALL = "all"
        const val AI_RANGE_TODAY = "today"

        const val DEFAULT_AI_PRESET = "deepseek"
        const val DEFAULT_DAILY_STEP_GOAL = 8000
        const val DEFAULT_DAILY_ACTIVE_CALORIE_GOAL = 400
        const val DEFAULT_DAILY_EXERCISE_MINUTES_GOAL = 30
        const val DEFAULT_STRIDE_LENGTH_METERS = 0.72f

        private const val MIN_STEP_GOAL = 1000
        private const val MAX_STEP_GOAL = 100_000
        private const val MIN_CALORIE_GOAL = 50
        private const val MAX_CALORIE_GOAL = 10_000
        private const val MIN_EXERCISE_MINUTES_GOAL = 5
        private const val MAX_EXERCISE_MINUTES_GOAL = 600
        private const val MIN_STRIDE_METERS = 0.30f
        private const val MAX_STRIDE_METERS = 1.50f

        private const val DEFAULT_REMINDER_TIMES = "13:00,21:00"
        private const val SECRET_API_KEY_PREFIX = "ai_api_key_"
        private val TIME_PATTERN = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$")

        fun parseValidatedTime(value: String): LocalTime? {
            val match = TIME_PATTERN.matchEntire(value.trim()) ?: return null
            val hour = match.groupValues[1].toIntOrNull() ?: return null
            val minute = match.groupValues[2].toIntOrNull() ?: return null
            return runCatching { LocalTime.of(hour, minute) }.getOrNull()
        }

        fun formatTime(time: LocalTime): String =
            String.format(Locale.US, "%02d:%02d", time.hour, time.minute)

        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_UNIT_SYSTEM = stringPreferencesKey("unit_system")
        private val KEY_WEEK_START = stringPreferencesKey("week_start_day")
        private val KEY_HOME_METRICS = stringSetPreferencesKey("home_metrics")
        private val KEY_CYCLE_TRACKING_ENABLED = booleanPreferencesKey("cycle_tracking_enabled")
        private val KEY_HIDE_SHORT_NIGHT_WALKS = booleanPreferencesKey("hide_short_night_walks")
        private val KEY_PRIVACY_SCREEN_ENABLED = booleanPreferencesKey("privacy_screen_enabled")
        private val KEY_AI_CONSENT_ACCEPTED = booleanPreferencesKey("ai_consent_accepted")
        private val KEY_DAILY_STEP_GOAL = intPreferencesKey("daily_step_goal")
        private val KEY_DAILY_ACTIVE_CALORIE_GOAL = intPreferencesKey("daily_active_calorie_goal")
        private val KEY_DAILY_EXERCISE_MINUTES_GOAL = intPreferencesKey("daily_exercise_minutes_goal")
        private val KEY_STRIDE_LENGTH_METERS = floatPreferencesKey("stride_length_meters")

        private val KEY_AI_SERVER_TOKEN = stringPreferencesKey("ai_server_token")
        private val KEY_AI_API_PRESET = stringPreferencesKey("ai_api_preset")
        private val KEY_AI_API_BASE_URL = stringPreferencesKey("ai_api_base_url")
        private val KEY_AI_API_KEY = stringPreferencesKey("ai_api_key")
        private val KEY_AI_API_MODEL = stringPreferencesKey("ai_api_model")
        private val KEY_AI_LAST_INSIGHT = stringPreferencesKey("ai_last_insight")
        private val KEY_AI_ANALYSIS_RANGE = stringPreferencesKey("ai_analysis_range")
        private val KEY_WEATHER_AUTO = booleanPreferencesKey("weather_auto_enabled")
        private val KEY_REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        private val KEY_REMINDER_TIMES = stringPreferencesKey("reminder_times")
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }
}
