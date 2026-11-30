package com.vita.healthtracker.data.sensor

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.vita.healthtracker.data.local.dao.DailyHealthDao
import com.vita.healthtracker.data.local.entity.DailyHealthSnapshot
import com.vita.healthtracker.data.prefs.SettingsPreferences
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class StepSensorBaselineState(
    val date: String?,
    val accumulatedSteps: Long,
    val lastRaw: Float,
)

/**
 * Uses the phone's built-in TYPE_STEP_COUNTER sensor as an optional standalone step source.
 *
 * Key invariants:
 * - TYPE_STEP_COUNTER reports cumulative steps since device boot. The first reading (`lastRaw < 0f`)
 *   establishes the baseline with `delta = 0` so cumulative multi-day boot steps are never recorded
 *   as today's steps.
 * - Device reboots reset the hardware counter; a reading smaller than `lastRaw` is treated as
 *   post-reboot steps and added onto today's already-accumulated total.
 * - Never overwrites days recorded by a wearable/Health Connect/Garmin/Apple source, and never
 *   downgrades larger step, distance, or calorie totals already stored for today.
 */
class StepSensorManager(
    context: Context,
    private val dailyDao: DailyHealthDao,
    private val settingsPreferences: SettingsPreferences? = null,
) {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val writeMutex = Mutex()
    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /** Whether a hardware step counter sensor exists on this device. */
    val isAvailable: Boolean get() = stepSensor != null

    @Volatile private var listening = false

    /** Whether this manager currently holds an active sensor listener registration. */
    val isListening: Boolean get() = listening

    @Volatile private var lastWrittenSteps = -1L
    @Volatile private var lastWrittenDate = ""

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            val raw = event?.values?.firstOrNull() ?: return
            val today = LocalDate.now().format(fmt)

            val previous = StepSensorBaselineState(
                date = prefs.getString(KEY_DATE, null),
                accumulatedSteps = prefs.getLong(KEY_ACCUMULATED, 0L),
                lastRaw = prefs.getFloat(KEY_LAST_RAW, -1f),
            )
            val next = computeNextStepState(previous, today, raw)

            prefs.edit()
                .putString(KEY_DATE, next.date)
                .putLong(KEY_ACCUMULATED, next.accumulatedSteps)
                .putFloat(KEY_LAST_RAW, next.lastRaw)
                .apply()

            val stepsToday = next.accumulatedSteps.coerceAtLeast(0L)
            if (stepsToday <= 0L) return

            // Throttle DB writes while still persisting the baseline on every callback.
            if (today == lastWrittenDate && stepsToday - lastWrittenSteps < STEP_WRITE_THRESHOLD) return
            lastWrittenDate = today
            lastWrittenSteps = stepsToday
            scope.launch { writeStepsToday(today, stepsToday) }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    private suspend fun writeStepsToday(date: String, steps: Long) = writeMutex.withLock {
        if (steps <= 0L) return@withLock
        val strideMeters = runCatching {
            settingsPreferences?.strideLengthMeters?.first()?.toDouble()
        }.getOrNull()?.takeIf { it in MIN_STRIDE_METERS..MAX_STRIDE_METERS } ?: DEFAULT_STRIDE_METERS

        val distance = steps * strideMeters
        val activeCal = steps * KCAL_PER_STEP
        val existing = dailyDao.forDate(date)
        when {
            existing == null -> dailyDao.upsert(
                DailyHealthSnapshot(
                    date = date,
                    steps = steps,
                    distanceMeters = distance,
                    activeCalories = activeCal,
                    updatedAtEpochMs = System.currentTimeMillis(),
                    source = SOURCE_PHONE,
                )
            )
            existing.source == SOURCE_PHONE -> {
                // Preserve existing.steps, distanceMeters, and activeCalories whenever existing.steps >= steps.
                if (existing.steps >= steps) return@withLock
                dailyDao.upsert(
                    existing.copy(
                        steps = steps,
                        distanceMeters = max(existing.distanceMeters ?: 0.0, distance),
                        activeCalories = max(existing.activeCalories ?: 0.0, activeCal),
                        updatedAtEpochMs = System.currentTimeMillis(),
                    )
                )
            }
            // Do not overwrite wearable / Health Connect / Garmin / Apple records.
            else -> Unit
        }
    }

    fun hasActivityRecognitionPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACTIVITY_RECOGNITION,
            ) == PackageManager.PERMISSION_GRANTED

    fun startListening(): Boolean {
        val sensor = stepSensor ?: return false
        if (!hasActivityRecognitionPermission()) {
            listening = false
            return false
        }
        if (listening) return true
        return runCatching {
            val registered = sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            listening = registered
            registered
        }.getOrElse {
            listening = false
            false
        }
    }

    fun stopListening() {
        runCatching { sensorManager.unregisterListener(listener) }
        listening = false
    }

    /** Clears persisted baseline and in-memory write throttling state (used during full data reset). */
    fun resetBaseline() {
        prefs.edit().clear().apply()
        lastWrittenSteps = -1L
        lastWrittenDate = ""
    }

    companion object {
        const val SOURCE_PHONE = "phone"
        const val DEFAULT_STRIDE_METERS = 0.72

        private const val PREFS_NAME = "vita_step_sensor"
        private const val KEY_DATE = "baseline_date"
        private const val KEY_ACCUMULATED = "accumulated_steps"
        private const val KEY_LAST_RAW = "last_raw_steps"

        private const val MIN_STRIDE_METERS = 0.30
        private const val MAX_STRIDE_METERS = 1.50
        private const val KCAL_PER_STEP = 0.04
        private const val STEP_WRITE_THRESHOLD = 10L

        /**
         * Pure baseline/delta calculation for TYPE_STEP_COUNTER events.
         * When `previous.lastRaw < 0f`, establishes baseline only (`delta = 0`) so cumulative
         * boot steps are never attributed to today.
         */
        internal fun computeNextStepState(
            previous: StepSensorBaselineState,
            today: String,
            raw: Float,
        ): StepSensorBaselineState {
            if (!raw.isFinite() || raw < 0f) return previous
            val nextAccumulated = when {
                previous.lastRaw < 0f -> 0L
                previous.date != today -> 0L
                else -> {
                    val delta = if (raw >= previous.lastRaw) {
                        (raw - previous.lastRaw).toLong()
                    } else {
                        // Hardware counter reset after reboot; treat new raw reading as post-reboot delta.
                        raw.toLong()
                    }
                    (previous.accumulatedSteps + delta.coerceAtLeast(0L)).coerceAtLeast(0L)
                }
            }
            return StepSensorBaselineState(
                date = today,
                accumulatedSteps = nextAccumulated,
                lastRaw = raw,
            )
        }
    }
}
