package com.mh.calorie.core.data.fasting

import com.mh.calorie.core.domain.repository.FastingRepository
import com.mh.calorie.core.model.FastingPlan
import com.mh.calorie.core.model.FastingSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 内存实现：先跑通流程，后面接 Room 只换这个类。
 *
 * 并发保护用 Mutex 而不是 synchronized：写方法都是 suspend，跑在协程里，
 * 用锁对象会阻塞线程池里的线程。
 */
@Singleton
class FastingRepositoryImpl @Inject constructor() : FastingRepository {

    private val mutex = Mutex()
    private val _sessions = MutableStateFlow<List<FastingSession>>(emptyList())
    private var nextId = 1L

    /** 状态流直接当出口，不做 map，因为 UI 需要的字段都在 session 里 */
    override fun observeAll(): Flow<List<FastingSession>> = _sessions.asStateFlow()

    override suspend fun start(plan: FastingPlan, startedAt: LocalDateTime) {
        mutex.withLock {
            // 同一时刻只能有一次「未结束」的断食，先结束旧的，避免统计重复
            val closed = _sessions.value.map { session ->
                if (session.endedAt == null && !session.cancelled) {
                    session.copy(endedAt = startedAt)
                } else session
            }
            _sessions.value = (closed + FastingSession(
                id = nextId++,
                plan = plan,
                startedAt = startedAt
            )).sortedByDescending { it.startedAt }
        }
    }

    override suspend fun end(at: LocalDateTime) {
        mutex.withLock {
            _sessions.value = _sessions.value.map { session ->
                if (session.endedAt == null && !session.cancelled) session.copy(endedAt = at)
                else session
            }.sortedByDescending { it.startedAt }
        }
    }

    override suspend fun cancelCurrent() {
        mutex.withLock {
            val current = _sessions.value.firstOrNull { it.endedAt == null && !it.cancelled }
                ?: return@withLock
            _sessions.value = _sessions.value.filterNot { it.id == current.id }
        }
    }

    override suspend fun remove(id: Long) {
        mutex.withLock {
            // 只删指定 id；用 filterNot 而不是重新赋值整个列表，避免误删并发写入的新会话
            _sessions.value = _sessions.value.filterNot { it.id == id }
        }
    }
}