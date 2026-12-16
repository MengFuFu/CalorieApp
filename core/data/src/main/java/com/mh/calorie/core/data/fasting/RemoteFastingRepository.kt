package com.mh.calorie.core.data.fasting

import com.mh.calorie.core.domain.repository.FastingRepository
import com.mh.calorie.core.model.FastingPlan
import com.mh.calorie.core.model.FastingSession
import com.mh.calorie.core.network.CalorieApi
import com.mh.calorie.core.network.FastingEndRequestDto
import com.mh.calorie.core.network.FastingSessionDto
import com.mh.calorie.core.network.FastingStartRequestDto
import com.mh.calorie.core.network.TokenStore
import com.mh.calorie.core.network.requireData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteFastingRepository @Inject constructor(
    private val api: CalorieApi,
    private val tokenStore: TokenStore
) : FastingRepository {

    private val mutex = Mutex()
    private val _sessions = MutableStateFlow<List<FastingSession>>(emptyList())
    private var nextLocalId = 1L

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            tokenStore.tokenFlow.collectLatest { token ->
                if (token.isNullOrBlank()) {
                    mutex.withLock { _sessions.value = emptyList() }
                } else {
                    refresh()
                }
            }
        }
    }

    override fun observeAll(): Flow<List<FastingSession>> = _sessions.asStateFlow()

    override suspend fun start(plan: FastingPlan, startedAt: LocalDateTime) {
        if (tokenStore.token().isNullOrBlank()) {
            startLocal(plan, startedAt)
            return
        }
        try {
            val dto = api.startFasting(
                FastingStartRequestDto(
                    plan = plan.name,
                    startedAt = startedAt.format(API_FORMAT)
                )
            ).requireData()
            val model = dto?.toModel() ?: return startLocal(plan, startedAt)
            mutex.withLock {
                val closed = _sessions.value.map { session ->
                    if (session.endedAt == null && !session.cancelled) {
                        session.copy(endedAt = startedAt)
                    } else session
                }
                _sessions.value = (closed + model).sortedByDescending { it.startedAt }
            }
        } catch (_: Exception) {
            startLocal(plan, startedAt)
        }
    }

    override suspend fun end(at: LocalDateTime) {
        if (tokenStore.token().isNullOrBlank()) {
            endLocal(at)
            return
        }
        try {
            val dto = api.endFasting(
                FastingEndRequestDto(endedAt = at.format(API_FORMAT))
            ).requireData()
            val model = dto?.toModel()
            if (model != null) updateOrAdd(model) else endLocal(at)
        } catch (_: Exception) {
            endLocal(at)
        }
    }

    override suspend fun cancelCurrent() {
        if (tokenStore.token().isNullOrBlank()) {
            cancelLocal()
            return
        }
        try {
            api.cancelCurrentFasting().requireData()
            cancelLocal()
        } catch (_: Exception) {
            cancelLocal()
        }
    }

    override suspend fun remove(id: Long) {
        if (tokenStore.token().isNullOrBlank()) {
            removeLocal(id)
            return
        }
        try {
            api.deleteFasting(id).requireData()
            removeLocal(id)
        } catch (_: Exception) {
            removeLocal(id)
        }
    }

    private suspend fun refresh() {
        try {
            val list = api.fastingSessions()
                .requireData()
                .orEmpty()
                .mapNotNull { it.toModel() }
            mutex.withLock {
                _sessions.value = list.sortedByDescending { it.startedAt }
            }
        } catch (_: Exception) {
            // 网络失败保留当前列表
        }
    }

    private suspend fun updateOrAdd(model: FastingSession) {
        mutex.withLock {
            val list = _sessions.value
            _sessions.value = if (list.any { it.id == model.id }) {
                list.map { if (it.id == model.id) model else it }
            } else {
                list + model
            }.sortedByDescending { it.startedAt }
        }
    }

    private suspend fun startLocal(plan: FastingPlan, startedAt: LocalDateTime) {
        mutex.withLock {
            val closed = _sessions.value.map { session ->
                if (session.endedAt == null && !session.cancelled) {
                    session.copy(endedAt = startedAt)
                } else session
            }
            _sessions.value = (closed + FastingSession(
                id = nextLocalId++,
                plan = plan,
                startedAt = startedAt
            )).sortedByDescending { it.startedAt }
        }
    }

    private suspend fun endLocal(at: LocalDateTime) {
        mutex.withLock {
            _sessions.value = _sessions.value.map { session ->
                if (session.endedAt == null && !session.cancelled) {
                    session.copy(endedAt = at)
                } else session
            }.sortedByDescending { it.startedAt }
        }
    }

    private suspend fun cancelLocal() {
        mutex.withLock {
            val current = _sessions.value.firstOrNull { it.endedAt == null && !it.cancelled }
                ?: return@withLock
            _sessions.value = _sessions.value.filterNot { it.id == current.id }
        }
    }

    private suspend fun removeLocal(id: Long) {
        mutex.withLock {
            _sessions.value = _sessions.value.filterNot { it.id == id }
        }
    }

    private fun FastingSessionDto.toModel(): FastingSession? {
        val sessionId = id ?: return null
        val fastingPlan = FastingPlan.entries.firstOrNull { it.name == plan } ?: return null
        val start = try {
            LocalDateTime.parse(startedAt, API_FORMAT)
        } catch (_: Exception) {
            return null
        }
        val end = endedAt?.let {
            try {
                LocalDateTime.parse(it, API_FORMAT)
            } catch (_: Exception) {
                return null
            }
        }
        return FastingSession(
            id = sessionId,
            plan = fastingPlan,
            startedAt = start,
            endedAt = end,
            cancelled = cancelled
        )
    }

    private companion object {
        val API_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    }
}