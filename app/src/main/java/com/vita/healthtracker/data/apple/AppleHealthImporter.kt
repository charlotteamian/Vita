package com.vita.healthtracker.data.apple

import android.content.Context
import android.net.Uri
import android.util.Xml
import androidx.room.withTransaction
import com.vita.healthtracker.data.local.VitaDatabase
import com.vita.healthtracker.data.local.entity.CycleEntry
import com.vita.healthtracker.data.local.entity.DailyHealthSnapshot
import com.vita.healthtracker.data.local.entity.ExerciseSession
import com.vita.healthtracker.data.local.entity.SleepSession
import com.vita.healthtracker.data.repository.CycleRepository
import com.vita.healthtracker.data.repository.HealthRepository
import com.vita.healthtracker.domain.CycleLogLogic
import com.vita.healthtracker.domain.SessionDeduplicator
import java.io.BufferedInputStream
import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.xmlpull.v1.XmlPullParser

sealed interface AppleImportStatus {
    data object Idle : AppleImportStatus
    data class Running(val records: Long, val phase: String) : AppleImportStatus
    data class Done(
        val days: Int,
        val sleepNights: Int,
        val workouts: Int,
        val cycleDays: Int,
        val records: Long,
    ) : AppleImportStatus
    data class Error(val message: String) : AppleImportStatus
}

/**
 * 导入 iPhone「健康」App 导出的数据。
 *
 * Android 无法直连 Apple 健康 (HealthKit 只在 iOS 上)。用户在 iPhone「健康」→ 头像 → 导出所有健康数据,
 * 会得到一个 export.zip (内含 apple_health_export/export.xml)。这里支持选择该 zip 或直接选 export.xml,
 * 用流式 XmlPull 解析 (文件可能几百 MB), 按天聚合后并入 Vita 本地库, source = "apple_health"。
 *
 * 解析要点:
 *  - 多来源 (Apple Watch / iPhone / 第三方) 的累积指标按来源优先级 (Apple Watch > iPhone > 第三方)
 *    做重叠时间窗去重，避免步数/距离/卡路里双倍累计。
 *  - 睡眠分期按来源各自聚类，相邻间隔超过 90 分钟拆分为独立睡眠会话，避免夜间主睡眠与午睡被拉成一整段。
 *  - 数据库写入按 ≤500 条分批执行并包裹在 Room 事务中，兼容 Android 9–10 SQLite 绑定变量上限。
 *  - Zip 解压限制最大 512 MB 且异常路径可靠关闭 ZipInputStream，防止 zip bomb / 句柄泄漏。
 */
