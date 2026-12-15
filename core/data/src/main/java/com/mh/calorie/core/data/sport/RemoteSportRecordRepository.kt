package com.mh.calorie.core.data.sport

import com.mh.calorie.core.domain.repository.SportRecordRepository
import com.mh.calorie.core.model.SportRecord
import com.mh.calorie.core.network.CalorieApi
import com.mh.calorie.core.network.SportRecordDto
import com.mh.calorie.core.network.SportRecordRequestDto
import com.mh.calorie.core.network.TokenStore
import com.mh.calorie.core.network.requireData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteSportRecordRepository @Inject constructor(
    private val api: CalorieApi,
    private val tokenStore: TokenStore
) : SportRecordRepository {

    private val mutex = Mutex()
    private val _records = MutableStateFlow<List<SportRecord>>(emptyList())

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            // 持续监听登录状态变化，自动触发动作（登录拉数据、退出清空）
            tokenStore.tokenFlow.collectLatest { token ->
                if (token.isNullOrBlank()) {
                    mutex.withLock { _records.value = emptyList() }
                } else {
                    refresh()
                }
            }
        }
    }

    override fun observeAll(): Flow<List<SportRecord>> = _records.asStateFlow()

    override suspend fun add(
        recordedAt: LocalDateTime,
        name: String,
        quantity: Float,
        unitLabel: String,
        kcal: Float
    ) {
        if (tokenStore.token().isNullOrBlank()) {
            addLocal(recordedAt, name, quantity, unitLabel, kcal)
            return
        }
        try {
            val dto = api.addSport(
                SportRecordRequestDto(
                    recordedAt = recordedAt.format(API_FORMAT),
                    name = name,
                    quantity = quantity.toDouble(),
                    unitLabel = unitLabel,
                    kcal = kcal.toDouble()
                )
            ).requireData()
            val model = dto?.toModel() ?: return
            mutex.withLock {
                _records.value = (_records.value + model).sortedBy { it.recordedAt }
            }
        } catch (_: Exception) {
            addLocal(recordedAt, name, quantity, unitLabel, kcal)
        }
    }

    private suspend fun refresh() {
        try {
            val list = api.sportRecords()
                .requireData()
                .orEmpty()
                .mapNotNull { it.toModel() }
            mutex.withLock {
                _records.value = list.sortedBy { it.recordedAt }
            }
        } catch (_: Exception) {
            // 网络失败保留当前列表，不覆盖成空
        }
    }

    private suspend fun addLocal(
        recordedAt: LocalDateTime,
        name: String,
        quantity: Float,
        unitLabel: String,
        kcal: Float
    ) {
        mutex.withLock {
            _records.update { list ->
                var at = recordedAt
                while (list.any { it.recordedAt == at }) at = at.plusSeconds(1)
                (list + SportRecord(at, name, quantity, unitLabel, kcal))
                    .sortedBy { it.recordedAt }
            }
        }
    }

    private fun SportRecordDto.toModel(): SportRecord? {
        val time = try {
            LocalDateTime.parse(recordedAt, API_FORMAT)
        } catch (_: Exception) {
            return null
        }
        return SportRecord(
            recordedAt = time,
            name = name,
            quantity = quantity.toFloat(),
            unitLabel = unitLabel,
            kcal = kcal.toFloat()
        )
    }

    private companion object {
        val API_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    }
}