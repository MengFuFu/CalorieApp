package com.mh.calorie.core.data.target

import com.mh.calorie.core.domain.repository.TargetRepository
import com.mh.calorie.core.model.NutritionTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [TargetRepository] 的内存实现：先直接返回设计稿那组固定数字。
 *
 * 接 M5 热量引擎时改这里：注入 UserProfileRepository，
 * 用「BMR × 活动系数 × 目标修正」算出 NutritionTarget 再发出去，
 * 上层界面一行都不用动。
 */
@Singleton
class InMemoryTargetRepository @Inject constructor() : TargetRepository {

    private val target = MutableStateFlow(NutritionTarget.DEFAULT)

    override fun observe(): Flow<NutritionTarget> = target.asStateFlow()
}
