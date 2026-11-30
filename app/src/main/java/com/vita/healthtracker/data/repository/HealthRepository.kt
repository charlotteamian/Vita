package com.vita.healthtracker.data.repository

import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.room.withTransaction
import com.vita.healthtracker.data.healthconnect.HealthConnectManager
import com.vita.healthtracker.data.local.VitaDatabase
import com.vita.healthtracker.data.local.dao.BodyBatteryDao
import com.vita.healthtracker.data.local.dao.DailyHealthDao
import com.vita.healthtracker.data.local.dao.ExerciseDao
import com.vita.healthtracker.data.local.dao.GarminRawDao
import com.vita.healthtracker.data.local.dao.HeartRateDao
import com.vita.healthtracker.data.local.dao.SleepDao
import com.vita.healthtracker.data.local.dao.SyncMarkerDao
import com.vita.healthtracker.data.local.entity.BodyBatterySample
import com.vita.healthtracker.data.local.entity.DailyHealthSnapshot
import com.vita.healthtracker.data.local.entity.ExerciseSession
import com.vita.healthtracker.data.local.entity.GarminRawRecord
import com.vita.healthtracker.data.local.entity.HeartRateSample
import com.vita.healthtracker.data.local.entity.SleepSession
import com.vita.healthtracker.data.local.entity.SyncMarker
import com.vita.healthtracker.domain.SessionDeduplicator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HealthRepository(
    private val database: VitaDatabase,
    private val healthConnect: HealthConnectManager,
    private val dailyDao: DailyHealthDao,
    private val sleepDao: SleepDao,
    private val heartRateDao: HeartRateDao,
    private val exerciseDao: ExerciseDao,
    private val bodyBatteryDao: BodyBatteryDao,
    private val garminRawDao: GarminRawDao,
    private val syncDao: SyncMarkerDao,
) {

    private val dateFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun dailyRange(from: LocalDate, to: LocalDate): Flow<List<DailyHealthSnapshot>> =
        dailyDao.rangeFlow(from.format(dateFmt), to.format(dateFmt))

    fun latestDaily(): Flow<DailyHealthSnapshot?> = dailyDao.latestFlow()

    suspend fun saveDailySnapshot(snapshot: DailyHealthSnapshot) = dailyDao.upsert(snapshot)

    /**
     * 外部来源(如 Apple 健康导入)的日快照: 与已有数据按「每项取更有信息的值」合并,
     * 不会直接覆盖已存在的手表/Health Connect 数据。来源会被合并到 source 字段 (用 + 连接)。
     */
    suspend fun upsertDailyMerged(incoming: DailyHealthSnapshot) {
        database.withTransaction {
            val existing = dailyDao.forDate(incoming.date)
            dailyDao.upsert(existing?.mergeDaily(incoming) ?: incoming)
        }
    }

    suspend fun upsertDailyMergedAll(snapshots: List<DailyHealthSnapshot>) {
        if (snapshots.isEmpty()) return
        snapshots.chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
            database.withTransaction {
                chunk.forEach { incoming ->
                    val existing = dailyDao.forDate(incoming.date)
                    dailyDao.upsert(existing?.mergeDaily(incoming) ?: incoming)
                }
            }
        }
    }

    suspend fun saveSleepSessions(sessions: List<SleepSession>) {
        if (sessions.isEmpty()) return
        database.withTransaction {
            // 手动修正/删除过的记录优先: 外部同步不得覆盖或复活它们。
            // 按 id 和「修正前的原始时间窗」双重拦截——跨时区修正后, 佳明/HC 还会按原时间再发同一条。
            val protected = sleepDao.protectedSessions()
            val incoming = sessions.filter { s ->
                protected.none { p ->
                    p.id == s.id || SessionDeduplicator.isSameSleepWindow(
                        p.originalStartEpochMs ?: p.startEpochMs,
                        p.originalEndEpochMs ?: p.endEpochMs,
                        s.startEpochMs,
                        s.endEpochMs,
                    )
                }
            }
            if (incoming.isEmpty()) return@withTransaction
            val from = incoming.minOf { it.startEpochMs } - SLEEP_DUPLICATE_LOOKUP_PADDING_MS
            val to = incoming.maxOf { it.endEpochMs } + SLEEP_DUPLICATE_LOOKUP_PADDING_MS
            val protectedIds = protected.map { it.id }.toSet()
            // 修正过的记录不进合并池: 既不能被当成重复删掉, 也不能把外部数据合并进来。
            val candidates = (sleepDao.overlapping(from, to).filterNot { it.id in protectedIds } + incoming)
                .associateBy { it.id }
                .values
                .toList()
            val merged = SessionDeduplicator.mergeSleepSessions(candidates)
            if (merged.duplicateIds.isNotEmpty()) {
                merged.duplicateIds.toList().chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
                    sleepDao.deleteByIds(chunk)
                }
            }
            merged.sessions.chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
                sleepDao.upsertAll(chunk)
            }
        }
    }

    /**
     * 手动修正一条睡眠的时间 (典型场景: 跨时区旅行, 手表按出发地时区记录, 入睡时刻整段错位)。
     * 首次修正记住原始时间窗; 之后同步会跳过同 id / 同原始时间窗的外部记录, 修正不被冲掉。
     * 总时长按窗口增减同步调整 (纯平移则不变), 分期分钟保持原值。
     */
    suspend fun editSleepSession(id: String, newStartMs: Long, newEndMs: Long) {
        if (newEndMs <= newStartMs) return
        database.withTransaction {
            val current = sleepDao.byId(id) ?: return@withTransaction
            val deltaMinutes = ((newEndMs - newStartMs) - (current.endEpochMs - current.startEpochMs)) / 60_000L
            sleepDao.upsertAll(
                listOf(
                    current.copy(
                        startEpochMs = newStartMs,
                        endEpochMs = newEndMs,
                        totalMinutes = (current.totalMinutes + deltaMinutes).coerceAtLeast(1L),
                        isEdited = true,
                        isDeleted = false,
                        originalStartEpochMs = current.originalStartEpochMs ?: current.startEpochMs,
                        originalEndEpochMs = current.originalEndEpochMs ?: current.endEpochMs,
                    )
                )
            )
        }
    }

    /** 撤销手动修正/删除, 回到原始时间; 之后外部同步恢复正常合并。 */
    suspend fun restoreSleepSession(id: String) {
        database.withTransaction {
            val current = sleepDao.byId(id) ?: return@withTransaction
            val origStart = current.originalStartEpochMs ?: current.startEpochMs
            val origEnd = current.originalEndEpochMs ?: current.endEpochMs
            val deltaMinutes = ((origEnd - origStart) - (current.endEpochMs - current.startEpochMs)) / 60_000L
            sleepDao.upsertAll(
                listOf(
                    current.copy(
                        startEpochMs = origStart,
                        endEpochMs = origEnd,
                        totalMinutes = (current.totalMinutes + deltaMinutes).coerceAtLeast(1L),
                        isEdited = false,
                        isDeleted = false,
                        originalStartEpochMs = null,
                        originalEndEpochMs = null,
                    )
                )
            )
        }
    }

    /** 删除一条睡眠记录 (软删墓碑): 不再显示、不进统计, 重新同步也不会带回来。 */
    suspend fun deleteSleepSession(id: String) {
        database.withTransaction {
            val current = sleepDao.byId(id) ?: return@withTransaction
            sleepDao.upsertAll(
                listOf(
                    current.copy(
                        isDeleted = true,
                        originalStartEpochMs = current.originalStartEpochMs ?: current.startEpochMs,
                        originalEndEpochMs = current.originalEndEpochMs ?: current.endEpochMs,
                    )
                )
            )
        }
    }

    suspend fun forDate(date: LocalDate): DailyHealthSnapshot? =
        dailyDao.forDate(date.format(dateFmt))

    suspend fun deleteEmptyGarminSnapshots(from: LocalDate, to: LocalDate): Int =
        dailyDao.deleteEmptyGarminRows(from.format(dateFmt), to.format(dateFmt))

    suspend fun deleteEmptyDailySnapshots(from: LocalDate, to: LocalDate): Int =
        dailyDao.deleteEmptyRows(from.format(dateFmt), to.format(dateFmt))

    /** 清理 BMR-only 幽灵数据 (没戴表的日子佳明返回的恒定基础代谢)。见 #1/#2。 */
    suspend fun cleanupBmrOnlyGarmin(from: LocalDate, to: LocalDate): Int =
        dailyDao.deleteBmrOnlyGarminRows(from.format(dateFmt), to.format(dateFmt))

    /** 清理所有来源的 totalCalories-only 行, 防止基础代谢被当成真实卡路里数据。 */
    suspend fun cleanupBmrOnlyDaily(from: LocalDate, to: LocalDate): Int =
        dailyDao.deleteBmrOnlyRows(from.format(dateFmt), to.format(dateFmt))

    /** 仅刷新「上次同步时间」展示, 不影响 Health Connect 独立增量游标 ([SYNC_KEY_HEALTH_CONNECT])。 */
    suspend fun markSyncedAt(now: Instant = Instant.now()) {
        val existing = syncDao.get(SYNC_KEY_FULL)
        syncDao.upsert(
            SyncMarker(
                dataType = SYNC_KEY_FULL,
                lastSyncedThroughEpochMs = existing?.lastSyncedThroughEpochMs ?: now.toEpochMilli(),
                lastSyncedAtEpochMs = now.toEpochMilli(),
            )
        )
    }

    fun sleepRange(from: Instant, to: Instant): Flow<List<SleepSession>> =
        sleepDao.rangeFlow(from.toEpochMilli(), to.toEpochMilli())
            .map { list ->
                // 软删的不显示; 手动修正过的原样保留 (不参与展示层合并, 避免被外部记录的字段盖掉)。
                val (edited, external) = list.filterNot { it.isDeleted }.partition { it.isEdited }
                (SessionDeduplicator.dedupeSleepSessions(external) + edited).sortedBy { it.startEpochMs }
            }

    fun heartRateRange(from: Instant, to: Instant): Flow<List<HeartRateSample>> =
        heartRateDao.rangeFlow(from.toEpochMilli(), to.toEpochMilli())

    fun exerciseRange(from: Instant, to: Instant): Flow<List<ExerciseSession>> =
        exerciseDao.rangeFlow(from.toEpochMilli(), to.toEpochMilli())
            .map(SessionDeduplicator::dedupeExerciseSessions)

    suspend fun saveExerciseSessions(sessions: List<ExerciseSession>) {
        if (sessions.isEmpty()) return
        database.withTransaction {
            val existingById = sessions.map { it.id }
                .distinct()
                .chunked(SQLITE_BIND_CHUNK_SIZE)
                .flatMap { chunk -> exerciseDao.byIds(chunk) }
                .associateBy { it.id }
            val incoming = sessions.map { fresh ->
                val existing = existingById[fresh.id]
                if (existing?.isDeleted == true) {
                    existing
                } else {
                    fresh.copy(
                        customTitle = existing?.customTitle,
                        customCategory = existing?.customCategory,
                        note = existing?.note ?: fresh.note,
                        isDeleted = existing?.isDeleted ?: false,
                    )
                }
            }
            val from = incoming.minOf { it.startEpochMs } - EXERCISE_DUPLICATE_LOOKUP_PADDING_MS
            val to = incoming.maxOf { it.endEpochMs } + EXERCISE_DUPLICATE_LOOKUP_PADDING_MS
            val candidates = (exerciseDao.overlapping(from, to) + incoming)
                .associateBy { it.id }
                .values
                .toList()
            val merged = SessionDeduplicator.mergeExerciseSessions(candidates)
            if (merged.duplicateIds.isNotEmpty()) {
                merged.duplicateIds.toList().chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
                    exerciseDao.deleteByIds(chunk)
                }
            }
            merged.sessions.chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
                exerciseDao.upsertAll(chunk)
            }
        }
    }

    suspend fun updateExerciseUserFields(id: String, customTitle: String?, customCategory: String?, note: String?) {
        exerciseDao.updateUserFields(
            id = id,
            customTitle = customTitle?.trim()?.takeIf { it.isNotBlank() },
            customCategory = customCategory?.trim()?.takeIf { it.isNotBlank() },
            note = note?.trim()?.takeIf { it.isNotBlank() },
        )
    }

    suspend fun deleteExercise(id: String) {
        exerciseDao.markDeleted(id)
    }

    fun bodyBatteryRange(from: Instant, to: Instant): Flow<List<BodyBatterySample>> =
        bodyBatteryDao.rangeFlow(from.toEpochMilli(), to.toEpochMilli())

    suspend fun saveBodyBatterySamples(samples: List<BodyBatterySample>) {
        if (samples.isEmpty()) return
        samples.chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
            bodyBatteryDao.upsertAll(chunk)
        }
    }

    fun garminRawForDate(date: LocalDate): Flow<List<GarminRawRecord>> =
        garminRawDao.forDateFlow(date.format(dateFmt))

    suspend fun saveGarminRawRecords(records: List<GarminRawRecord>) {
        if (records.isEmpty()) return
        records.chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
            garminRawDao.upsertAll(chunk)
        }
    }

    suspend fun hasGarminRawRecords(date: LocalDate, domain: String): Boolean =
        garminRawDao.countForDateDomain(date.format(dateFmt), domain) > 0

    suspend fun garminRawCategoryKeys(date: LocalDate, domain: String): Set<String> =
        garminRawDao.categoryKeysForDateDomain(date.format(dateFmt), domain).toSet()

    suspend fun lastSyncedAt(): Instant? = syncDao.get(SYNC_KEY_FULL)?.lastSyncedAtEpochMs?.let(Instant::ofEpochMilli)

    fun observeLastSyncedAt(): Flow<Instant?> = syncDao.getFlow(SYNC_KEY_FULL).map { it?.lastSyncedAtEpochMs?.let(Instant::ofEpochMilli) }

    /** 增量同步: 从上次 Health Connect 游标 (或最多 90 天前) 拉到现在. 也可以强制指定起点. */
    suspend fun syncFromHealthConnect(
        zone: ZoneId = ZoneId.systemDefault(),
        forceStartFrom: Instant? = null,
    ): SyncOutcome {
        if (healthConnect.availability != HealthConnectManager.Availability.Installed) {
            return SyncOutcome.HealthConnectUnavailable
        }
        // 只要授权了任意一类读权限就放行(之前要求「全部」授权, 漏一项就整体不同步, 导致睡眠等读不到)。
        if (!healthConnect.hasAnyReadPermission()) return SyncOutcome.MissingPermission

        val now = Instant.now()
        // 使用独立于 SYNC_KEY_FULL 的 HC 游标: 先同步佳明再同步 HC 时不再跳过 HC 首次 90 天历史。
        val hcMarker = syncDao.get(SYNC_KEY_HEALTH_CONNECT)
        val defaultStart = now.minusSeconds(90L * 24 * 3600)
        val start = forceStartFrom ?: hcMarker?.lastSyncedThroughEpochMs?.let(Instant::ofEpochMilli) ?: defaultStart
        // 睡眠/运动/心率是「会话型」记录, 常在同步点之后才补录、且时间戳落在过去(如昨晚的睡眠今早才入库)。
        // 增量同步对这类记录要往前多回看几天, 否则会漏掉。upsert 以 HC 记录 id 去重, 重复读无害。
        val recordStart = start.minusSeconds(3L * 24 * 3600)

        // ---- 睡眠会话 ----
        val sleeps = healthConnect.readSleepSessions(recordStart, now).map { r ->
            val stages = r.stages
            SleepSession(
                id = r.metadata.id,
                startEpochMs = r.startTime.toEpochMilli(),
                endEpochMs = r.endTime.toEpochMilli(),
                totalMinutes = (r.endTime.toEpochMilli() - r.startTime.toEpochMilli()) / 60_000L,
                deepMinutes = stages.totalMinutes(SleepSessionRecord.STAGE_TYPE_DEEP),
                lightMinutes = stages.totalMinutes(SleepSessionRecord.STAGE_TYPE_LIGHT),
                remMinutes = stages.totalMinutes(SleepSessionRecord.STAGE_TYPE_REM),
                awakeMinutes = stages.totalMinutes(SleepSessionRecord.STAGE_TYPE_AWAKE) +
                    stages.totalMinutes(SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED),
                source = r.metadata.dataOrigin.packageName,
            )
        }
        saveSleepSessions(sleeps)

        // ---- 心率采样 (展开所有 sample) ----
        val hrSamples = healthConnect.readHeartRate(recordStart, now).flatMap { rec ->
            rec.samples.map { s ->
                HeartRateSample(
                    timeEpochMs = s.time.toEpochMilli(),
                    bpm = s.beatsPerMinute.toInt(),
                    source = rec.metadata.dataOrigin.packageName,
                )
            }
        }
        if (hrSamples.isNotEmpty()) {
            hrSamples.chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
                heartRateDao.upsertAll(chunk)
            }
        }

        // ---- 运动会话 ----
        val exercises = healthConnect.readExerciseSessions(recordStart, now).map { r ->
            ExerciseSession(
                id = r.metadata.id,
                type = r.exerciseType.toString(),
                name = r.title?.takeIf { it.isNotBlank() },
                note = r.notes?.takeIf { it.isNotBlank() },
                startEpochMs = r.startTime.toEpochMilli(),
                endEpochMs = r.endTime.toEpochMilli(),
                durationMinutes = ((r.endTime.toEpochMilli() - r.startTime.toEpochMilli()) / 60_000L).coerceAtLeast(0L),
                distanceMeters = null,
                activeCalories = null,
                avgHeartRate = null,
                maxHeartRate = null,
                source = r.metadata.dataOrigin.packageName,
            )
        }
        saveExerciseSessions(exercises)

        // ---- 按天聚合 + 心率/静息心率/体重/运动时长独立并集 ----
        val fromDate = start.atZone(zone).toLocalDate()
        val toDate = now.atZone(zone).toLocalDate()
        dailyDao.deleteEmptyRows(fromDate.format(dateFmt), toDate.format(dateFmt))
        dailyDao.deleteBmrOnlyRows(fromDate.format(dateFmt), toDate.format(dateFmt))

        val weightByDate = healthConnect.readWeight(recordStart, now)
            .groupBy { it.time.atZone(zone).toLocalDate() }
            .mapValues { (_, recs) -> recs.maxByOrNull { it.time }?.weight?.inKilograms?.takeIf { it > 0.0 } }

        val restingHrByDate = healthConnect.readRestingHeartRate(recordStart, now)
            .groupBy { it.time.atZone(zone).toLocalDate() }
            .mapValues { (_, recs) -> recs.maxByOrNull { it.time }?.beatsPerMinute?.toInt()?.takeIf { it > 0 } }

        val hrDates = hrSamples.mapTo(mutableSetOf()) {
            Instant.ofEpochMilli(it.timeEpochMs).atZone(zone).toLocalDate()
        }

        val activeMinutesByDate = exercises
            .groupBy { Instant.ofEpochMilli(it.startEpochMs).atZone(zone).toLocalDate() }
            .mapValues { (_, list) -> list.sumOf { it.durationMinutes.coerceAtLeast(0L) } }

        val dailyByDate = healthConnect.aggregateByDay(fromDate, toDate, zone).associateBy { it.date }

        val allDates = buildSet {
            addAll(dailyByDate.keys)
            addAll(hrDates)
            addAll(restingHrByDate.keys)
            addAll(weightByDate.keys)
            addAll(activeMinutesByDate.keys)
        }.sorted()

        val updatedAt = now.toEpochMilli()
        val snapshots = allDates.map { date ->
            val agg = dailyByDate[date]
            val dayStart = date.atStartOfDay(zone).toInstant()
            val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant()
            val avgHr = heartRateDao.averageBetween(dayStart.toEpochMilli(), dayEnd.toEpochMilli())
                ?.toInt()
                ?.takeIf { it > 0 }
            val resting = restingHrByDate[date]
                ?: heartRateDao.minBetween(dayStart.toEpochMilli(), dayEnd.toEpochMilli())
                    ?.toInt()
                    ?.takeIf { it > 0 }
            DailyHealthSnapshot(
                date = date.format(dateFmt),
                steps = agg?.steps ?: 0L,
                distanceMeters = agg?.distanceMeters?.takeIf { it > 0.0 },
                activeCalories = agg?.activeCalories?.takeIf { it > 0.0 },
                totalCalories = agg?.totalCalories?.takeIf { it > 0.0 },
                activeMinutes = activeMinutesByDate[date]?.takeIf { it > 0L },
                floorsClimbed = agg?.floorsClimbed?.takeIf { it > 0.0 },
                avgHeartRate = avgHr,
                restingHeartRate = resting,
                weightKg = weightByDate[date],
                updatedAtEpochMs = updatedAt,
            )
        }.filter { it.hasAnyData() }

        upsertDailyMergedAll(snapshots)

        syncDao.upsert(
            SyncMarker(
                dataType = SYNC_KEY_HEALTH_CONNECT,
                lastSyncedThroughEpochMs = now.toEpochMilli(),
                lastSyncedAtEpochMs = now.toEpochMilli(),
            )
        )
        markSyncedAt(now)
        return SyncOutcome.Synced(
            dailyCount = snapshots.size,
            sleepCount = sleeps.size,
            heartRateCount = hrSamples.size,
            exerciseCount = exercises.size,
        )
    }

    suspend fun insertMockData() {
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val dailyList = mutableListOf<DailyHealthSnapshot>()
        val sleepList = mutableListOf<SleepSession>()
        val exerciseList = mutableListOf<ExerciseSession>()
        val types = listOf(
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING.toString(),
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING.toString(),
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING.toString(),
        )

        for (i in 0..14) {
            val date = LocalDate.now().minusDays(i.toLong())
            val dateStr = date.format(dateFmt)
            val dayStart = date.atStartOfDay(zone).toInstant()

            dailyList.add(
                DailyHealthSnapshot(
                    date = dateStr,
                    steps = (3000..12000).random().toLong(),
                    distanceMeters = (2000..8000).random().toDouble(),
                    activeCalories = (100..500).random().toDouble(),
                    totalCalories = (1500..2500).random().toDouble(),
                    activeMinutes = (10..60).random().toLong(),
                    floorsClimbed = (0..10).random().toDouble(),
                    avgHeartRate = (60..90).random(),
                    restingHeartRate = (50..70).random(),
                    updatedAtEpochMs = now.toEpochMilli(),
                )
            )

            // Sleep around 10 PM
            val sleepStart = dayStart.minusSeconds(3600 * 2)
            val sleepEnd = sleepStart.plusSeconds(3600 * 7 + (0..3600).random().toLong())
            sleepList.add(
                SleepSession(
                    id = "mock_sleep_$i",
                    startEpochMs = sleepStart.toEpochMilli(),
                    endEpochMs = sleepEnd.toEpochMilli(),
                    totalMinutes = (sleepEnd.toEpochMilli() - sleepStart.toEpochMilli()) / 60000,
                    deepMinutes = (60..120).random().toLong(),
                    lightMinutes = (180..240).random().toLong(),
                    remMinutes = (40..90).random().toLong(),
                    awakeMinutes = (10..30).random().toLong(),
                    source = "Mock Data",
                )
            )

            // Exercise every other day
            if (i % 2 == 0) {
                val exStart = dayStart.plusSeconds(3600 * 18) // 6 PM
                val exDurationMin = (20..60).random().toLong()
                val exEnd = exStart.plusSeconds(exDurationMin * 60)
                exerciseList.add(
                    ExerciseSession(
                        id = "mock_ex_$i",
                        type = types.random(),
                        startEpochMs = exStart.toEpochMilli(),
                        endEpochMs = exEnd.toEpochMilli(),
                        durationMinutes = exDurationMin,
                        distanceMeters = exDurationMin * 100.0,
                        activeCalories = exDurationMin * 10.0,
                        avgHeartRate = (120..150).random(),
                        maxHeartRate = (150..180).random(),
                        source = "Mock Data",
                    )
                )
            }
        }
        dailyDao.upsertAll(dailyList)
        sleepDao.upsertAll(sleepList)
        saveExerciseSessions(exerciseList)

        markSyncedAt(now)
    }

    private fun List<SleepSessionRecord.Stage>.totalMinutes(stageType: Int): Long =
        filter { it.stage == stageType }
            .sumOf { (it.endTime.toEpochMilli() - it.startTime.toEpochMilli()) / 60_000L }

    private fun DailyHealthSnapshot.hasAnyData(): Boolean =
        steps > 0 ||
            (distanceMeters ?: 0.0) > 0.0 ||
            (activeCalories ?: 0.0) > 0.0 ||
            (activeMinutes ?: 0L) > 0L ||
            (floorsClimbed ?: 0.0) > 0.0 ||
            (avgHeartRate ?: 0) > 0 ||
            (restingHeartRate ?: 0) > 0 ||
            (avgStress ?: 0) > 0 ||
            (maxStress ?: 0) > 0 ||
            (avgSpo2 ?: 0) > 0 ||
            (avgRespiration ?: 0.0) > 0.0 ||
            (hrv ?: 0) > 0 ||
            (weightKg ?: 0.0) > 0.0

    private fun DailyHealthSnapshot.mergeDaily(incoming: DailyHealthSnapshot): DailyHealthSnapshot =
        mergeDailySnapshots(this, incoming)

    sealed interface SyncOutcome {
        data class Synced(
            val dailyCount: Int,
            val sleepCount: Int,
            val heartRateCount: Int,
            val exerciseCount: Int,
        ) : SyncOutcome
        data object HealthConnectUnavailable : SyncOutcome
        data object MissingPermission : SyncOutcome
    }

    companion object {
        const val SYNC_KEY_FULL = "full"
        const val SYNC_KEY_HEALTH_CONNECT = "health_connect"
        private const val SQLITE_BIND_CHUNK_SIZE = 500
        private const val SLEEP_DUPLICATE_LOOKUP_PADDING_MS = 30L * 60L * 1000L
        private const val EXERCISE_DUPLICATE_LOOKUP_PADDING_MS = 5L * 60L * 1000L

        internal fun mergeDailySnapshots(
            current: DailyHealthSnapshot,
            incoming: DailyHealthSnapshot,
            nowEpochMs: Long = System.currentTimeMillis(),
        ): DailyHealthSnapshot {
            fun maxLong(a: Long, b: Long): Long = maxOf(a, b)
            fun maxNullableDouble(a: Double?, b: Double?): Double? {
                val cur = a?.takeIf { it > 0.0 }
                val inc = b?.takeIf { it > 0.0 }
                return when {
                    cur != null && inc != null -> maxOf(cur, inc)
                    inc != null -> inc
                    else -> cur
                }
            }
            fun maxNullableLong(a: Long?, b: Long?): Long? {
                val cur = a?.takeIf { it > 0L }
                val inc = b?.takeIf { it > 0L }
                return when {
                    cur != null && inc != null -> maxOf(cur, inc)
                    inc != null -> inc
                    else -> cur
                }
            }
            fun preferPresent(a: Int?, b: Int?): Int? = b?.takeIf { it > 0 } ?: a?.takeIf { it > 0 }
            fun preferPresentDouble(a: Double?, b: Double?): Double? = b?.takeIf { it > 0.0 } ?: a?.takeIf { it > 0.0 }

            val mergedSource = (current.source.split("+") + incoming.source.split("+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString("+")

            val candidate = current.copy(
                steps = maxLong(current.steps, incoming.steps),
                distanceMeters = maxNullableDouble(current.distanceMeters, incoming.distanceMeters),
                activeCalories = maxNullableDouble(current.activeCalories, incoming.activeCalories),
                totalCalories = maxNullableDouble(current.totalCalories, incoming.totalCalories),
                activeMinutes = maxNullableLong(current.activeMinutes, incoming.activeMinutes),
                floorsClimbed = maxNullableDouble(current.floorsClimbed, incoming.floorsClimbed),
                avgHeartRate = preferPresent(current.avgHeartRate, incoming.avgHeartRate),
                restingHeartRate = preferPresent(current.restingHeartRate, incoming.restingHeartRate),
                avgStress = preferPresent(current.avgStress, incoming.avgStress),
                maxStress = preferPresent(current.maxStress, incoming.maxStress),
                bodyBatteryHigh = preferPresent(current.bodyBatteryHigh, incoming.bodyBatteryHigh),
                bodyBatteryLow = preferPresent(current.bodyBatteryLow, incoming.bodyBatteryLow),
                avgSpo2 = preferPresent(current.avgSpo2, incoming.avgSpo2),
                avgRespiration = preferPresentDouble(current.avgRespiration, incoming.avgRespiration),
                hrv = preferPresent(current.hrv, incoming.hrv),
                weightKg = preferPresentDouble(current.weightKg, incoming.weightKg),
                source = mergedSource,
            )
            return if (candidate != current) {
                candidate.copy(updatedAtEpochMs = nowEpochMs)
            } else {
                current
            }
        }
    }
}
