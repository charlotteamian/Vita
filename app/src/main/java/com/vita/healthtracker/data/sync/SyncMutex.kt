package com.vita.healthtracker.data.sync

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 全局同步互斥锁: 串行化手动同步 ([SyncCoordinator]) 与后台定时同步 ([com.vita.healthtracker.data.worker.SyncWorker]),
 * 避免并发调用 GarminAuthClient.activateDomain(...) 导致跨区服 token / cookie 错乱。
 */
class SyncMutex {
    private val mutex = Mutex()

    val isLocked: Boolean
        get() = mutex.isLocked

    suspend fun <T> withLock(owner: Any? = null, action: suspend () -> T): T =
        mutex.withLock(owner) { action() }
}
