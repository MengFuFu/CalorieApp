package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.StepCount
import kotlinx.coroutines.flow.Flow

/**
 * 步数读写契约。
 *
 * 「今天」和「最近 N 天」分开暴露，是因为首页只要一个数字（订阅今天），
 * 步数页要画周/月（订阅窗口），分开订阅可以让首页不被整段历史的变化连带刷新。
 */
interface StepRepository {

    /** 今天的步数，随着传感器回调实时更新 */
    fun observeToday(): Flow<StepCount>

    /** 最近 [days] 天（含今天），按日期升序 */
    fun observeRecent(days: Int): Flow<List<StepCount>>

    /** 每日目标步数 */
    fun observeGoal(): Flow<Int>

    suspend fun setGoal(steps: Int)

    /** 重新注册传感器 / 重新校准基线；授权刚拿到时调它 */
    fun refresh()

    /** 设备是否有计步传感器（没有就只能一直显示 0） */
    fun hasStepSensor(): Boolean
}