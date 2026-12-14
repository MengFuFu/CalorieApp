package com.mh.calorie.core.data.weight

import com.mh.calorie.core.domain.repository.WeightRecordRepository
import com.mh.calorie.core.model.WeightRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WeightRecordRepositoryImpl @Inject constructor() : WeightRecordRepository {

    private val mutex = Mutex()
    private val _records = MutableStateFlow<List<WeightRecord>>(emptyList())

    override fun observeAll(): Flow<List<WeightRecord>> = _records.asStateFlow()

    override suspend fun add(recordedAt: LocalDateTime, weightKg: Float) = mutex.withLock {
        _records.update { list ->
            // 面板只能选到「分」，同一分钟内连记会得到相同 recordedAt，
            // 而「当天最新」用 maxByOrNull 取，并列时拿到最早那条 → 必须顺延秒。
            var at = recordedAt
            while (list.any { it.recordedAt == at }) at = at.plusSeconds(1)
            (list + WeightRecord(at, weightKg)).sortedBy { it.recordedAt }
        }
    }

    override suspend fun weightOn(date: LocalDate): Float? =
        _records.value.filter { it.date == date }.maxByOrNull { it.recordedAt }?.weightKg
}