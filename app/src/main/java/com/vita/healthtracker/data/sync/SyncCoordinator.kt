package com.vita.healthtracker.data.sync

import android.content.Context
import com.vita.healthtracker.data.garmin.GarminAuthClient
import com.vita.healthtracker.data.garmin.GarminSyncManager
import com.vita.healthtracker.data.garmin.GarminSyncResult
import com.vita.healthtracker.data.repository.CycleRepository
import com.vita.healthtracker.data.repository.HealthRepository
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 同步范围选项 (今日页 / 账号页共用)。days = null 表示增量。 */
enum class SyncScope(val label: String, val days: Long?) {
    Week("最近一周", 7L),
    Month("最近一月", 31L),
    Year("最近一年", 365L),
    All("全部 (从有数据开始)", 3650L),
}

/** 同步全局状态, 由 UI 观察。 */
data class SyncUiStatus(
    val running: Boolean = false,
    val source: String = "",          // "garmin" / "health_connect" / ""
    val domain: String? = null,
    val processed: Int = 0,
    val total: Int = 0,
    val phase: String = "",
    val savedDaily: Int = 0,
    val message: String? = null,
) {
    val fraction: Float
        get() = if (total <= 0) 0f else (processed.toFloat() / total).coerceIn(0f, 1f)
}

/**
 * 应用级同步协调器。
 *
 * 关键点:
 *  - 运行在传入的应用作用域 [scope] 上, 不随任何 ViewModel 销毁而取消。
 *  - 使用共享 [syncMutex] 与后台 SyncWorker 串行化同步，防止跨区服 token 互相覆盖。
 *  - 每次运行分配独立 generation + activeJob 守卫：取消后立即重启新同步时，旧协程收尾
 *    不会清空新同步状态或停掉新同步的前台服务。
 */
