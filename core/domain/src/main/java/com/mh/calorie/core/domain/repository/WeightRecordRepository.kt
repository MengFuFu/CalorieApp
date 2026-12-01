package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.WeightRecord
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime

interface WeightRecordRepository {

    /** 全部体重记录，按时间升序；同一天可以有多条 */
    fun observeAll(): Flow<List<WeightRecord>>

    /** 追加一条（同日不覆盖历史） */
    suspend fun add(recordedAt: LocalDateTime, weightKg: Float)

    /** 某天最后一次的体重；没有就 null */
    suspend fun weightOn(date: LocalDate): Float?
}