class AppleHealthImporter(
    private val appContext: Context,
    private val database: VitaDatabase,
    private val healthRepository: HealthRepository,
    private val cycleRepository: CycleRepository,
    private val scope: CoroutineScope,
) {

    private val _status = MutableStateFlow<AppleImportStatus>(AppleImportStatus.Idle)
    val status: StateFlow<AppleImportStatus> = _status.asStateFlow()

    private var job: Job? = null

    fun start(uri: Uri) {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.IO) {
            _status.value = AppleImportStatus.Running(0L, "读取文件…")
            try {
                val result = runImport(uri)
                _status.value = AppleImportStatus.Done(
                    days = result.days,
                    sleepNights = result.sleepNights,
                    workouts = result.workouts,
                    cycleDays = result.cycleDays,
                    records = result.records,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _status.value = AppleImportStatus.Error(e.message ?: "导入失败")
            }
        }
    }

    /** 完成 / 出错的状态消费后归位, 避免重复弹同一条提示。 */
    fun acknowledge() {
        if (_status.value !is AppleImportStatus.Running) _status.value = AppleImportStatus.Idle
    }

    private data class ImportResult(
        val days: Int,
        val sleepNights: Int,
        val workouts: Int,
        val cycleDays: Int,
        val records: Long,
    )

    private class PriorityAvg {
        private val sums = DoubleArray(4)
        private val counts = IntArray(4)

        fun add(value: Double, priority: Int) {
            val slot = priority.coerceIn(1, 3)
            sums[slot] += value
            counts[slot]++
        }

        fun average(): Double? {
            for (slot in 3 downTo 1) {
                if (counts[slot] > 0) return sums[slot] / counts[slot]
            }
            return null
        }
    }

    private class DayAgg {
        val steps = IntervalList()
        val distanceMeters = IntervalList()
        val activeCalories = IntervalList()
        val basalCalories = IntervalList()
        val activeMinutes = IntervalList()
        val floors = IntervalList()

        var workoutSteps = 0L
        var workoutDistanceMeters = 0.0
        var workoutActiveCalories = 0.0
        var workoutActiveMinutes = 0L
        var workoutHrSum = 0.0
        var workoutHrCount = 0

        val hr = PriorityAvg()
        val resting = PriorityAvg()
        val spo2 = PriorityAvg()
        val resp = PriorityAvg()
        val hrv = PriorityAvg()

        var weightKg: Double? = null
        var weightPriority: Int = 0
        var weightEpochMs: Long = Long.MIN_VALUE

        fun recordWeight(kg: Double, priority: Int, epochMs: Long) {
            if (kg <= 0.0) return
            if (weightKg == null ||
                priority > weightPriority ||
                (priority == weightPriority && epochMs >= weightEpochMs)
            ) {
                weightKg = kg
                weightPriority = priority
                weightEpochMs = epochMs
            }
        }
    }

    private class WorkoutAgg(
        private val activityType: String,
        private val sourceName: String?,
        private val startDate: String?,
        private val endDate: String?,
        duration: Double?,
        durationUnit: String?,
        distance: Double?,
        distanceUnit: String?,
        energy: Double?,
        energyUnit: String?,
    ) {
        private var title: String? = appleWorkoutLabel(activityType)
        private var note: String? = sourceName?.takeIf { it.isNotBlank() }?.let { "来源: $it" }
        private var durationMinutes: Double? = duration?.let { toMinutes(it, durationUnit) }
        private var distanceMeters: Double? = distance?.let { toMeters(it, distanceUnit) }
        private var activeCalories: Double? = energy?.let { toKilocalories(it, energyUnit) }
        private var avgHeartRate: Int? = null
        private var maxHeartRate: Int? = null
        private var steps: Long? = null
        private var elevationGainMeters: Double? = null
        private var avgSpeed: Double? = null
        private var maxSpeed: Double? = null

        fun absorbStatistic(type: String?, sum: Double?, average: Double?, maximum: Double?, unit: String?) {
            when (type) {
                "HKQuantityTypeIdentifierActiveEnergyBurned" ->
                    activeCalories = sum?.let { toKilocalories(it, unit) } ?: activeCalories
                "HKQuantityTypeIdentifierDistanceWalkingRunning",
                "HKQuantityTypeIdentifierDistanceCycling",
                "HKQuantityTypeIdentifierDistanceSwimming" ->
                    distanceMeters = sum?.let { toMeters(it, unit) } ?: distanceMeters
                "HKQuantityTypeIdentifierAppleExerciseTime" ->
                    durationMinutes = sum?.let { toMinutes(it, unit) } ?: durationMinutes
                "HKQuantityTypeIdentifierHeartRate" -> {
                    avgHeartRate = average?.roundToInt() ?: avgHeartRate
                    maxHeartRate = maximum?.roundToInt() ?: maxHeartRate
                }
                "HKQuantityTypeIdentifierStepCount" ->
                    steps = sum?.roundToLong() ?: steps
                "HKQuantityTypeIdentifierFlightsClimbed" ->
                    elevationGainMeters = sum?.times(3.0) ?: elevationGainMeters
                "HKQuantityTypeIdentifierWalkingSpeed",
                "HKQuantityTypeIdentifierRunningSpeed",
                "HKQuantityTypeIdentifierCyclingSpeed" -> {
                    avgSpeed = average?.let { toMetersPerSecond(it, unit) } ?: avgSpeed
                    maxSpeed = maximum?.let { toMetersPerSecond(it, unit) } ?: maxSpeed
                }
            }
        }

        fun absorbMetadata(key: String?, value: String?) {
            if (key.isNullOrBlank() || value.isNullOrBlank()) return
            val normalized = key.lowercase(Locale.US)
            when {
                normalized.contains("workoutname") ||
                    normalized.contains("displayname") ||
                    normalized.endsWith("name") -> title = value
                normalized.contains("note") ||
                    normalized.contains("comment") -> note = listOfNotNull(note, value).joinToString(" · ")
                normalized.contains("indoor") && value.equals("true", ignoreCase = true) -> {
                    val base = title ?: appleWorkoutLabel(activityType)
                    title = if (base.contains("室内")) base else "室内$base"
                }
            }
        }

        fun toSession(): ExerciseSession? {
            val startMs = startDate?.epochMs() ?: return null
            val endMs = endDate?.epochMs() ?: return null
            if (endMs <= startMs) return null
            val minutes = (durationMinutes?.roundToLong() ?: ((endMs - startMs) / 60_000L)).coerceAtLeast(1L)
            val typeKey = appleWorkoutTypeKey(activityType)
            val safeTitle = title?.takeIf { it.isNotBlank() } ?: appleWorkoutLabel(activityType)
            val id = "apple_workout_${startMs}_${endMs}_${typeKey}_${activityType.hashCode()}"
            return ExerciseSession(
                id = id,
                type = typeKey,
                name = safeTitle,
                startEpochMs = startMs,
                endEpochMs = endMs,
                durationMinutes = minutes,
                elapsedMinutes = minutes,
                distanceMeters = distanceMeters?.takeIf { it > 0.0 },
                activeCalories = activeCalories?.takeIf { it > 0.0 },
                totalCalories = activeCalories?.takeIf { it > 0.0 },
                avgHeartRate = avgHeartRate?.takeIf { it > 0 },
                maxHeartRate = maxHeartRate?.takeIf { it > 0 },
                steps = steps?.takeIf { it > 0L },
                avgSpeed = avgSpeed?.takeIf { it > 0.0 },
                maxSpeed = maxSpeed?.takeIf { it > 0.0 },
                elevationGainMeters = elevationGainMeters?.takeIf { it > 0.0 },
                note = note,
                source = SOURCE_APPLE,
            )
        }
    }

    private suspend fun runImport(uri: Uri): ImportResult {
        val days = HashMap<String, DayAgg>()
        val sleepSegments = mutableListOf<AppleSleepSegment>()
        val workouts = mutableListOf<ExerciseSession>()
        val cycles = HashMap<String, CycleEntry>()
        val sourceIdMap = HashMap<String, Int>()
        var records = 0L
        var currentWorkout: WorkoutAgg? = null

        openXmlStream(uri).use { stream ->
            val parser = Xml.newPullParser()
            parser.setInput(stream, null)
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "Record" -> {
                            val type = parser.getAttributeValue(null, "type")
                            if (type != null) {
                                handleRecord(
                                    type = type,
                                    unit = parser.getAttributeValue(null, "unit"),
                                    value = parser.getAttributeValue(null, "value"),
                                    startDate = parser.getAttributeValue(null, "startDate"),
                                    endDate = parser.getAttributeValue(null, "endDate"),
                                    sourceName = parser.getAttributeValue(null, "sourceName"),
                                    device = parser.getAttributeValue(null, "device"),
                                    sourceIdMap = sourceIdMap,
                                    days = days,
                                    sleepSegments = sleepSegments,
                                    cycles = cycles,
                                )
                            }
                            records++
                            if (records % 20000L == 0L) {
                                _status.value = AppleImportStatus.Running(records, "解析中…")
                            }
                        }
                        "Workout" -> {
                            currentWorkout = WorkoutAgg(
                                activityType = parser.getAttributeValue(null, "workoutActivityType").orEmpty(),
                                sourceName = parser.getAttributeValue(null, "sourceName"),
                                startDate = parser.getAttributeValue(null, "startDate"),
                                endDate = parser.getAttributeValue(null, "endDate"),
                                duration = parser.getAttributeValue(null, "duration")?.toDoubleOrNull(),
                                durationUnit = parser.getAttributeValue(null, "durationUnit"),
                                distance = parser.getAttributeValue(null, "totalDistance")?.toDoubleOrNull(),
                                distanceUnit = parser.getAttributeValue(null, "totalDistanceUnit"),
                                energy = parser.getAttributeValue(null, "totalEnergyBurned")?.toDoubleOrNull(),
                                energyUnit = parser.getAttributeValue(null, "totalEnergyBurnedUnit"),
                            )
                        }
                        "WorkoutStatistics" -> currentWorkout?.absorbStatistic(
                            type = parser.getAttributeValue(null, "type"),
                            sum = parser.getAttributeValue(null, "sum")?.toDoubleOrNull(),
                            average = parser.getAttributeValue(null, "average")?.toDoubleOrNull(),
                            maximum = parser.getAttributeValue(null, "maximum")?.toDoubleOrNull(),
                            unit = parser.getAttributeValue(null, "unit"),
                        )
                        "MetadataEntry" -> currentWorkout?.absorbMetadata(
                            key = parser.getAttributeValue(null, "key"),
                            value = parser.getAttributeValue(null, "value"),
                        )
                    }
                    XmlPullParser.END_TAG -> if (parser.name == "Workout") {
                        currentWorkout?.toSession()?.let { session ->
                            workouts += session
                            sessionDate(session)?.let { date ->
                                days.getOrPut(date.toString()) { DayAgg() }.apply {
                                    workoutActiveMinutes += session.durationMinutes
                                    session.distanceMeters?.takeIf { it > 0.0 }?.let { workoutDistanceMeters += it }
                                    session.activeCalories?.takeIf { it > 0.0 }?.let { workoutActiveCalories += it }
                                    session.steps?.takeIf { it > 0L }?.let { workoutSteps += it }
                                    session.avgHeartRate?.takeIf { it > 0 }?.let {
                                        workoutHrSum += it
                                        workoutHrCount++
                                    }
                                }
                            }
                        }
                        currentWorkout = null
                        records++
                        if (records % 20000L == 0L) {
                            _status.value = AppleImportStatus.Running(records, "解析中…")
                        }
                    }
                }
                event = parser.next()
            }
        }

        _status.value = AppleImportStatus.Running(records, "写入数据库…")

        val snapshots = days.entries.mapNotNull { (date, agg) -> agg.toSnapshot(date) }
        val sleepSessions = clusterAppleSleepSegments(sleepSegments)
        val cycleEntries = cycles.values.markPeriodStarts()

        // 按 ≤500 条分批在事务中落库，避免 Android 9–10 SQLite 绑定变量上限崩溃与半导入状态。
        database.withTransaction {
            snapshots.chunked(DB_BATCH_SIZE).forEach { chunk ->
                healthRepository.upsertDailyMergedAll(chunk)
            }
            sleepSessions.chunked(DB_BATCH_SIZE).forEach { chunk ->
                healthRepository.saveSleepSessions(chunk)
            }
            workouts.chunked(DB_BATCH_SIZE).forEach { chunk ->
                healthRepository.saveExerciseSessions(chunk)
            }
            cycleEntries.chunked(DB_BATCH_SIZE).forEach { chunk ->
                cycleRepository.upsertExternalPreservingManual(chunk)
            }
        }

        return ImportResult(
            days = snapshots.size,
            sleepNights = sleepSessions.size,
            workouts = workouts.size,
            cycleDays = cycleEntries.size,
            records = records,
        )
    }

    private fun handleRecord(
        type: String,
        unit: String?,
        value: String?,
        startDate: String?,
        endDate: String?,
        sourceName: String?,
        device: String?,
        sourceIdMap: HashMap<String, Int>,
        days: HashMap<String, DayAgg>,
        sleepSegments: MutableList<AppleSleepSegment>,
        cycles: HashMap<String, CycleEntry>,
    ) {
        if (type == "HKCategoryTypeIdentifierSleepAnalysis") {
            handleSleep(value, startDate, endDate, sourceName, device, sleepSegments)
            return
        }
        if (type == "HKCategoryTypeIdentifierMenstrualFlow" ||
            type == "HKCategoryTypeIdentifierIntermenstrualBleeding" ||
            type == "HKCategoryTypeIdentifierMenstruation" ||
            type == "HKCategoryTypeIdentifierPeriod"
        ) {
            handleCycle(type, value, startDate, endDate, cycles)
            return
        }

        val dayKey = startDate?.dayKey() ?: return
        val v = value?.toDoubleOrNull() ?: return
        val startMs = startDate.epochMs() ?: 0L
        val endMs = endDate?.epochMs()?.takeIf { it >= startMs } ?: startMs
        val priority = appleSourcePriority(sourceName, device)
        val sourceKey = normalizeSourceKey(sourceName, device)
        val sourceId = sourceIdMap.getOrPut(sourceKey) { sourceIdMap.size }
        val agg = days.getOrPut(dayKey) { DayAgg() }

        when (type) {
            "HKQuantityTypeIdentifierStepCount" ->
                agg.steps.add(startMs, endMs, v, priority, sourceId)
            "HKQuantityTypeIdentifierDistanceWalkingRunning",
            "HKQuantityTypeIdentifierDistanceCycling",
            "HKQuantityTypeIdentifierDistanceSwimming" ->
                agg.distanceMeters.add(startMs, endMs, toMeters(v, unit), priority, sourceId)
            "HKQuantityTypeIdentifierActiveEnergyBurned" ->
                agg.activeCalories.add(startMs, endMs, toKilocalories(v, unit), priority, sourceId)
            "HKQuantityTypeIdentifierBasalEnergyBurned" ->
                agg.basalCalories.add(startMs, endMs, toKilocalories(v, unit), priority, sourceId)
            "HKQuantityTypeIdentifierAppleExerciseTime" ->
                agg.activeMinutes.add(startMs, endMs, toMinutes(v, unit), priority, sourceId)
            "HKQuantityTypeIdentifierFlightsClimbed" ->
                agg.floors.add(startMs, endMs, v, priority, sourceId)
            "HKQuantityTypeIdentifierHeartRate" -> agg.hr.add(v, priority)
            "HKQuantityTypeIdentifierRestingHeartRate" -> agg.resting.add(v, priority)
            "HKQuantityTypeIdentifierOxygenSaturation" -> agg.spo2.add(if (v <= 1.0) v * 100.0 else v, priority)
            "HKQuantityTypeIdentifierRespiratoryRate" -> agg.resp.add(v, priority)
            "HKQuantityTypeIdentifierHeartRateVariabilitySDNN" -> agg.hrv.add(v, priority)
            "HKQuantityTypeIdentifierBodyMass" -> agg.recordWeight(toKilograms(v, unit), priority, startMs)
            else -> Unit
        }
    }

    private fun handleCycle(
        type: String,
        value: String?,
        startDate: String?,
        endDate: String?,
        cycles: HashMap<String, CycleEntry>,
    ) {
        val isSpotting = type == "HKCategoryTypeIdentifierIntermenstrualBleeding"
        val flow = when {
            isSpotting -> 1
            else -> when (value) {
                "HKCategoryValueMenstrualFlowHeavy" -> 4
                "HKCategoryValueMenstrualFlowMedium" -> 3
                "HKCategoryValueMenstrualFlowLight" -> 2
                "HKCategoryValueMenstrualFlowUnspecified" -> 1
                "4" -> 4
                "3" -> 3
                "2" -> 2
                "1" -> 1
                else -> 0
            }
        }
        if (flow <= 0) return
        recordDates(startDate, endDate, maxDays = 14).forEach { date ->
            val key = date.toString()
            val old = cycles[key]
            val oldIsPeriod = old != null && old.flow > 0 && !CycleLogLogic.isIntermenstrualBleeding(old)
            val recordType = when {
                oldIsPeriod -> CycleEntry.RECORD_TYPE_PERIOD
                isSpotting -> CycleEntry.RECORD_TYPE_SPOTTING
                else -> CycleEntry.RECORD_TYPE_PERIOD
            }
            cycles[key] = CycleEntry(
                date = key,
                flow = maxOf(old?.flow ?: 0, flow),
                isPeriodStart = false,
                notes = old?.notes ?: if (isSpotting) CycleLogLogic.NOTE_INTERMENSTRUAL_BLEEDING else null,
                symptomsCsv = old?.symptomsCsv,
                source = SOURCE_APPLE,
                recordType = recordType,
            )
        }
    }

    private fun handleSleep(
        value: String?,
        startDate: String?,
        endDate: String?,
        sourceName: String?,
        device: String?,
        sleepSegments: MutableList<AppleSleepSegment>,
    ) {
        val stage = parseAppleSleepStage(value) ?: return
        val startMs = startDate?.epochMs() ?: return
        val endMs = endDate?.epochMs() ?: return
        if (endMs <= startMs) return
        sleepSegments += AppleSleepSegment(
            startEpochMs = startMs,
            endEpochMs = endMs,
            stage = stage,
            sourceKey = normalizeSourceKey(sourceName, device),
            sourcePriority = appleSourcePriority(sourceName, device),
        )
    }

    private fun DayAgg.toSnapshot(date: String): DailyHealthSnapshot? {
        val dedupedSteps = steps.deduplicatedSum().roundToLong()
        val dedupedDistance = distanceMeters.deduplicatedSum()
        val dedupedActiveCal = activeCalories.deduplicatedSum()
        val dedupedBasalCal = basalCalories.deduplicatedSum()
        val dedupedActiveMin = activeMinutes.deduplicatedSum().roundToLong()
        val dedupedFloors = floors.deduplicatedSum()

        val effectiveSteps = dedupedSteps.takeIf { it > 0L } ?: workoutSteps
        val effectiveDistance = dedupedDistance.takeIf { it > 0.0 } ?: workoutDistanceMeters
        val effectiveActiveCalories = dedupedActiveCal.takeIf { it > 0.0 } ?: workoutActiveCalories
        val effectiveActiveMinutes = dedupedActiveMin.takeIf { it > 0L } ?: workoutActiveMinutes
        val averageHr = hr.average()?.roundToInt()
            ?: if (workoutHrCount > 0) (workoutHrSum / workoutHrCount).roundToInt() else null
        val total = if (dedupedBasalCal > 0.0) effectiveActiveCalories + dedupedBasalCal else 0.0
        val snapshot = DailyHealthSnapshot(
            date = date,
            steps = effectiveSteps,
            distanceMeters = effectiveDistance.takeIf { it > 0.0 },
            activeCalories = effectiveActiveCalories.takeIf { it > 0.0 },
            totalCalories = total.takeIf { it > 0.0 },
            floorsClimbed = dedupedFloors.takeIf { it > 0.0 },
            activeMinutes = effectiveActiveMinutes.takeIf { it > 0L },
            avgHeartRate = averageHr,
            restingHeartRate = resting.average()?.roundToInt(),
            avgSpo2 = spo2.average()?.roundToInt(),
            avgRespiration = resp.average(),
            hrv = hrv.average()?.roundToInt(),
            weightKg = weightKg,
            updatedAtEpochMs = System.currentTimeMillis(),
            source = SOURCE_APPLE,
        )
        // 完全没有任何有效信号的天直接丢弃
        val hasData = snapshot.steps > 0 ||
            (snapshot.distanceMeters ?: 0.0) > 0.0 ||
            (snapshot.activeCalories ?: 0.0) > 0.0 ||
            (snapshot.activeMinutes ?: 0L) > 0L ||
            (snapshot.floorsClimbed ?: 0.0) > 0.0 ||
            snapshot.avgHeartRate != null ||
            snapshot.restingHeartRate != null ||
            snapshot.avgSpo2 != null ||
            snapshot.avgRespiration != null ||
            snapshot.hrv != null ||
            snapshot.weightKg != null
        return snapshot.takeIf { hasData }
    }

    /** 打开 export.xml 的输入流: zip 包则定位到 export.xml 条目, 否则当作 xml 直接读; 强制限制解压大小并可靠释放句柄。 */
    private fun openXmlStream(uri: Uri): InputStream {
        val raw = appContext.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("无法打开所选文件")
        return openXmlStreamFromRaw(raw, MAX_DECOMPRESSED_BYTES)
    }

    companion object {
        internal const val SOURCE_APPLE = "apple_health"
        private const val DB_BATCH_SIZE = 500
        internal const val MAX_DECOMPRESSED_BYTES = 512L * 1024L * 1024L // 512 MB
        internal const val SLEEP_GAP_THRESHOLD_MS = 90L * 60L * 1000L   // 90 分钟
    }
}

