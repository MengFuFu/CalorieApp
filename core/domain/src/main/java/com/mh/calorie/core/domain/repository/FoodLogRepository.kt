package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.FoodLog
import com.mh.calorie.core.model.MealType
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * 食物记录仓库「契约」。
 * 注意三点，这是组件化的核心：
 *  1. 只依赖 core:model，不出现任何 Room/Retrofit 类型 —— feature 可以安全依赖它；
 *  2. 读统一返回 Flow（不是 getXxx(): List），数据库一变 UI 自动刷新，不用 onResume 手动 render；
 *  3. 写统一是 suspend，调用方必须在协程里，杜绝主线程 IO。
 */
interface FoodLogRepository {

    /** 某天的全部记录，按时间升序。Room 的 Flow 会在任一字段变化后重新发射 */
    fun observeByDate(date: LocalDate): Flow<List<FoodLog>>

    /** 某天某餐次的记录 */
    fun observeByMeal(date: LocalDate, meal: MealType): Flow<List<FoodLog>>

    /** 全量记录：统计页/生活美食需要跨天看，这里给一个全量出口 */
    fun observeAll(): Flow<List<FoodLog>>

    /** 新增或同餐次同名 +1 份；返回落库后的记录 id */
    suspend fun addOrIncrease(
        date: LocalDate,
        meal: MealType,
        name: String,
        baseQty: Float,
        unit: String,
        baseKcal: Float,
        carb: Float,
        protein: Float,
        fat: Float,
    ): Long

    /** 份数 +1 */
    suspend fun increase(id: Long)

    /** 份数 -1，减到 0 直接删除 */
    suspend fun decrease(id: Long)
}