package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.SportRecord
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

/**
 * 运动记录的读写契约。
 *
 * UI / UseCase 只认这个接口，不关心底层是内存、Room 还是网络：
 * 将来接 Room 时只替换 core:data 里的实现类，这一层签名不变。
 */
interface SportRecordRepository {

    /** 全量运动记录，按记录时间升序。 */
    fun observeAll(): Flow<List<SportRecord>>

    /**
     * 新增一条运动记录。
     *
     * kcal 是「当时换算出来的结果」，作为快照存下来：
     * 以后运动库的系数改了，历史记录的热量不会被追溯修改。
     */
    suspend fun add(
        recordedAt: LocalDateTime,
        name: String,
        quantity: Float,
        unitLabel: String,
        kcal: Float
    )
}