// ─── 文件内可测工具 ─────────────────────────────────────────────

internal enum class AppleSleepStage {
    DEEP,
    LIGHT,
    REM,
    AWAKE,
    IN_BED,
}

internal data class AppleSleepSegment(
    val startEpochMs: Long,
    val endEpochMs: Long,
    val stage: AppleSleepStage,
    val sourceKey: String,
    val sourcePriority: Int,
)

internal fun openXmlStreamFromRaw(
    raw: InputStream,
    maxDecompressedBytes: Long = AppleHealthImporter.MAX_DECOMPRESSED_BYTES,
): InputStream {
    val buffered = BufferedInputStream(raw)
    var zis: ZipInputStream? = null
    try {
        buffered.mark(4)
        val magic = ByteArray(4)
        val read = buffered.read(magic)
        buffered.reset()
        val isZip = read >= 2 && magic[0] == 'P'.code.toByte() && magic[1] == 'K'.code.toByte()
        if (!isZip) return LimitedInputStream(buffered, maxDecompressedBytes)

        zis = ZipInputStream(buffered)
        var entry = zis.nextEntry
        while (entry != null && (entry.isDirectory || !entry.name.endsWith("export.xml"))) {
            entry = zis.nextEntry
        }
        if (entry == null) {
            throw IllegalStateException("压缩包里找不到 export.xml")
        }
        // 此时 zis 已定位到 export.xml, 读取它会在该条目结束处返回 -1
        return LimitedInputStream(zis, maxDecompressedBytes)
    } catch (e: Throwable) {
        runCatching { zis?.close() }
        runCatching { buffered.close() }
        throw e
    }
}

