package com.mh.calorie.core.domain.repository

import com.mh.calorie.core.model.CustomSport
import kotlinx.coroutines.flow.Flow

/**
 * 自定义运动（运动库里「我的运动」这个分类的数据源）。
 *
 * 列表页只读 observeAll；添加页只写 add，两边都不需要知道存储细节。
 */
interface CustomSportRepository {

    fun observeAll(): Flow<List<CustomSport>>

    /** 同名覆盖：用户重复添加「跑步」时应更新那一条，而不是出现两条。 */
    suspend fun add(sport: CustomSport)
}