package com.mh.calorie.core.data.body

import com.mh.calorie.core.domain.repository.BodyMeasurementRepository
import com.mh.calorie.core.model.BodyMeasurement
import com.mh.calorie.core.model.BodyPart
import com.mh.calorie.core.network.BodyMeasurementDto
import com.mh.calorie.core.network.BodyMeasurementRequestDto
import com.mh.calorie.core.network.CalorieApi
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
class RemoteBodyMeasurementRepository @Inject constructor(
    private val api: CalorieApi,
    private val tokenStore: TokenStore
) : BodyMeasurementRepository {

    private val mutex = Mutex()
    private val _records = MutableStateFlow<List<BodyMeasurement>>(emptyList())

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            tokenStore.tokenFlow.collectLatest { token ->
                if (token.isNullOrBlank()) {
                    mutex.withLock { _records.value = emptyList() }
                } else {
                    refresh()
                }
            }
        }
    }

    override fun observeAll(): Flow<List<BodyMeasurement>> = _records.asStateFlow()

    override suspend fun add(recordedAt: LocalDateTime, part: BodyPart, valueCm: Float) {
        if (tokenStore.token().isNullOrBlank()) {
            addLocal(recordedAt, part, valueCm)
            return
        }
        try {
            val dto = api.addBodyMeasurement(
                BodyMeasurementRequestDto(
                    recordedAt = recordedAt.format(API_FORMAT),
                    part = part.name,
                    valueCm = valueCm.toDouble()
                )
            ).requireData()
            val model = dto?.toModel() ?: return
            mutex.withLock {
                _records.value = (_records.value + model).sortedBy { it.recordedAt }
            }
        } catch (_: Exception) {
            addLocal(recordedAt, part, valueCm)
        }
    }

    private suspend fun refresh() {
        try {
            val list = api.bodyMeasurements().requireData().orEmpty().mapNotNull { it.toModel() }
            mutex.withLock {
                _records.value = list.sortedBy { it.recordedAt }
            }
        } catch (_: Exception) {
            // 网络失败保留当前数据，不覆盖成空
        }
    }

    private suspend fun addLocal(recordedAt: LocalDateTime, part: BodyPart, valueCm: Float) {
        mutex.withLock {
            _records.update { list ->
                var at = recordedAt
                while (list.any { it.recordedAt == at }) at = at.plusSeconds(1)
                (list + BodyMeasurement(at, part, valueCm)).sortedBy { it.recordedAt }
            }
        }
    }

    private fun BodyMeasurementDto.toModel(): BodyMeasurement? {
        val bodyPart = BodyPart.entries.firstOrNull { it.name == part } ?: return null
        val time = try {
            LocalDateTime.parse(recordedAt, API_FORMAT)
        } catch (_: Exception) {
            return null
        }
        return BodyMeasurement(time, bodyPart, valueCm.toFloat())
    }

    private companion object {
        val API_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    }
}