internal class LimitedInputStream(
    private val delegate: InputStream,
    private val maxBytes: Long,
) : InputStream() {
    private var bytesRead = 0L

    override fun read(): Int {
        val b = delegate.read()
        if (b != -1) account(1L)
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val n = delegate.read(b, off, len)
        if (n > 0) account(n.toLong())
        return n
    }

    private fun account(delta: Long) {
        bytesRead += delta
        if (bytesRead > maxBytes) {
            throw IllegalStateException("导入文件体积超过安全上限 (${maxBytes / (1024L * 1024L)} MB)，已终止导入")
        }
    }

    override fun close() {
        delegate.close()
    }
}

/** 来源优先级: Apple Watch (3) > iPhone (2) > 第三方 (1)。 */
internal fun appleSourcePriority(sourceName: String?, device: String?): Int {
    val s = sourceName.orEmpty().lowercase(Locale.US)
    val d = device.orEmpty().lowercase(Locale.US)
    return when {
        "apple watch" in s || "apple watch" in d || "watch" in s || "watch" in d -> 3
        "iphone" in s || "iphone" in d -> 2
        else -> 1
    }
}

private fun normalizeSourceKey(sourceName: String?, device: String?): String {
    val cleanName = sourceName?.trim()?.lowercase(Locale.US).orEmpty()
    if (cleanName.isNotEmpty()) return cleanName
    val cleanDevice = device?.trim()?.lowercase(Locale.US).orEmpty()
    return cleanDevice.ifEmpty { "unknown" }
}

