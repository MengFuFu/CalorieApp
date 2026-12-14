package com.mh.calorie.core.data.target

import com.mh.calorie.core.domain.repository.TargetRepository
import com.mh.calorie.core.domain.repository.UserProfileRepository
import com.mh.calorie.core.domain.repository.WeightRecordRepository
import com.mh.calorie.core.domain.target.NutritionTargetCalculator
import com.mh.calorie.core.model.NutritionTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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
class InMemoryTargetRepository @Inject constructor(
    private val profileRepo: UserProfileRepository,
    private val weightRepo: WeightRecordRepository
) : TargetRepository {
    override fun observe(): Flow<NutritionTarget> =
        combine(profileRepo.observe(), weightRepo.observeAll()) { profile, records ->
            if(!profile.onboarded) {
                // 还没完成启动页时保持原设计稿默认值
                NutritionTarget.DEFAULT
            } else {
                val currentWeight = records.maxByOrNull { it.recordedAt }?.weightKg
                    ?: profile.startWeightKg
                NutritionTargetCalculator.calculate(profile, currentWeight)
            }
        }
}
