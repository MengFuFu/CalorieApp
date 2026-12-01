package com.mh.calorie.core.data.sport

import com.mh.calorie.core.domain.repository.SportRecordRepository
import com.mh.calorie.core.model.SportRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [SportRecordRepository] 的内存实现。
 *
 * 职责只有两件：保管列表、保证写入串行。业务规则（按月分组、合计）不放这里。
 * 接 Room 时替换本类即可，DataModule 的 @Binds 一行换实现。
 */
@Singleton
class SportRecordRepositoryImpl @Inject constructor() : SportRecordRepository {

    private val mutex = Mutex()

    private val _records = MutableStateFlow(seed())

    private val records: StateFlow<List<SportRecord>> = _records.asStateFlow()

    override fun observeAll(): Flow<List<SportRecord>> = records

    override suspend fun add(
        recordedAt: LocalDateTime,
        name: String,
        quantity: Float,
        unitLabel: String,
        kcal: Float
    ) {
        mutex.withLock {
            // 同一秒内连续保存时把时间顶开，否则列表排序不稳定、diff 会抖
            var at = recordedAt
            while (_records.value.any { it.recordedAt == at }) {
                at = at.plusSeconds(1)
            }
            _records.value = (_records.value + SportRecord(at, name, quantity, unitLabel, kcal))
                .sortedBy { it.recordedAt }
        }
    }

    /** 两条今天的演示数据，保证统计页有分组可看（接 Room 后删除）。 */
    private fun seed(): List<SportRecord> {
        val today = LocalDate.now()
        return listOf(
            SportRecord(today.atTime(8, 12), "散步", 10f, "min", 27f),
            SportRecord(today.atTime(9, 40), "跑步（快速）", 10f, "min", 90f)
        )
    }
}