/**
 * 紧凑原始数组区间表: 按来源优先级 (Apple Watch > iPhone > 第三方) 对重叠时间窗去重求和。
 * 同一来源内不互相压制；低优先级来源若与高优先级来源已覆盖的时间段重叠，仅累加未覆盖比例。
 */
internal class IntervalList {
    private var size = 0
    private var starts = LongArray(0)
    private var ends = LongArray(0)
    private var values = DoubleArray(0)
    private var priorities = IntArray(0)
    private var sourceIds = IntArray(0)

    fun add(startMs: Long, endMs: Long, value: Double, priority: Int, sourceId: Int) {
        if (value <= 0.0) return
        if (size == starts.size) {
            val newCap = if (starts.isEmpty()) 8 else starts.size * 2
            starts = starts.copyOf(newCap)
            ends = ends.copyOf(newCap)
            values = values.copyOf(newCap)
            priorities = priorities.copyOf(newCap)
            sourceIds = sourceIds.copyOf(newCap)
        }
        starts[size] = startMs
        ends[size] = max(startMs, endMs)
        values[size] = value
        priorities[size] = priority
        sourceIds[size] = sourceId
        size++
    }

    fun deduplicatedSum(): Double {
        if (size == 0) return 0.0
        // 快速路径: 仅单一来源时直接求和, 无需区间合并。
        val firstSource = sourceIds[0]
        var singleSource = true
        for (i in 1 until size) {
            if (sourceIds[i] != firstSource) {
                singleSource = false
                break
            }
        }
        if (singleSource) {
            var sum = 0.0
            for (i in 0 until size) sum += values[i]
            return sum
        }

        // 按 (priority DESC, sourceId ASC) 分组处理。
        val indicesBySource = HashMap<Int, MutableList<Int>>()
        val priorityBySource = HashMap<Int, Int>()
        for (i in 0 until size) {
            val sid = sourceIds[i]
            indicesBySource.getOrPut(sid) { ArrayList() }.add(i)
            val prev = priorityBySource[sid] ?: 0
            if (priorities[i] > prev) priorityBySource[sid] = priorities[i]
        }
        val orderedSources = indicesBySource.keys.sortedWith(
            compareByDescending<Int> { priorityBySource[it] ?: 0 }.thenBy { it }
        )

        var covered = ArrayList<LongArray>()
        var total = 0.0

        for (sid in orderedSources) {
            val indices = indicesBySource[sid] ?: continue
            val newSpans = ArrayList<LongArray>(indices.size)
            for (idx in indices) {
                val s = starts[idx]
                val e = ends[idx]
                val v = values[idx]
                if (e <= s) {
                    if (!isPointCovered(s, covered)) total += v
                } else {
                    val uncovered = uncoveredMillis(s, e, covered)
                    if (uncovered > 0L) {
                        total += v * (uncovered.toDouble() / (e - s).toDouble())
                    }
                    newSpans.add(longArrayOf(s, e))
                }
            }
            if (newSpans.isNotEmpty()) {
                covered.addAll(newSpans)
                covered = mergeSpans(covered)
            }
        }
        return total
    }

