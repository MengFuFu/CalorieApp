package com.mh.calorie.core.data.water

import com.mh.calorie.core.domain.repository.WaterRepository
import com.mh.calorie.core.model.WaterRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [WaterRepository] 的内存实现。
 *
 * 和运动/体重那几个实现同构：Mutex 保证写串行，StateFlow 保证界面自动刷新。
 * 以后换成 Room 实现时，只改 DataModule 里的 @Binds 一行。
 */
@Singleton
class WaterRepositoryImpl @Inject constructor() : WaterRepository {

    private val mutex = Mutex()

    private val _records = MutableStateFlow<List<WaterRecord>>(emptyList())

    private val records: StateFlow<List<WaterRecord>> = _records.asStateFlow()

    /** 每日目标：等"用户档案"里有喝水目标后，改成从 profileRepo 读 */
    private val goalMl = MutableStateFlow(DEFAULT_GOAL_ML)

    override fun observeAll(): Flow<List<WaterRecord>> = records

    override fun observeGoalMl(): Flow<Int> = goalMl.asStateFlow()

    override suspend fun add(recordedAt: LocalDateTime, ml: Int, ratio: Int) {
        mutex.withLock {
            // 同一秒连点两次时把时间顶开，保证排序稳定（和运动/体重实现同一套办法）
            var at = recordedAt
            while (_records.value.any { it.recordedAt == at }) {
                at = at.plusSeconds(1)
            }
            _records.value = (_records.value + WaterRecord(at, ml, ratio))
                .sortedBy { it.recordedAt }
        }
    }

    private companion object {
        /** 1650ml ≈ 55kg 成年人一天的推荐量，先写死 */
        const val DEFAULT_GOAL_ML = 1650
    }
}
