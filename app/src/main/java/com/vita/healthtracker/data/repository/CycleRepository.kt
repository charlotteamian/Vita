package com.vita.healthtracker.data.repository

import androidx.health.connect.client.records.MenstruationFlowRecord
import com.vita.healthtracker.data.healthconnect.HealthConnectManager
import com.vita.healthtracker.data.local.dao.CycleDao
import com.vita.healthtracker.data.local.entity.CycleEntry
import com.vita.healthtracker.domain.CycleLogLogic
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.Flow

class CycleRepository(
    private val dao: CycleDao,
    private val healthConnect: HealthConnectManager,
) {
    private val fmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun observeAll(): Flow<List<CycleEntry>> = dao.allDescFlow()

    fun observeRange(from: LocalDate, to: LocalDate): Flow<List<CycleEntry>> =
        dao.rangeFlow(from.format(fmt), to.format(fmt))

    suspend fun hasPeriodOn(date: LocalDate): Boolean {
        val entry = dao.forDate(date.format(fmt)) ?: return false
        return entry.flow > 0 && !CycleLogLogic.isIntermenstrualBleeding(entry)
    }

    suspend fun upsert(entry: CycleEntry) {
        dao.upsert(entry)
        // 同步写回 Health Connect (除了已经从 HC 拉来的); 使用确定性 clientRecordId 避免重复写入。
        if (entry.source == "manual") {
            val clientRecordId = clientRecordIdForDate(entry.date)
            if (entry.flow > 0 && !CycleLogLogic.isIntermenstrualBleeding(entry)) {
                val day = LocalDate.parse(entry.date)
                val zone = ZoneId.systemDefault()
                val start = day.atStartOfDay(zone).toInstant()
                val flow = when (entry.flow) {
                    1, 2 -> MenstruationFlowRecord.FLOW_LIGHT
                    3 -> MenstruationFlowRecord.FLOW_MEDIUM
                    4 -> MenstruationFlowRecord.FLOW_HEAVY
                    else -> MenstruationFlowRecord.FLOW_LIGHT
                }
                healthConnect.writeMenstruationFlow(
                    listOf(
                        MenstruationFlowRecord(
                            time = start,
                            zoneOffset = ZoneOffset.from(start.atZone(zone)),
                            flow = flow,
                            metadata = HealthConnectManager.manualEntryMetadata(
                                clientRecordId = clientRecordId,
                            ),
                        )
                    )
                )
            } else {
                healthConnect.deleteMenstruationByClientRecordId(clientRecordId)
            }
        }
    }

    /**
     * 外部导入 (Apple / Garmin / HC) 只补充周期数据, 不覆盖用户在 Vita 里手动改过的日期。
     * 合并外部数据时保留已有的 isPeriodStart = true 标记，不盲目写回 false。
     */
    suspend fun upsertExternalPreservingManual(entries: List<CycleEntry>) {
        if (entries.isEmpty()) return
        val existing = dao.all().associateBy { it.date }
        val merged = entries.mapNotNull { incoming ->
            val old = existing[incoming.date]
            when {
                old?.source == "manual" -> null
                old == null -> incoming
                else -> {
                    val oldIsSpotting = CycleLogLogic.isIntermenstrualBleeding(old)
                    val incomingIsSpotting = CycleLogLogic.isIntermenstrualBleeding(incoming)
                    val mergedRecordType = when {
                        !oldIsSpotting && old.flow > 0 -> CycleEntry.RECORD_TYPE_PERIOD
                        !incomingIsSpotting && incoming.flow > 0 -> CycleEntry.RECORD_TYPE_PERIOD
                        oldIsSpotting || incomingIsSpotting -> CycleEntry.RECORD_TYPE_SPOTTING
                        else -> incoming.recordType
                    }
                    incoming.copy(
                        flow = maxOf(old.flow, incoming.flow),
                        isPeriodStart = old.isPeriodStart || incoming.isPeriodStart,
                        notes = old.notes ?: incoming.notes,
                        symptomsCsv = old.symptomsCsv ?: incoming.symptomsCsv,
                        recordType = mergedRecordType,
                    )
                }
            }
        }
        if (merged.isNotEmpty()) {
            merged.chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
                dao.upsertAll(chunk)
            }
        }
    }

    /**
     * 把 Health Connect 月经数据拉进本地。
     * 经由 [upsertExternalPreservingManual] 合并: 手动记录的经量/症状/起始日标记不会被外部数据覆盖。
     */
    suspend fun syncFromHealthConnect(zone: ZoneId = ZoneId.systemDefault()) {
        if (healthConnect.availability != HealthConnectManager.Availability.Installed) return
        val now = Instant.now()
        val from = now.minusSeconds(365L * 24 * 3600)

        val flowRecords = healthConnect.readMenstruationFlow(from, now)
        val periodRecords = healthConnect.readMenstruationPeriods(from, now)

        val byDate = mutableMapOf<String, CycleEntry>()
        flowRecords.forEach { r ->
            val d = r.time.atZone(zone).toLocalDate().format(fmt)
            val severity = when (r.flow) {
                MenstruationFlowRecord.FLOW_HEAVY -> 4
                MenstruationFlowRecord.FLOW_MEDIUM -> 3
                MenstruationFlowRecord.FLOW_LIGHT -> 2
                else -> 1
            }
            val existing = byDate[d]
            byDate[d] = CycleEntry(
                date = d,
                flow = maxOf(existing?.flow ?: 0, severity),
                isPeriodStart = existing?.isPeriodStart ?: false,
                source = "health_connect",
                recordType = CycleEntry.RECORD_TYPE_PERIOD,
            )
        }
        // 将 MenstruationPeriodRecord 按 startTime..endTime 逐日展开，不再只记首日。
        periodRecords.forEach { p ->
            val startDate = p.startTime.atZone(zone).toLocalDate()
            val adjustedEnd = if (p.endTime.isAfter(p.startTime)) p.endTime.minusNanos(1) else p.endTime
            val rawEndDate = adjustedEnd.atZone(zone).toLocalDate()
            val endDate = if (rawEndDate.isBefore(startDate)) startDate else rawEndDate
            val spanDays = ChronoUnit.DAYS.between(startDate, endDate).coerceIn(0L, MAX_PERIOD_EXPAND_DAYS)
            for (offset in 0L..spanDays) {
                val key = startDate.plusDays(offset).format(fmt)
                val existing = byDate[key]
                val isStart = offset == 0L
                byDate[key] = if (existing != null) {
                    existing.copy(
                        flow = existing.flow.coerceAtLeast(2),
                        isPeriodStart = existing.isPeriodStart || isStart,
                        recordType = CycleEntry.RECORD_TYPE_PERIOD,
                    )
                } else {
                    CycleEntry(
                        date = key,
                        flow = 2,
                        isPeriodStart = isStart,
                        source = "health_connect",
                        recordType = CycleEntry.RECORD_TYPE_PERIOD,
                    )
                }
            }
        }
        upsertExternalPreservingManual(byDate.values.toList())
    }

    suspend fun delete(date: String) {
        dao.deleteForDate(date)
        healthConnect.deleteMenstruationByClientRecordId(clientRecordIdForDate(date))
    }

    companion object {
        private const val SQLITE_BIND_CHUNK_SIZE = 500
        private const val MAX_PERIOD_EXPAND_DAYS = 31L

        fun clientRecordIdForDate(date: String): String = "vita-cycle-$date"
    }
}