    private fun isPointCovered(point: Long, covered: List<LongArray>): Boolean {
        for (span in covered) {
            if (point < span[0]) return false
            if (point in span[0]..span[1]) return true
        }
        return false
    }

    private fun uncoveredMillis(start: Long, end: Long, covered: List<LongArray>): Long {
        if (covered.isEmpty()) return end - start
        var coveredOverlap = 0L
        for (span in covered) {
            if (span[0] >= end) break
            if (span[1] <= start) continue
            val ovStart = max(start, span[0])
            val ovEnd = min(end, span[1])
            if (ovEnd > ovStart) coveredOverlap += (ovEnd - ovStart)
        }
        return (end - start - coveredOverlap).coerceAtLeast(0L)
    }

    private fun mergeSpans(spans: ArrayList<LongArray>): ArrayList<LongArray> {
        if (spans.size <= 1) return spans
        spans.sortWith(compareBy<LongArray> { it[0] }.thenBy { it[1] })
        val merged = ArrayList<LongArray>(spans.size)
        var curStart = spans[0][0]
        var curEnd = spans[0][1]
        for (i in 1 until spans.size) {
            val next = spans[i]
            if (next[0] <= curEnd) {
                curEnd = max(curEnd, next[1])
            } else {
                merged.add(longArrayOf(curStart, curEnd))
                curStart = next[0]
                curEnd = next[1]
            }
        }
        merged.add(longArrayOf(curStart, curEnd))
        return merged
    }
}

private fun parseAppleSleepStage(value: String?): AppleSleepStage? = when (value) {
    "HKCategoryValueSleepAnalysisAsleepDeep" -> AppleSleepStage.DEEP
    "HKCategoryValueSleepAnalysisAsleepREM" -> AppleSleepStage.REM
    "HKCategoryValueSleepAnalysisAsleepCore",
    "HKCategoryValueSleepAnalysisAsleepUnspecified",
    "HKCategoryValueSleepAnalysisAsleep" -> AppleSleepStage.LIGHT
    "HKCategoryValueSleepAnalysisAwake" -> AppleSleepStage.AWAKE
    "HKCategoryValueSleepAnalysisInBed" -> AppleSleepStage.IN_BED
    else -> null
}

