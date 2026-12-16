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
 * [TargetRepository] 的实现：
 * 根据用户档案 + 最新体重动态计算每日营养目标；
 * 未完成 onboarding 时返回设计稿默认值。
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
