package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.CustomFood
import kotlinx.coroutines.flow.Flow

/**
 * 自定义食物仓储：读返回 Flow，写是 suspend。
 * 为什么 byName 也做成 suspend：真接 Room 时它是一次查询，不是内存里的 firstOrNull。
 */
interface CustomFoodRepository {

    /** 全量列表，收藏状态变化也会发射 */
    fun observeAll(): Flow<List<CustomFood>>

    /** 同名覆盖，避免重复录入 */
    suspend fun add(food: CustomFood)

    /** 切换收藏 */
    suspend fun toggleFavorite(name: String)

    /** 按名字取一个（份量面板回填用） */
    suspend fun byName(name: String): CustomFood?

}