class SyncCoordinator(
    private val context: Context,
    private val scope: CoroutineScope,
    private val healthRepo: HealthRepository,
    private val cycleRepo: CycleRepository,
    private val garminAuthClient: GarminAuthClient,
    private val garminSyncManager: GarminSyncManager,
    private val syncMutex: SyncMutex = SyncMutex(),
) {
    private val _status = MutableStateFlow(SyncUiStatus())
    val status: StateFlow<SyncUiStatus> = _status.asStateFlow()

    val isRunning: Boolean get() = _status.value.running

    private val stateLock = Any()
    private val runIdGenerator = AtomicLong(0L)
    private var activeRunId: Long = 0L
    private var activeJob: Job? = null

    /**
     * 启动一次同步。重复调用在运行中会被忽略。
     * @param days   回溯天数; null = 增量 (佳明默认 7 天, HC 走上次终点)。
     * @param refreshGarminDetails 手动从首页触发时刷新完整 Garmin raw 明细，而不是只补缺失接口。
     */
    fun start(
        days: Long?,
        includeGarmin: Boolean = true,
        includeHealthConnect: Boolean = true,
        refreshGarminDetails: Boolean = false,
    ) {
        launchGuardedRun(initialStatus = SyncUiStatus(running = true, phase = "同步中")) { runId, currentJob ->
            val messages = mutableListOf<String>()
            syncMutex.withLock {
                if (includeGarmin) {
                    val domains = garminAuthClient.loggedDomains()
                    if (domains.isNotEmpty()) {
                        val toDate = LocalDate.now()
                        val fromDate = toDate.minusDays(days ?: 7L)
                        domains.forEach { domain ->
                            garminAuthClient.activateDomain(domain)
                            runCatching { healthRepo.cleanupBmrOnlyGarmin(fromDate, toDate) }
                                .onFailure { if (it is CancellationException) throw it }
                            runCatching { healthRepo.cleanupBmrOnlyDaily(fromDate, toDate) }
                                .onFailure { if (it is CancellationException) throw it }
                            val result = garminSyncManager.syncAll(
                                fromDate = fromDate,
                                toDate = toDate,
                                forceRefreshRaw = refreshGarminDetails,
                                backfillMissingRaw = true,
                            ) { p ->
                                updateStatusIfCurrent(runId, currentJob) { current ->
                                    current.copy(
                                        running = true,
                                        source = "garmin",
                                        domain = p.domain,
                                        processed = p.processedDays,
                                        total = p.totalDays,
                                        phase = "${label(p.domain)}同步中",
                                        savedDaily = p.savedDailyCount,
                                    )
                                }
                            }
                            messages.add(garminMessage(result, domain))
                        }
                    }
                }
                if (includeHealthConnect) {
                    updateStatusIfCurrent(runId, currentJob) { current ->
                        current.copy(
                            running = true,
                            source = "health_connect",
                            domain = null,
                            phase = "同步 Health Connect…",
                        )
                    }
                    val forceStart = days?.let { Instant.now().minusSeconds(it * 24 * 3600) }
                    val outcome = healthRepo.syncFromHealthConnect(forceStartFrom = forceStart)
                    runCatching { cycleRepo.syncFromHealthConnect() }
                        .onFailure { if (it is CancellationException) throw it }
                    hcMessage(outcome)?.let(messages::add)
                }
                healthRepo.markSyncedAt()
            }
            SyncUiStatus(
                running = false,
                message = messages.filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "同步完成" },
            )
        }
    }

    /** 只同步单个 Garmin 区服, 用于账号授权页每个区服旁边的同步按钮。 */
    fun startGarminDomain(domain: String, days: Long?) {
        launchGuardedRun(
            initialStatus = SyncUiStatus(running = true, source = "garmin", domain = domain, phase = "同步中"),
            errorPrefix = "${label(domain)} 同步出错",
        ) { runId, currentJob ->
            syncMutex.withLock {
                if (!garminAuthClient.isLogged(domain)) {
                    return@withLock SyncUiStatus(running = false, message = "${label(domain)} 尚未登录")
                }
                garminAuthClient.activateDomain(domain)
                val toDate = LocalDate.now()
                val fromDate = toDate.minusDays(days ?: 7L)
                runCatching { healthRepo.cleanupBmrOnlyGarmin(fromDate, toDate) }
                    .onFailure { if (it is CancellationException) throw it }
                runCatching { healthRepo.cleanupBmrOnlyDaily(fromDate, toDate) }
                    .onFailure { if (it is CancellationException) throw it }
                val result = garminSyncManager.syncAll(
                    fromDate = fromDate,
                    toDate = toDate,
                    backfillMissingRaw = true,
                ) { p ->
                    updateStatusIfCurrent(runId, currentJob) { current ->
                        current.copy(
                            running = true,
                            source = "garmin",
                            domain = p.domain,
                            processed = p.processedDays,
                            total = p.totalDays,
                            phase = "${label(p.domain)}同步中",
                            savedDaily = p.savedDailyCount,
                        )
                    }
                }
                healthRepo.markSyncedAt()
                SyncUiStatus(running = false, message = garminMessage(result, domain))
            }
        }
    }

    /** 立即停止当前同步。 */
    fun stop() {
        val jobToCancel = synchronized(stateLock) {
            val current = activeJob
            activeJob = null
            activeRunId = runIdGenerator.incrementAndGet()
            if (_status.value.running) {
                _status.value = SyncUiStatus(running = false, message = "已停止同步")
            }
            current
        }
        jobToCancel?.cancel()
        stopForegroundServiceSafely()
    }

    fun clearMessage() {
        synchronized(stateLock) {
            if (!_status.value.running) _status.value = _status.value.copy(message = null)
        }
    }

    private fun launchGuardedRun(
        initialStatus: SyncUiStatus,
        errorPrefix: String = "同步出错",
        block: suspend (runId: Long, job: Job) -> SyncUiStatus,
    ) {
        val runId = synchronized(stateLock) {
            if (activeJob?.isActive == true && _status.value.running) return
            val nextId = runIdGenerator.incrementAndGet()
            activeRunId = nextId
            _status.value = initialStatus
            nextId
        }
        startForegroundServiceSafely()

        var jobRef: Job? = null
        val newJob = scope.launch(start = CoroutineStart.LAZY) {
            val thisJob = requireNotNull(jobRef)
            try {
                val finalStatus = block(runId, thisJob)
                finishRun(runId, thisJob, finalStatus)
            } catch (e: CancellationException) {
                finishRun(runId, thisJob, SyncUiStatus(running = false, message = "已停止同步"))
                // 主动停止已在 finishRun 中处理完毕。
            } catch (e: Exception) {
                finishRun(
                    runId,
                    thisJob,
                    SyncUiStatus(
                        running = false,
                        message = "$errorPrefix: ${e.message ?: e::class.java.simpleName}",
                    ),
                )
            }
        }
        jobRef = newJob
        val started = synchronized(stateLock) {
            if (activeRunId == runId) {
                activeJob = newJob
                true
            } else {
                false
            }
        }
        if (started) {
            newJob.start()
        } else {
            newJob.cancel()
        }
    }

    private fun updateStatusIfCurrent(
        runId: Long,
        job: Job,
        transform: (SyncUiStatus) -> SyncUiStatus,
    ) {
        synchronized(stateLock) {
            if (activeRunId == runId && activeJob === job) {
                _status.value = transform(_status.value)
            }
        }
    }

    private fun finishRun(runId: Long, job: Job, finalStatus: SyncUiStatus) {
        val shouldStopService = synchronized(stateLock) {
            if (activeRunId == runId && activeJob === job) {
                activeJob = null
                _status.value = finalStatus
                true
            } else {
                false
            }
        }
        if (shouldStopService) {
            stopForegroundServiceSafely()
        }
    }

    private fun startForegroundServiceSafely() {
        runCatching { GarminSyncForegroundService.start(context) }
    }

    private fun stopForegroundServiceSafely() {
        runCatching { GarminSyncForegroundService.stop(context) }
    }

    private fun garminMessage(result: GarminSyncResult, domain: String): String = when {
        result.stoppedByAuth -> "${label(domain)} 授权失效, 请重新登录"
        result.lastError != null -> "${label(domain)} 同步中断: ${result.lastError}"
        result.savedDailyCount > 0 || result.savedExerciseCount > 0 || result.savedRawCount > 0 ->
            "${label(domain)} 写入/更新 ${result.savedDailyCount} 天 / ${result.savedExerciseCount} 次活动 / ${result.savedRawCount} 类 Garmin 数据"
        else -> "${label(domain)} 无新数据"
    }

    private fun hcMessage(outcome: HealthRepository.SyncOutcome): String? = when (outcome) {
        is HealthRepository.SyncOutcome.Synced ->
            "Health Connect 更新 ${outcome.dailyCount} 天 / ${outcome.sleepCount} 睡眠"
        // 没装 HC / 没授权时不提示, 避免对只用佳明的用户造成噪音。
        HealthRepository.SyncOutcome.HealthConnectUnavailable -> null
        HealthRepository.SyncOutcome.MissingPermission -> null
    }

    private fun label(domain: String): String = when (domain) {
        "garmin.cn" -> "国区"
        "garmin.com" -> "国际区"
        else -> domain
    }
}
