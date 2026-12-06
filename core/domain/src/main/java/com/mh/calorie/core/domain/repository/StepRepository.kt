package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.StepAvailability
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

    /**
     * 数据源是否可用。
     * 界面用它区分「今天没走路」和「读不到传感器」，不要再用 0 表示失败。
     */
    fun observeAvailability(): Flow<StepAvailability>

    /** 设备是否有计步传感器（没有就只能一直显示 0） */
    fun hasStepSensor(): Boolean

    /**
     * 重新校准今天步数的起点。
     *
     * 与 [refresh] 的区别：
     *  - refresh 只是重新注册传感器，基线不动（用于权限刚授完的场景）；
     *  - recalibrate 把"此刻的累计值"当成今天 0 点的值 —— 今天步数归零，
     *    之后从这个点重新往上算。
     *
     * 什么时候该点：数字明显不对（比如换机、系统重置、步数一夜之间跳了几万），
     * 又不想等第二天自然滚动时。代价是"从此刻往前的今天步数不再计入"。
     */
    fun recalibrate()

    /**
     * 通知仓储"已经跨天了"。
     *
     * 为什么需要它：TYPE_STEP_COUNTER 只在"人走动"时回调，零点通常没人走动，
     * 所以界面可能一整天都停在昨天的数字上。界面发现跨天后调这个方法，
     * 仓储把今天步数先归零（基线保持不动），等第一次真实回调再按跨天分支重算。
     *
     * 不动基线是有意的：此刻我们并不知道"现在传感器的累计值"，
     * 拿任何猜测值当基线都会算错；保持 lastTotal 不变，第一次回调自然走分支 ④。
     */
    fun onDateRolledOver()
}