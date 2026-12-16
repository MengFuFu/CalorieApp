package com.mh.calorie.core.data.water

import com.mh.calorie.core.domain.repository.WaterRepository
import com.mh.calorie.core.model.WaterRecord
import com.mh.calorie.core.network.CalorieApi
import com.mh.calorie.core.network.TokenStore
import com.mh.calorie.core.network.WaterRecordDto
import com.mh.calorie.core.network.WaterRecordRequestDto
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
class RemoteWaterRepository @Inject constructor(
    private val api: CalorieApi,
    private val tokenStore: TokenStore
) : WaterRepository {

    private val mutex = Mutex()
    private val _records = MutableStateFlow<List<WaterRecord>>(emptyList())
    private val _goalMl = MutableStateFlow(DEFAULT_GOAL_ML)

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            tokenStore.tokenFlow.collectLatest { token ->
                if (token.isNullOrBlank()) {
                    mutex.withLock {
                        _records.value = emptyList()
                        _goalMl.value = DEFAULT_GOAL_ML
                    }
                } else {
                    refresh()
                }
            }
        }
    }

    override fun observeAll(): Flow<List<WaterRecord>> = _records.asStateFlow()

    override fun observeGoalMl(): Flow<Int> = _goalMl.asStateFlow()

    override suspend fun add(recordedAt: LocalDateTime, ml: Int, ratio: Int) {
        if (tokenStore.token().isNullOrBlank()) {
            addLocal(recordedAt, ml, ratio)
            return
        }
        try {
            val dto = api.addWater(
                WaterRecordRequestDto(
                    recordedAt = recordedAt.format(API_FORMAT),
                    ml = ml,
                    ratio = ratio
                )
            ).requireData()
            val model = dto?.toModel() ?: return
            mutex.withLock {
                _records.value = (_records.value + model).sortedBy { it.recordedAt }
            }
        } catch (_: Exception) {
            addLocal(recordedAt, ml, ratio)
        }
    }

    private suspend fun refresh() {
        try {
            val list = api.waterRecords().requireData().orEmpty().mapNotNull { it.toModel() }
            val goal = api.waterGoal().requireData() ?: DEFAULT_GOAL_ML
            mutex.withLock {
                _records.value = list.sortedBy { it.recordedAt }
                _goalMl.value = goal
            }
        } catch (_: Exception) {
            // 网络失败保留当前记录与目标
        }
    }

    private suspend fun addLocal(recordedAt: LocalDateTime, ml: Int, ratio: Int) {
        mutex.withLock {
            _records.update { list ->
                var at = recordedAt
                while (list.any { it.recordedAt == at }) at = at.plusSeconds(1)
                (list + WaterRecord(at, ml, ratio)).sortedBy { it.recordedAt }
            }
        }
    }

    private fun WaterRecordDto.toModel(): WaterRecord? {
        val time = try {
            LocalDateTime.parse(recordedAt, API_FORMAT)
        } catch (_: Exception) {
            return null
        }
        return WaterRecord(recordedAt = time, ml = ml, ratio = ratio)
    }

    private companion object {
        const val DEFAULT_GOAL_ML = 1650
        val API_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    }
}