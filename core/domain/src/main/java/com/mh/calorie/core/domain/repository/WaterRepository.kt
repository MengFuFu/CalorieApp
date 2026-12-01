package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.WaterRecord
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

/**
 * 喝水记录的读写契约。
 *
 * 读接口返回 Flow：界面订阅后自己更新，不需要在 onResume 里手动再拉一次；
 * 写接口是 suspend：以后换成 Room 真要切线程时，调用方的代码一行都不用改。
 */
interface WaterRepository {

    /** 全部喝水记录，按 recordedAt 升序 */
    fun observeAll(): Flow<List<WaterRecord>>

    /** 每日目标（毫升）。以后由用户档案算出来，目前是固定值 */
    fun observeGoalMl(): Flow<Int>

    /**
     * 记一次喝水。
     * @param ratio 含水量百分比，纯水 100，茶/咖啡以后可以调低
     */
    suspend fun add(recordedAt: LocalDateTime, ml: Int, ratio: Int = 100)
}