private data class AppleSleepCandidate(
    val session: SleepSession,
    val sourcePriority: Int,
    val hasStages: Boolean,
    val sourceKey: String,
)

/**
 * 按来源分组、按 90 分钟间隔聚类 Apple 睡眠片段，再跨来源按优先级去重。
 * 这样夜间主睡眠与下午小睡会拆成两条独立会话，而同晚 Watch 分期睡眠会优先覆盖 iPhone InBed。
 */
internal fun clusterAppleSleepSegments(
    segments: List<AppleSleepSegment>,
    gapThresholdMs: Long = AppleHealthImporter.SLEEP_GAP_THRESHOLD_MS,
): List<SleepSession> {
    if (segments.isEmpty()) return emptyList()

    val candidates = mutableListOf<AppleSleepCandidate>()
    segments.groupBy { it.sourceKey }.forEach { (sourceKey, sourceSegments) ->
        val sorted = sourceSegments.sortedWith(compareBy<AppleSleepSegment> { it.startEpochMs }.thenBy { it.endEpochMs })
        val clusters = mutableListOf<MutableList<AppleSleepSegment>>()
        var currentCluster = mutableListOf<AppleSleepSegment>()
        var currentClusterEnd = Long.MIN_VALUE

        for (seg in sorted) {
            if (currentCluster.isEmpty()) {
                currentCluster.add(seg)
                currentClusterEnd = seg.endEpochMs
            } else if (seg.startEpochMs - currentClusterEnd > gapThresholdMs) {
                clusters.add(currentCluster)
                currentCluster = mutableListOf(seg)
                currentClusterEnd = seg.endEpochMs
            } else {
                currentCluster.add(seg)
                currentClusterEnd = max(currentClusterEnd, seg.endEpochMs)
            }
        }
        if (currentCluster.isNotEmpty()) clusters.add(currentCluster)

        val priority = sorted.maxOf { it.sourcePriority }
        for (cluster in clusters) {
            buildSleepCandidate(cluster, sourceKey, priority)?.let(candidates::add)
        }
    }

    // 跨来源重叠去重: 高优先级来源 (Watch > iPhone > 第三方) 与有分期数据优先。
    val ordered = candidates.sortedWith(
        compareByDescending<AppleSleepCandidate> { it.sourcePriority }
            .thenByDescending { it.hasStages }
            .thenByDescending { it.session.totalMinutes }
            .thenBy { it.session.startEpochMs }
    )
    val accepted = mutableListOf<AppleSleepCandidate>()
    for (candidate in ordered) {
        val overlapsHigherPriorityOtherSource = accepted.any { kept ->
            kept.sourceKey != candidate.sourceKey &&
                SessionDeduplicator.isSameSleepWindow(
                    kept.session.startEpochMs,
                    kept.session.endEpochMs,
                    candidate.session.startEpochMs,
                    candidate.session.endEpochMs,
                )
        }
        if (!overlapsHigherPriorityOtherSource) {
            accepted.add(candidate)
        }
    }
    return accepted.map { it.session }.sortedBy { it.startEpochMs }
}

private fun buildSleepCandidate(
    cluster: List<AppleSleepSegment>,
    sourceKey: String,
    priority: Int,
): AppleSleepCandidate? {
    var deep = 0L
    var light = 0L
    var rem = 0L
    var awake = 0L
    var inBed = 0L
    var allStart = Long.MAX_VALUE
    var allEnd = Long.MIN_VALUE
    var stagedStart = Long.MAX_VALUE
    var stagedEnd = Long.MIN_VALUE

    for (seg in cluster) {
        val minutes = (seg.endEpochMs - seg.startEpochMs) / 60_000L
        if (seg.startEpochMs < allStart) allStart = seg.startEpochMs
        if (seg.endEpochMs > allEnd) allEnd = seg.endEpochMs
        when (seg.stage) {
            AppleSleepStage.DEEP -> {
                deep += minutes
                if (seg.startEpochMs < stagedStart) stagedStart = seg.startEpochMs
                if (seg.endEpochMs > stagedEnd) stagedEnd = seg.endEpochMs
            }
            AppleSleepStage.LIGHT -> {
                light += minutes
                if (seg.startEpochMs < stagedStart) stagedStart = seg.startEpochMs
                if (seg.endEpochMs > stagedEnd) stagedEnd = seg.endEpochMs
            }
            AppleSleepStage.REM -> {
                rem += minutes
                if (seg.startEpochMs < stagedStart) stagedStart = seg.startEpochMs
                if (seg.endEpochMs > stagedEnd) stagedEnd = seg.endEpochMs
            }
            AppleSleepStage.AWAKE -> {
                awake += minutes
                if (seg.startEpochMs < stagedStart) stagedStart = seg.startEpochMs
                if (seg.endEpochMs > stagedEnd) stagedEnd = seg.endEpochMs
            }
            AppleSleepStage.IN_BED -> inBed += minutes
        }
    }

    var lightMin = light
    var asleep = deep + light + rem
    val hasAsleepSegments = asleep > 0L
    if (!hasAsleepSegments && inBed > 0L) {
        lightMin = inBed
        asleep = inBed
    }
    if (asleep <= 0L) return null
    val sessionStart = if (hasAsleepSegments && stagedStart != Long.MAX_VALUE) stagedStart else allStart
    val sessionEnd = if (hasAsleepSegments && stagedEnd != Long.MIN_VALUE) stagedEnd else allEnd
    if (sessionEnd <= sessionStart) return null

    val session = SleepSession(
        id = "apple_${sessionStart}_${sessionEnd}_${sourceKey.hashCode()}",
        startEpochMs = sessionStart,
        endEpochMs = sessionEnd,
        totalMinutes = asleep,
        deepMinutes = deep,
        lightMinutes = lightMin,
        remMinutes = rem,
        awakeMinutes = awake,
        source = AppleHealthImporter.SOURCE_APPLE,
    )
    return AppleSleepCandidate(
        session = session,
        sourcePriority = priority,
        hasStages = deep > 0L || rem > 0L || hasAsleepSegments,
        sourceKey = sourceKey,
    )
}

// Apple 日期形如 "2024-03-15 08:30:00 -0700"
private val APPLE_DATE_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XX", Locale.US)

private fun String.dayKey(): String? = if (length >= 10) substring(0, 10) else null

private fun String.epochMs(): Long? = try {
    OffsetDateTime.parse(this, APPLE_DATE_FMT).toInstant().toEpochMilli()
} catch (e: Exception) {
    null
}

private fun sessionDate(session: ExerciseSession): LocalDate? =
    runCatching {
        Instant.ofEpochMilli(session.startEpochMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
    }.getOrNull()

private fun recordDates(startDate: String?, endDate: String?, maxDays: Long): List<LocalDate> {
    val start = startDate?.dayKey()?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return emptyList()
    val end = endDate?.dayKey()?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: start
    val days = ChronoUnit.DAYS.between(start, end).coerceIn(0L, maxDays)
    return (0..days).map { start.plusDays(it) }
}

private fun Collection<CycleEntry>.markPeriodStarts(): List<CycleEntry> {
    val sorted = sortedBy { it.date }
    var previousPeriodDate: LocalDate? = null
    return sorted.map { entry ->
        val date = runCatching { LocalDate.parse(entry.date) }.getOrNull()
        val isIntermenstrual = CycleLogLogic.isIntermenstrualBleeding(entry)
        val isStart = if (date == null || isIntermenstrual) {
            false
        } else {
            val previous = previousPeriodDate
            previousPeriodDate = date
            previous == null || ChronoUnit.DAYS.between(previous, date) > 1
        }
        entry.copy(isPeriodStart = isStart)
    }
}

private fun appleWorkoutTypeKey(activityType: String): String {
    val key = activityType.removePrefix("HKWorkoutActivityType").lowercase(Locale.US)
    return when {
        key.contains("walking") -> "walking"
        key.contains("running") -> "running"
        key.contains("cycling") -> "cycling"
        key.contains("swimming") -> "pool_swimming"
        key.contains("hiking") -> "hiking"
        key.contains("traditionalstrength") ||
            key.contains("functionalstrength") ||
            key.contains("strength") -> "strength_training"
        key.contains("highintensity") ||
            key.contains("mixedcardio") ||
            key.contains("cross") ||
            key.contains("elliptical") ||
            key.contains("stairs") ||
            key.contains("rowing") -> "cardio_training"
        key.contains("yoga") || key.contains("pilates") || key.contains("flexibility") -> "yoga"
        else -> "other"
    }
}

private fun appleWorkoutLabel(activityType: String): String {
    val key = activityType.removePrefix("HKWorkoutActivityType").lowercase(Locale.US)
    return when {
        key.contains("walking") -> "步行"
        key.contains("running") -> "跑步"
        key.contains("cycling") -> "骑行"
        key.contains("swimming") -> "游泳"
        key.contains("hiking") -> "徒步"
        key.contains("traditionalstrength") || key.contains("functionalstrength") || key.contains("strength") -> "力量训练"
        key.contains("highintensity") -> "高强度间歇"
        key.contains("mixedcardio") || key.contains("cross") -> "有氧训练"
        key.contains("elliptical") -> "椭圆机"
        key.contains("stairs") -> "楼梯训练"
        key.contains("rowing") -> "划船"
        key.contains("yoga") -> "瑜伽"
        key.contains("pilates") -> "普拉提"
        key.contains("flexibility") -> "拉伸"
        else -> "运动"
    }
}

private fun toMeters(value: Double, unit: String?): Double = when (unit?.lowercase()) {
    "km" -> value * 1000.0
    "mi" -> value * 1609.344
    "m" -> value
    else -> value * 1000.0 // Apple 距离默认单位 km
}

private fun toKilocalories(value: Double, unit: String?): Double = when (unit?.lowercase(Locale.US)) {
    "kj" -> value * 0.239006
    "j" -> value * 0.000239006
    else -> value // Apple 的 Cal/kcal 都按千卡展示
}

private fun toMinutes(value: Double, unit: String?): Double = when (unit?.lowercase(Locale.US)) {
    "h", "hr", "hrs", "hour", "hours" -> value * 60.0
    "s", "sec", "secs", "second", "seconds" -> value / 60.0
    else -> value
}

private fun toMetersPerSecond(value: Double, unit: String?): Double = when (unit?.lowercase(Locale.US)) {
    "km/hr", "km/h", "kph" -> value / 3.6
    "mi/hr", "mph" -> value * 0.44704
    "m/min" -> value / 60.0
    else -> value
}

private fun toKilograms(value: Double, unit: String?): Double = when (unit?.lowercase()) {
    "lb" -> value * 0.453592
    "g" -> value / 1000.0
    "st" -> value * 6.35029
    else -> value // kg
}
